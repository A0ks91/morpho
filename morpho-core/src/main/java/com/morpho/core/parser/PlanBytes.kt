package com.morpho.core.parser

/** Growable little-endian varint writer for the plan format. */
internal class PlanWriter {
    private var buf = ByteArray(512)
    private var len = 0

    private fun grow(extra: Int) {
        if (len + extra <= buf.size) return
        var cap = buf.size * 2
        while (cap < len + extra) cap *= 2
        buf = buf.copyOf(cap)
    }

    fun varint(value: Int) {
        grow(5)
        var v = value
        while (v and 0x7F.inv() != 0) {
            buf[len++] = ((v and 0x7F) or 0x80).toByte()
            v = v ushr 7
        }
        buf[len++] = v.toByte()
    }

    /** Signed value in one varint: small negatives cost one byte, not five. */
    fun zigzag(value: Int) = varint((value shl 1) xor (value shr 31))

    /** Null is length 0; a string of length n is written as n + 1. */
    fun str(s: String?) {
        if (s == null) {
            varint(0)
            return
        }
        val b = s.toByteArray(Charsets.UTF_8)
        varint(b.size + 1)
        write(b)
    }

    fun ints(a: IntArray) {
        varint(a.size)
        for (v in a) varint(v)
    }

    fun write(b: ByteArray) {
        grow(b.size)
        System.arraycopy(b, 0, buf, len, b.size)
        len += b.size
    }

    fun toByteArray(): ByteArray = buf.copyOf(len)
}

/** Reader for the same format, positioned anywhere in a document. */
internal class PlanReader(
    private val bytes: ByteArray,
    private var pos: Int,
) {
    fun varint(): Int {
        var result = 0
        var shift = 0
        while (true) {
            val b = bytes[pos++].toInt() and 0xFF
            result = result or ((b and 0x7F) shl shift)
            if (b and 0x80 == 0) return result
            shift += 7
            if (shift > 35) throw IllegalArgumentException("plan varint is longer than an Int")
        }
    }

    fun zigzag(): Int {
        val v = varint()
        return (v ushr 1) xor -(v and 1)
    }

    fun str(): String? {
        val n = varint()
        if (n == 0) return null
        val s = String(bytes, pos, n - 1, Charsets.UTF_8)
        pos += n - 1
        return s
    }

    fun ints(): IntArray {
        val n = varint()
        return IntArray(n) { varint() }
    }

    fun position(): Int = pos
}
