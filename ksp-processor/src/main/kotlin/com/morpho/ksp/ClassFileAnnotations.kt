package com.morpho.ksp

/**
 * Reads Morpho annotations out of compiled class files.
 *
 * A third-party view library annotates its classes and compiles them; the annotations are in the
 * class file's annotation attributes, not in any source the consuming app can see. This reads
 * exactly what is needed from a class file and nothing else: the class name, its own annotations,
 * and each declared method with its annotations. No reflection, no class loading, no dependency on
 * the library's runtime.
 *
 * Only the annotation shape Morpho uses is supported: string, int, enum and class values. Anything
 * else is skipped rather than guessed at.
 */
internal object ClassFileAnnotations {
    /** One method a class declares, with the annotations on it. */
    data class Method(
        val name: String,
        val descriptor: String,
        val annotations: Map<String, Map<String, Any?>>,
    )

    /** What Morpho needs from one class file. */
    data class ClassInfo(
        val name: String,
        val superName: String?,
        val access: Int,
        val annotations: Map<String, Map<String, Any?>>,
        val methods: List<Method>,
    ) {
        fun annotation(descriptor: String): Map<String, Any?>? = annotations[descriptor]

        /** True when the class or one of its ancestors is an Android View; the chain is by name. */
        fun isView(superChain: (String) -> String?): Boolean {
            var current = superName
            var guard = 0
            while (current != null && guard++ < 32) {
                if (current == "android/view/View" || current == "android/view/ViewGroup") return true
                current = superChain(current)
            }
            return false
        }
    }

    const val VIEW: String = "Lcom/morpho/annot/MorphoView;"

    const val ATTR: String = "Lcom/morpho/annot/MorphoAttr;"

    /** Parses one class file, or returns null when it cannot be read. */
    fun parse(bytes: ByteArray): ClassInfo? {
        val r = Reader(bytes)
        return try {
            if (r.u4() != 0xCAFEBABE.toInt()) return null
            r.u2() // minor
            r.u2() // major
            val pool = readConstantPool(r)
            r.u2() // access
            val thisClass = r.u2()
            val superClass = r.u2()
            r.u2() // interfaces count
            skipMembers(r, pool)
            skipMembers(r, pool)
            val className = pool.className(thisClass) ?: return null
            val superName = pool.className(superClass)
            var classAnnotations: Map<String, Map<String, Any?>> = emptyMap()
            var methods: List<Method> = emptyList()
            // Attributes come after fields and methods; we re-read them below, so stash what we saw.
            val attrCount = r.u2()
            repeat(attrCount) {
                val name = pool.utf(r.u2()) ?: return@repeat
                val length = r.u4()
                if (name == "RuntimeVisibleAnnotations" || name == "RuntimeInvisibleAnnotations") {
                    classAnnotations = readAnnotations(r, pool)
                } else {
                    r.skip(length)
                }
            }
            ClassInfo(className, superName, 0, classAnnotations, methods)
        } catch (e: IndexOutOfBoundsException) {
            null
        }
    }

    /**
     * Parses a class file keeping its methods too. [parse] is the cheap path used when only the
     * class-level annotations matter; this one is used for view types, where setters are methods.
     */
    fun parseWithMethods(bytes: ByteArray): ClassInfo? {
        val r = Reader(bytes)
        return try {
            if (r.u4() != 0xCAFEBABE.toInt()) return null
            r.u2()
            r.u2()
            val pool = readConstantPool(r)
            val access = r.u2()
            val thisClass = r.u2()
            val superClass = r.u2()
            val interfaces = r.u2()
            repeat(interfaces) { r.u2() }
            val className = pool.className(thisClass) ?: return null
            val superName = pool.className(superClass)
            val fields = r.u2()
            repeat(fields) { skipMember(r) }
            val methodCount = r.u2()
            val methods = ArrayList<Method>(methodCount)
            repeat(methodCount) {
                val methodAccess = r.u2()
                if (methodAccess and 0x0002 != 0) return@repeat // private: no generated call reaches it
                val name = pool.utf(r.u2()) ?: return@repeat
                val descriptor = pool.utf(r.u2()) ?: return@repeat
                val attrCount = r.u2()
                var annotations: Map<String, Map<String, Any?>> = emptyMap()
                repeat(attrCount) {
                    val attrName = pool.utf(r.u2()) ?: return@repeat
                    val length = r.u4()
                    if (attrName == "RuntimeVisibleAnnotations" || attrName == "RuntimeInvisibleAnnotations") {
                        annotations = readAnnotations(r, pool)
                    } else {
                        r.skip(length)
                    }
                }
                if (annotations.isNotEmpty()) methods.add(Method(name, descriptor, annotations))
            }
            var classAnnotations: Map<String, Map<String, Any?>> = emptyMap()
            val attrCount = r.u2()
            repeat(attrCount) {
                val name = pool.utf(r.u2()) ?: return@repeat
                val length = r.u4()
                if (name == "RuntimeVisibleAnnotations" || name == "RuntimeInvisibleAnnotations") {
                    classAnnotations = readAnnotations(r, pool)
                } else {
                    r.skip(length)
                }
            }
            ClassInfo(className, superName, access, classAnnotations, methods)
        } catch (e: IndexOutOfBoundsException) {
            null
        }
    }

    private fun skipMembers(
        r: Reader,
        pool: ConstantPool,
    ) {
        val count = r.u2()
        repeat(count) { skipMember(r) }
    }

    private fun skipMember(r: Reader) {
        r.u2()
        r.u2()
        r.u2()
        val attrs = r.u2()
        repeat(attrs) {
            r.u2()
            val length = r.u4()
            r.skip(length)
        }
    }

    private fun readAnnotations(
        r: Reader,
        pool: ConstantPool,
    ): Map<String, Map<String, Any?>> {
        val count = r.u2()
        val out = LinkedHashMap<String, Map<String, Any?>>(count * 2)
        repeat(count) {
            val type = pool.utf(r.u2()) ?: return@repeat
            out[type] = readPairs(r, pool)
        }
        return out
    }

    private fun readPairs(
        r: Reader,
        pool: ConstantPool,
    ): Map<String, Any?> {
        val count = r.u2()
        val out = LinkedHashMap<String, Any?>(count * 2)
        repeat(count) {
            val name = pool.utf(r.u2()) ?: return@repeat
            out[name] = readValue(r, pool)
        }
        return out
    }

    private fun readValue(
        r: Reader,
        pool: ConstantPool,
    ): Any? =
        when (val tag = r.u1()) {
            's'.code, 'c'.code -> pool.utf(r.u2())
            'I'.code -> pool.intAt(r.u2())
            'Z'.code -> pool.intAt(r.u2()) != 0
            'e'.code -> {
                pool.utf(r.u2()) // enum type
                pool.utf(r.u2()) // constant name
            }
            '@'.code -> {
                pool.utf(r.u2())
                readPairs(r, pool)
            }
            '['.code -> {
                val n = r.u2()
                for (i in 0 until n) readValue(r, pool)
                null
            }
            else -> {
                // Unknown tag: the class file cannot be trusted past this point.
                throw IndexOutOfBoundsException("annotation tag $tag")
            }
        }

    private class ConstantPool(
        val utf: Array<String?>,
        val classes: IntArray,
        val ints: IntArray,
        val longs: LongArray,
    ) {
        fun utf(index: Int): String? = if (index in utf.indices) utf[index] else null

        fun className(index: Int): String? {
            if (index <= 0 || index >= classes.size) return null
            return utf(classes[index])
        }

        fun intAt(index: Int): Int = if (index in ints.indices) ints[index] else 0
    }

    private fun readConstantPool(r: Reader): ConstantPool {
        val count = r.u2()
        val utf = arrayOfNulls<String>(count)
        val classes = IntArray(count)
        val ints = IntArray(count)
        val longs = LongArray(count)
        var i = 1
        while (i < count) {
            when (val tag = r.u1()) {
                1 -> utf[i] = r.utf8()
                3 -> ints[i] = r.u4()
                4 -> r.u4()
                5 -> {
                    longs[i] = r.u8()
                    i++
                }
                6 -> {
                    r.u8()
                    i++
                }
                7 -> classes[i] = r.u2()
                8 -> r.u2()
                9, 10, 11, 12, 18 -> {
                    r.u2()
                    r.u2()
                }
                15 -> {
                    r.u1()
                    r.u2()
                }
                16 -> r.u2()
                17, 19, 20 -> {
                    r.u2()
                    r.u2()
                }
                else -> throw IndexOutOfBoundsException("constant pool tag $tag")
            }
            i++
        }
        return ConstantPool(utf, classes, ints, longs)
    }

    private class Reader(
        private val b: ByteArray,
    ) {
        private var p = 0

        fun u1(): Int = b[p++].toInt() and 0xFF

        fun u2(): Int {
            val v = ((b[p].toInt() and 0xFF) shl 8) or (b[p + 1].toInt() and 0xFF)
            p += 2
            return v
        }

        fun u4(): Int {
            var v = 0
            for (i in 0 until 4) v = (v shl 8) or (b[p + i].toInt() and 0xFF)
            p += 4
            return v
        }

        fun u8(): Long {
            var v = 0L
            for (i in 0 until 8) v = (v shl 8) or (b[p + i].toLong() and 0xFF)
            p += 8
            return v
        }

        fun utf8(): String {
            val length = u2()
            val s = String(b, p, length, Charsets.UTF_8)
            p += length
            return s
        }

        fun skip(n: Int) {
            p += n
        }
    }
}
