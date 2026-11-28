package com.morpho.core.patch

import java.io.ByteArrayOutputStream

/**
 * A small binary delta for module files: a list of "copy this range of the old file" and "insert these new bytes" steps.
 * It is pure data: [apply] can only read the old bytes and write new ones, and it never runs anything. The caller must
 * still check the SHA-256 of the result against a pinned hash or a signature before loading it.
 *
 * Format: magic `MDLT`, varint new length, then steps: `0, offset, length` (copy) or `1, length, bytes` (insert).
 * How much smaller it is depends on how much of the old file survives; a rebuilt dex can shift a lot, so measure real files.
 */
public object BinaryDelta {
    private const val WINDOW = 32
    private const val BASE = 257L
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'D'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte())

    public fun diff(
        old: ByteArray,
        new: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream(maxOf(64, new.size / 8))
        out.write(MAGIC)
        writeVarint(out, new.size)
        // Index the old file by the hash of each aligned 32-byte block.
        val index = HashMap<Long, IntArray>()
        var o = 0
        while (o + WINDOW <= old.size) {
            val h = hash(old, o)
            val cur = index[h]
            index[h] = if (cur == null) intArrayOf(o) else if (cur.size < 4) cur + o else cur
            o += WINDOW
        }
        var pow = 1L
        repeat(WINDOW - 1) { pow *= BASE }
        var i = 0
        var litStart = 0
        var h = if (new.size >= WINDOW) hash(new, 0) else 0L
        while (i + WINDOW <= new.size) {
            var bestOff = -1
            var bestLen = 0
            val cands = index[h]
            if (cands != null) {
                for (c in cands) {
                    var len = 0
                    while (c + len < old.size && i + len < new.size && old[c + len] == new[i + len]) len++
                    if (len >= WINDOW && len > bestLen) {
                        bestLen = len
                        bestOff = c
                    }
                }
            }
            if (bestLen >= WINDOW) {
                if (i > litStart) insert(out, new, litStart, i)
                out.write(0)
                writeVarint(out, bestOff)
                writeVarint(out, bestLen)
                i += bestLen
                litStart = i
                if (i + WINDOW <= new.size) h = hash(new, i)
            } else {
                if (i + WINDOW < new.size) h = (h - (new[i].toLong() and 0xFF) * pow) * BASE + (new[i + WINDOW].toLong() and 0xFF)
                i++
            }
        }
        if (new.size > litStart) insert(out, new, litStart, new.size)
        return out.toByteArray()
    }

    /** Builds the new bytes from [old] and [delta]. Throws [IllegalArgumentException] on a corrupt delta; never returns partial data. */
    public fun apply(
        old: ByteArray,
        delta: ByteArray,
        maxSize: Int = 64 * 1024 * 1024,
    ): ByteArray {
        require(delta.size >= 5 && delta[0] == MAGIC[0] && delta[1] == MAGIC[1] && delta[2] == MAGIC[2] && delta[3] == MAGIC[3]) { "Not a module delta" }
        val r = Reader(delta, 4)
        val size = r.varint()
        require(size in 0..maxSize) { "Delta result size is not allowed: $size" }
        val out = ByteArray(size)
        var w = 0
        while (w < size) {
            when (r.byte()) {
                0 -> {
                    val off = r.varint()
                    val len = r.varint()
                    require(off >= 0 && len >= 0 && off.toLong() + len <= old.size && w.toLong() + len <= size) { "Delta copy is out of range" }
                    System.arraycopy(old, off, out, w, len)
                    w += len
                }
                1 -> {
                    val len = r.varint()
                    require(len >= 0 && w.toLong() + len <= size && r.p.toLong() + len <= delta.size) { "Delta insert is out of range" }
                    System.arraycopy(delta, r.p, out, w, len)
                    r.p += len
                    w += len
                }
                else -> throw IllegalArgumentException("Unknown delta step")
            }
        }
        require(r.p == delta.size) { "Trailing bytes in delta" }
        return out
    }

    private fun insert(
        out: ByteArrayOutputStream,
        b: ByteArray,
        from: Int,
        to: Int,
    ) {
        out.write(1)
        writeVarint(out, to - from)
        out.write(b, from, to - from)
    }

    private fun hash(
        b: ByteArray,
        at: Int,
    ): Long {
        var h = 0L
        for (k in 0 until WINDOW) h = h * BASE + (b[at + k].toLong() and 0xFF)
        return h
    }

    private fun writeVarint(
        out: ByteArrayOutputStream,
        value: Int,
    ) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v)
    }

    private class Reader(
        val b: ByteArray,
        var p: Int,
    ) {
        fun byte(): Int {
            require(p < b.size) { "Truncated delta" }
            return b[p++].toInt() and 0xFF
        }

        fun varint(): Int {
            var shift = 0
            var r = 0
            while (true) {
                val x = byte()
                r = r or ((x and 0x7F) shl shift)
                if (x and 0x80 == 0) return r
                shift += 7
                require(shift <= 28) { "Bad varint" }
            }
        }
    }
}
