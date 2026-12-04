package com.morpho.core.patch

import com.morpho.core.error.ErrorContext
import com.morpho.core.parser.MorphoBinaryException
import com.morpho.core.error.MorphoException
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary

/**
 * MVP, Morpho's compact binary container for view patches (hot-update `layoutPatches`): the same
 * ops the JSON form carries, encoded for a fast write, a fast one-pass read, and no JSON parsing on
 * the device. The manifest delivers these bytes by URL, the hash and signature cover the exact
 * bytes, and the bytes are what gets persisted, so a restore decodes straight into ops.
 *
 * ```
 * "MVP" version(1 byte)
 * layout name: varint byte length, UTF-8 bytes
 * op count:    varint
 * per op:      kind byte (0 set, 1 remove, 2 replace), target string, then:
 *   set:       attrs map, layoutParams map      -- count, then (key string, typed value) each
 *   replace:   varint byte length, MRPH bytes of the view node
 *   remove:    nothing
 * typed value: tag byte, then the value (tags below; maps and lists nest)
 * ```
 *
 * Integers are LEB128 varints (zigzag for signed values). There is deliberately no string table:
 * patch payloads are a handful of ops, and a single forward pass writes and reads them faster than
 * collecting strings first. The JSON form stays accepted everywhere; this is the fast path, not a
 * replacement.
 */
public object ViewPatchBinary {
    public const val VERSION: Int = 1
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'V'.code.toByte(), 'P'.code.toByte(), VERSION.toByte())

    private const val OP_SET = 0
    private const val OP_REMOVE = 1
    private const val OP_REPLACE = 2

    private const val T_NULL = 0
    private const val T_INT = 1
    private const val T_LONG = 2
    private const val T_DOUBLE = 3
    private const val T_FALSE = 4
    private const val T_TRUE = 5
    private const val T_STRING = 6
    private const val T_MAP = 7
    private const val T_LIST = 8

    /** True when [head] (at least 4 bytes) starts an MVP document of a known version. */
    public fun isViewPatchBinary(head: ByteArray, length: Int = head.size): Boolean =
        length >= 4 && head[0] == MAGIC[0] && head[1] == MAGIC[1] && head[2] == MAGIC[2] && head[3] in 1..VERSION

    /** Encodes [ops] for [layout] in one forward pass. Build/sign tooling uses this to ship .mvp files. */
    public fun encode(layout: String, ops: List<ViewOp>): ByteArray {
        val w = Writer()
        w.bytes.write(MAGIC)
        w.string(layout)
        w.varint(ops.size)
        for (op in ops) {
            when (op) {
                is ViewOp.Set -> {
                    w.byte(OP_SET)
                    w.string(op.target)
                    w.map(op.attrs)
                    w.map(op.layoutParams)
                }
                is ViewOp.Remove -> {
                    w.byte(OP_REMOVE)
                    w.string(op.target)
                }
                is ViewOp.Replace -> {
                    w.byte(OP_REPLACE)
                    w.string(op.target)
                    val mrph = MorphoBinary.encode(op.view)
                    w.varint(mrph.size)
                    w.bytes.write(mrph)
                }
            }
        }
        return w.bytes.toByteArray()
    }

    /** Decodes MVP bytes into the layout name and its ops. Throws [MorphoBinaryException] on bad bytes. */
    public fun decode(bytes: ByteArray): Pair<String, List<ViewOp>> = Reader(bytes).read()

    private class Writer {
        val bytes = java.io.ByteArrayOutputStream(256)

        fun byte(v: Int) {
            bytes.write(v)
        }

        fun varint(v: Int) {
            var x = v
            while (x and 0x7F.inv() != 0) {
                bytes.write((x and 0x7F) or 0x80)
                x = x ushr 7
            }
            bytes.write(x)
        }

        fun svarint(v: Long) = varint64((v shl 1) xor (v shr 63))

        private fun varint64(v: Long) {
            var x = v
            while (x and 0x7FL.inv() != 0L) {
                bytes.write(((x and 0x7F) or 0x80).toInt())
                x = x ushr 7
            }
            bytes.write(x.toInt())
        }

        fun string(s: String) {
            val b = s.toByteArray(Charsets.UTF_8)
            varint(b.size)
            bytes.write(b)
        }

        fun map(m: Map<String, Any?>) {
            varint(m.size)
            for ((k, v) in m) {
                string(k)
                value(v)
            }
        }

        @Suppress("UNCHECKED_CAST")
        fun value(v: Any?) {
            when (v) {
                null -> byte(T_NULL)
                is Int -> { byte(T_INT); svarint(v.toLong()) }
                is Long -> { byte(T_LONG); svarint(v) }
                is Double -> { byte(T_DOUBLE); varint64Raw(java.lang.Double.doubleToRawLongBits(v)) }
                is Float -> { byte(T_DOUBLE); varint64Raw(java.lang.Double.doubleToRawLongBits(v.toDouble())) }
                is Boolean -> byte(if (v) T_TRUE else T_FALSE)
                is String -> { byte(T_STRING); string(v) }
                is Map<*, *> -> { byte(T_MAP); map(v as Map<String, Any?>) }
                is List<*> -> {
                    byte(T_LIST)
                    varint(v.size)
                    for (e in v) value(e)
                }
                else -> throw IllegalArgumentException("view patch value of unsupported type: ${v.javaClass.name}")
            }
        }

        private fun varint64Raw(v: Long) {
            // Fixed 8 bytes, big-endian: doubles are not varint-friendly.
            for (i in 7 downTo 0) bytes.write((v shr (i * 8)).toInt() and 0xFF)
        }
    }

    private class Reader(private val b: ByteArray) {
        private var p = 0

        private fun bin(msg: String, expected: String? = null, actual: String? = null): MorphoBinaryException =
            MorphoBinaryException(msg, null, ErrorContext(source = "MVP binary", offset = p.toLong(), expected = expected, actual = actual), MorphoException.Code.BINARY_FORMAT)

        private fun need(n: Int) {
            if (n < 0 || p + n > b.size) throw bin("Unexpected end of MVP bytes")
        }

        /**
         * A collection count. Every entry costs at least one byte, so a count larger than the bytes left is corrupt.
         * Without this a nine-byte patch could announce a map of two billion entries and the allocation would fail
         * with OutOfMemoryError instead of a typed rejection.
         */
        private fun count(): Int {
            val n = varint()
            if (n < 0 || n > b.size - p) throw bin("Corrupt count", "0..${b.size - p}", n.toString())
            return n
        }

        private fun byte(): Int {
            need(1)
            return b[p++].toInt() and 0xFF
        }

        private fun varint(): Int {
            var r = 0
            var s = 0
            while (true) {
                val x = byte()
                r = r or ((x and 0x7F) shl s)
                if (x and 0x80 == 0) return r
                s += 7
                if (s > 28) throw bin("Varint too long")
            }
        }

        private fun svarint(): Long {
            var r = 0L
            var s = 0
            while (true) {
                val x = byte()
                r = r or ((x and 0x7F).toLong() shl s)
                if (x and 0x80 == 0) return (r ushr 1) xor -(r and 1)
                s += 7
                if (s > 63) throw bin("Varint too long")
            }
        }

        private fun fixed64(): Long {
            need(8)
            var r = 0L
            repeat(8) { r = (r shl 8) or byte().toLong() }
            return r
        }

        private fun string(): String {
            val n = varint()
            need(n)
            val s = String(b, p, n, Charsets.UTF_8)
            p += n
            return s
        }

        private fun map(): Map<String, Any?> {
            val n = count()
            val out = LinkedHashMap<String, Any?>(n)
            repeat(n) { out[string()] = value() }
            return out
        }

        private fun value(): Any? =
            when (val t = byte()) {
                T_NULL -> null
                T_INT -> svarint().toInt()
                T_LONG -> svarint()
                T_DOUBLE -> java.lang.Double.longBitsToDouble(fixed64())
                T_FALSE -> false
                T_TRUE -> true
                T_STRING -> string()
                T_MAP -> map()
                T_LIST -> {
                    val n = count()
                    val out = ArrayList<Any?>(n)
                    repeat(n) { out.add(value()) }
                    out
                }
                else -> throw bin("Unknown value tag", "0..$T_LIST", t.toString())
            }

        fun read(): Pair<String, List<ViewOp>> {
            need(4)
            if (b[0] != MAGIC[0] || b[1] != MAGIC[1] || b[2] != MAGIC[2]) {
                throw bin("Not a Morpho view-patch binary (bad magic)", "MVP", "${b.take(4).joinToString(" ") { "%02x".format(it) }}")
            }
            val version = b[3].toInt() and 0xFF
            if (version < 1 || version > VERSION) throw bin("Unsupported MVP version", "1..$VERSION", version.toString())
            p = 4
            val layout = string()
            val count = count()
            val ops = ArrayList<ViewOp>(count)
            repeat(count) {
                when (val kind = byte()) {
                    OP_SET -> ops.add(ViewOp.Set(string(), attrs = map(), layoutParams = map()))
                    OP_REMOVE -> ops.add(ViewOp.Remove(string()))
                    OP_REPLACE -> {
                        val target = string()
                        val n = varint()
                        need(n)
                        val view = try {
                            MorphoBinary.decode(b.copyOfRange(p, p + n))
                        } catch (e: Exception) {
                            throw bin("The replace op's view is not valid MRPH: ${e.message}")
                        }
                        p += n
                        ops.add(ViewOp.Replace(target, view))
                    }
                    else -> throw bin("Unknown op kind", "0..$OP_REPLACE", kind.toString())
                }
            }
            if (p != b.size) throw bin("Trailing bytes after the last op", "${b.size - p} extra")
            return layout to ops
        }
    }
}
