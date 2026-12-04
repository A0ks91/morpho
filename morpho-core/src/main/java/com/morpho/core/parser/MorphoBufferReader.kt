package com.morpho.core.parser

import com.morpho.core.error.MorphoException.Code
import com.morpho.core.lifecycle.PersistenceMode

/** Decodes MRPH bytes (see [MorphoBinary]) into a [LayoutNode] tree in one forward pass. */
@com.morpho.annot.MorphoInternalApi public class MorphoBufferReader(
    private val b: ByteArray,
) {
    private var p = 0
    private lateinit var strings: Array<String>

    /** Data block of a version 3 document, set by [readRoot]. */
    public var dataBlock: MoshiStreamingParser.DataBlock? = null
        private set

    private fun bin(
        msg: String,
        code: com.morpho.core.error.MorphoException.Code,
        expected: String? = null,
        actual: String? = null,
    ): MorphoBinaryException =
        MorphoBinaryException(msg, null, com.morpho.core.error.ErrorContext(source = "MRPH binary", offset = p.toLong(), expected = expected, actual = actual), code)

    public fun readRoot(): LayoutNode = readDocument().roots[0]

    /** Reads the whole document: every root, in the order the document declared them. */
    public fun readDocument(): LayoutDocument {
        try {
            if (!MorphoBinary.isBinary(b, b.size)) throw bin("Not a Morpho binary (bad magic or version)", Code.BINARY_BAD_MAGIC, "MRPH header", "${b.take(5).joinToString(" ") { "%02x".format(it) }}")
            p = 5
            if (b[4].toInt() == MorphoBinary.VERSION_WITH_IDS) {
                val attrCatalog = varint()
                val typeCatalog = varint()
                if (!MorphoCatalog.hasCatalogs) {
                    throw bin(
                        "This layout stores attribute and view-type ids, but no catalog is installed",
                        Code.BINARY_CATALOG_MISMATCH,
                        "a build with the KSP processor",
                        "no catalog",
                    )
                }
                if (attrCatalog != MorphoCatalog.attributeCatalogId) {
                    throw bin(
                        "This layout was built against a different attribute catalog",
                        Code.BINARY_CATALOG_MISMATCH,
                        "attribute catalog ${MorphoCatalog.attributeCatalogId}",
                        "attribute catalog $attrCatalog",
                    )
                }
                if (typeCatalog != MorphoCatalog.viewTypeCatalogId) {
                    throw bin(
                        "This layout was built against a different view-type catalog",
                        Code.BINARY_CATALOG_MISMATCH,
                        "view-type catalog ${MorphoCatalog.viewTypeCatalogId}",
                        "view-type catalog $typeCatalog",
                    )
                }
                useIds = true
            }
            val count = varint()
            if (count < 0 || count > b.size) throw bin("Corrupt string table", Code.BINARY_CORRUPT)
            strings =
                Array(count) {
                    val n = varint()
                    if (n < 0 || p + n > b.size) throw bin("Corrupt string table", Code.BINARY_CORRUPT)
                    String(b, p, n, Charsets.UTF_8).also { p += n }
                }
            if (b[4].toInt() >= MorphoBinary.VERSION_WITH_DATA) {
                val ic = count()
                val imports = ArrayList<String>(ic).also { for (i in 0 until ic) it.add(str()) }
                val vc = count()
                val vars =
                    LinkedHashMap<String, String>(vc * 2).also {
                        for (i in 0 until vc) {
                            val k = str()
                            it[k] = str()
                        }
                    }
                // Version 4 documents may carry an empty section (a name but no data block).
                dataBlock = if (imports.isEmpty() && vars.isEmpty()) null else MoshiStreamingParser.DataBlock(imports, vars)
            }
            // Version 5 carries an explicit root count; older versions hold exactly one root.
            val rootCount = if (useIds) count() else 1
            if (rootCount < 1) throw bin("A layout document needs at least one root", Code.BINARY_CORRUPT)
            val roots = ArrayList<LayoutNode>(rootCount)
            for (i in 0 until rootCount) roots.add(node())
            if (p != b.size) throw bin("Trailing bytes after the root node", Code.BINARY_CORRUPT)
            return LayoutDocument(roots, dataBlock)
        } catch (e: IndexOutOfBoundsException) {
            throw bin("Truncated Morpho binary", Code.BINARY_TRUNCATED)
        }
    }

    private var depth = 0

    private fun enter() {
        if (depth >= MAX_LAYOUT_DEPTH) throw bin("Layout nesting too deep (max $MAX_LAYOUT_DEPTH)", Code.PARSE_LIMIT, "at most $MAX_LAYOUT_DEPTH levels", "$depth levels")
        depth++
    }

    private var useIds = false

    /** A node type id, resolved through the installed catalog; an unknown id fails loudly. */
    private fun typeName(): String {
        val id = varint()
        return MorphoCatalog.viewTypeName(id)
            ?: throw bin("Unknown view-type id $id in this layout", Code.BINARY_CATALOG_MISMATCH, "a type id in the installed catalog", "id $id")
    }

    /** An attribute id, resolved through the installed catalog; an unknown id fails loudly. */
    private fun attrName(): String {
        val id = varint()
        return MorphoCatalog.attributeName(id)
            ?: throw bin("Unknown attribute id $id in this layout", Code.BINARY_CATALOG_MISMATCH, "an attribute id in the installed catalog", "id $id")
    }

    private fun node(): LayoutNode {
        enter()
        try {
            val type = if (useIds) typeName() else str()
            val f = varint()
            val id = if (f and MorphoBinary.F_ID != 0) str() else null
            val attrs = if (f and MorphoBinary.F_ATTRS != 0) map() else null
            val params = if (f and MorphoBinary.F_PARAMS != 0) map() else null
            val kids =
                if (f and MorphoBinary.F_CHILDREN != 0) {
                    val n = count()
                    ArrayList<LayoutNode>(n).also { for (i in 0 until n) it.add(node()) }
                } else {
                    null
                }
            val interaction =
                if (f and MorphoBinary.F_INTERACTION != 0) {
                    val n = count()
                    LinkedHashMap<String, ActionBinding>(n * 2).also {
                        for (i in 0 until n) {
                            val k = str()
                            it[k] = action()
                        }
                    }
                } else {
                    null
                }
            val access = if (f and MorphoBinary.F_ACCESS != 0) access() else null
            val bindings =
                if (f and MorphoBinary.F_BINDINGS != 0) {
                    val n = count()
                    LinkedHashMap<String, String>(n * 2).also {
                        for (i in 0 until n) {
                            val k = str()
                            it[k] = str()
                        }
                    }
                } else {
                    null
                }
            val persistence = if (f and MorphoBinary.F_PERSIST != 0) enumByte<PersistenceMode>() else PersistenceMode.TRANSIENT
            val focusable = if (f and MorphoBinary.F_FOCUSABLE != 0) b[p++].toInt() != 0 else null
            val touch = if (f and MorphoBinary.F_TOUCH != 0) enumByte<TouchMode>() else null
            val name = if (f and MorphoBinary.F_DOCNAME != 0) str() else null
            return LayoutNode(type, id, persistence, attrs, params, kids, interaction, access, focusable, touch, bindings, name)
        } finally {
            depth--
        }
    }

    /** Reads one unsigned byte as an enum ordinal; out-of-range values fail cleanly (review round 4 F5). */
    private inline fun <reified T : Enum<T>> enumByte(): T {
        val v = b[p++].toInt() and 0xFF
        val values = enumValues<T>()
        if (v >= values.size) throw bin("Invalid enum ordinal $v", Code.BINARY_CORRUPT)
        return values[v]
    }

    private fun action(): ActionBinding {
        val f = b[p++].toInt()
        val action = str()
        val target = if (f and 1 != 0) str() else null
        val debounce = if (f and 2 != 0) svarint().toInt() else null
        val prevent = if (f and 4 != 0) b[p++].toInt() != 0 else null
        val window = if (f and 8 != 0) svarint().toInt() else null
        val validator = if (f and 16 != 0) str() else null
        return ActionBinding(action, target, debounce, prevent, window, validator)
    }

    private fun access(): AccessibilityMetadata {
        val f = b[p++].toInt()

        fun s(bit: Int): String? = if (f and (1 shl bit) != 0) str() else null
        val cd = s(0)
        val down = s(1)
        val up = s(2)
        val left = s(3)
        val right = s(4)
        val fwd = s(5)
        return AccessibilityMetadata(cd, down, up, left, right, fwd)
    }

    private fun map(): Map<String, Any> {
        enter()
        try {
            val n = count()
            val m = LinkedHashMap<String, Any>(n * 2)
            for (i in 0 until n) {
                val k = if (useIds) attrName() else str()
                m[k] = value()
            }
            return m
        } finally {
            depth--
        }
    }

    private fun value(): Any =
        when (val tag = b[p++].toInt()) {
            MorphoBinary.T_INT -> svarint().toInt()
            MorphoBinary.T_LONG -> svarint()
            MorphoBinary.T_FLOAT -> java.lang.Float.intBitsToFloat(fixed32())
            MorphoBinary.T_DOUBLE -> java.lang.Double.longBitsToDouble(fixed64())
            MorphoBinary.T_TRUE -> true
            MorphoBinary.T_FALSE -> false
            MorphoBinary.T_STRING -> str()
            MorphoBinary.T_LIST -> {
                enter()
                try {
                    val n = count()
                    ArrayList<Any>(n).also { for (i in 0 until n) it.add(value()) }
                } finally {
                    depth--
                }
            }
            MorphoBinary.T_MAP -> map()
            else -> throw bin("Unknown value tag $tag", Code.BINARY_CORRUPT)
        }

    private fun str(): String {
        val i = varint()
        if (i < 0 || i >= strings.size) throw bin("String index $i out of range", Code.BINARY_CORRUPT)
        return strings[i]
    }

    /** A collection size, bounded by the bytes left so corrupt input cannot allocate huge lists. */
    private fun count(): Int {
        val n = varint()
        if (n < 0 || n > b.size - p) throw bin("Corrupt count $n", Code.BINARY_CORRUPT)
        return n
    }

    private fun varint(): Int {
        var shift = 0
        var r = 0
        while (true) {
            val x = b[p++].toInt()
            r = r or ((x and 0x7F) shl shift)
            if (x and 0x80 == 0) return r
            shift += 7
            if (shift > 28) throw bin("Bad varint", Code.BINARY_CORRUPT)
        }
    }

    private fun svarint(): Long {
        var shift = 0
        var r = 0L
        while (true) {
            val x = b[p++].toInt()
            r = r or ((x and 0x7F).toLong() shl shift)
            if (x and 0x80 == 0) return (r ushr 1) xor -(r and 1)
            shift += 7
            if (shift > 63) throw bin("Bad varint", Code.BINARY_CORRUPT)
        }
    }

    private fun fixed32(): Int {
        var v = 0
        for (i in 0..3) v = v or ((b[p++].toInt() and 0xFF) shl (8 * i))
        return v
    }

    private fun fixed64(): Long {
        var v = 0L
        for (i in 0..7) v = v or ((b[p++].toLong() and 0xFF) shl (8 * i))
        return v
    }
}
