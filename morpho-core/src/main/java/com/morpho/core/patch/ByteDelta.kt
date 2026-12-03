package com.morpho.core.patch

import java.io.ByteArrayOutputStream

private fun patchError(
    msg: String,
    code: com.morpho.core.error.MorphoException.Code,
    expected: String? = null,
    actual: String? = null,
): PatchException = PatchException(msg, null, com.morpho.core.error.ErrorContext(source = "ByteDelta patch", expected = expected, actual = actual), code)

/** The patch does not fit the bytes it was applied to, or it is damaged. */
public class PatchException(
    message: String,
    cause: Throwable? = null,
    context: com.morpho.core.error.ErrorContext = com.morpho.core.error.ErrorContext.EMPTY,
    code: com.morpho.core.error.MorphoException.Code = com.morpho.core.error.MorphoException.Code.PATCH,
) : com.morpho.core.error.MorphoPatchException(message, cause, context, code)

/**
 * A small binary patch: it turns one byte array (a module file, a layout) into the next one by copying runs from the old
 * bytes and inserting the few new ones, so an update that changes a few lines ships a few hundred bytes instead of the
 * whole file.
 *
 * Format: `MPD1`, base length (varint), CRC-32 of the base (4 bytes), new length (varint), then operations until the new
 * length is reached. An operation is a varint `(length shl 1) or kind`: kind 1 copies `length` bytes from the old array
 * at the varint offset that follows, kind 0 is followed by `length` new bytes. The base length and CRC-32 catch a patch applied to the wrong
 * file early (a quick check, not a security one), and a result is always the exact length announced. A patch carries no trust of its own:
 * check the SHA-256 (or signature) of the result like any other module file.
 */
public object ByteDelta {
    private const val MAGIC = 0x4D504431 // "MPD1"
    private const val MAGIC_PACKED = 0x4D504432 // "MPD2": an MPD1 patch, deflated
    private const val BLOCK = 16
    private const val HASH_BASE = 0x01000193

    /** Builds the patch from [old] to [new]. */
    public fun diff(
        old: ByteArray,
        new: ByteArray,
    ): ByteArray {
        val raw = diffRaw(old, new)
        val packed = pack(raw)
        return if (packed.size < raw.size) packed else raw
    }

    /**
     * A rebuilt dex shifts its id tables, so the changed bytes are many but repetitive: deflating the patch turned a
     * 67 KB patch into 9 KB in one measurement. A patch that does not shrink stays as it is.
     */
    private fun pack(raw: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(raw.size / 4 + 16)
        for (shift in intArrayOf(24, 16, 8, 0)) out.write(MAGIC_PACKED ushr shift and 0xFF)
        val deflater = java.util.zip.Deflater(java.util.zip.Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setInput(raw)
            deflater.finish()
            val buf = ByteArray(8192)
            while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        } finally {
            deflater.end()
        }
        return out.toByteArray()
    }

    private fun unpack(patch: ByteArray): ByteArray {
        val inflater = java.util.zip.Inflater(true)
        try {
            inflater.setInput(patch, 4, patch.size - 4)
            val out = ByteArrayOutputStream(patch.size * 4)
            val buf = ByteArray(8192)
            // A bomb guard: an MPD1 patch is at most the new file plus its copy operations.
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) throw patchError("Patch is cut short", com.morpho.core.error.MorphoException.Code.PATCH_TRUNCATED)
                out.write(buf, 0, n)
                if (out.size() > MAX_SIZE * 2) throw patchError("Patch announces an unreasonable size", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
            }
            if (inflater.remaining > 0) throw patchError("Patch has data after the last operation", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
            return out.toByteArray()
        } catch (e: java.util.zip.DataFormatException) {
            throw patchError("Patch is damaged", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
        } finally {
            inflater.end()
        }
    }

    private fun diffRaw(
        old: ByteArray,
        new: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream(maxOf(64, new.size / 16))
        for (shift in intArrayOf(24, 16, 8, 0)) out.write(MAGIC ushr shift and 0xFF)
        writeVarint(out, old.size.toLong())
        writeCrc(out, old)
        writeVarint(out, new.size.toLong())
        val table = index(old)
        val mask = table.size - 1
        var pendingStart = 0
        var j = 0
        var hash = 0
        var power = 1
        for (k in 1 until BLOCK) power *= HASH_BASE
        var hashed = -2 // start of the window `hash` describes
        while (j + BLOCK <= new.size) {
            if (hashed != j) {
                if (hashed == j - 1) {
                    hash = (hash - (new[j - 1].toInt() and 0xFF) * power) * HASH_BASE + (new[j + BLOCK - 1].toInt() and 0xFF)
                } else {
                    hash = 0
                    for (k in 0 until BLOCK) hash = hash * HASH_BASE + (new[j + k].toInt() and 0xFF)
                }
                hashed = j
            }
            val candidate = table[(hash * -0x61c88647) ushr 7 and mask] - 1
            if (candidate >= 0 && matches(old, candidate, new, j)) {
                var start = candidate
                var from = j
                // grow backwards into the pending insert, then forwards
                while (start > 0 && from > pendingStart && old[start - 1] == new[from - 1]) {
                    start--
                    from--
                }
                var end = j + BLOCK
                var oldEnd = candidate + BLOCK
                while (end < new.size && oldEnd < old.size && new[end] == old[oldEnd]) {
                    end++
                    oldEnd++
                }
                insert(out, new, pendingStart, from)
                writeVarint(out, ((end - from).toLong() shl 1) or 1)
                writeVarint(out, start.toLong())
                pendingStart = end
                j = end
            } else {
                j++
            }
        }
        insert(out, new, pendingStart, new.size)
        return out.toByteArray()
    }

    /** Applies [patch] to [old]. Throws [PatchException] when the patch is for other bytes or is damaged. */
    public fun apply(
        old: ByteArray,
        patch: ByteArray,
    ): ByteArray {
        if (patch.size >= 4 && patch[0] == 'M'.code.toByte() && patch[1] == 'P'.code.toByte() && patch[2] == 'D'.code.toByte() && patch[3] == '2'.code.toByte()) {
            return apply(old, unpack(patch))
        }
        val r = Reader(patch)
        if (patch.size < 4 || r.int() != MAGIC) throw patchError("Not a Morpho patch", com.morpho.core.error.MorphoException.Code.PATCH_NOT_A_PATCH)
        val baseLen = r.varint()
        if (baseLen != old.size.toLong()) throw patchError("Patch is for a file of a different size", com.morpho.core.error.MorphoException.Code.PATCH_WRONG_BASE, "${old.size} bytes", "$baseLen bytes")
        val baseCrc = r.bytes(4)
        val crc = crc(old)
        if (baseCrc[0] != (crc ushr 24).toByte() || baseCrc[1] != (crc ushr 16).toByte() || baseCrc[2] != (crc ushr 8).toByte() || baseCrc[3] != crc.toByte()) {
            throw patchError("Patch is for a different file (checksum differs)", com.morpho.core.error.MorphoException.Code.PATCH_WRONG_BASE)
        }
        val newLen = r.varint()
        if (newLen < 0 || newLen > MAX_SIZE) throw patchError("Patch announces an unreasonable size", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT, "0..$MAX_SIZE bytes", "$newLen bytes")
        val out = ByteArray(newLen.toInt())
        var at = 0
        while (at < out.size) {
            val head = r.varint()
            val len = head ushr 1
            if (len <= 0 || len > out.size - at) throw patchError("Patch operation does not fit the announced size", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
            if (head and 1L == 1L) {
                val off = r.varint()
                if (off < 0 || off + len > old.size) throw patchError("Patch copies outside the old file", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
                System.arraycopy(old, off.toInt(), out, at, len.toInt())
            } else {
                r.copyTo(out, at, len.toInt())
            }
            at += len.toInt()
        }
        if (!r.atEnd()) throw patchError("Patch has data after the last operation", com.morpho.core.error.MorphoException.Code.PATCH_CORRUPT)
        return out
    }

    private fun crc(bytes: ByteArray): Long = java.util.zip.CRC32().also { it.update(bytes, 0, bytes.size) }.value

    private fun writeCrc(
        out: ByteArrayOutputStream,
        bytes: ByteArray,
    ) {
        val c = crc(bytes)
        for (shift in intArrayOf(24, 16, 8, 0)) out.write((c ushr shift).toInt() and 0xFF)
    }

    private const val MAX_SIZE = 256L * 1024 * 1024

    private fun matches(
        old: ByteArray,
        a: Int,
        new: ByteArray,
        b: Int,
    ): Boolean {
        if (a + BLOCK > old.size) return false
        for (k in 0 until BLOCK) if (old[a + k] != new[b + k]) return false
        return true
    }

    /** Position (plus one) of the latest old block for each hash slot; 0 means empty. */
    private fun index(old: ByteArray): IntArray {
        var size = 1024
        while (size < old.size * 2 && size < (1 shl 26)) size = size shl 1
        val table = IntArray(size)
        if (old.size < BLOCK) return table
        var power = 1
        for (k in 1 until BLOCK) power *= HASH_BASE
        var hash = 0
        for (k in 0 until BLOCK) hash = hash * HASH_BASE + (old[k].toInt() and 0xFF)
        var i = 0
        while (true) {
            val slot = (hash * -0x61c88647) ushr 7 and (size - 1)
            // keep the earliest block for a slot: later copies of the same bytes are found by their own windows
            if (table[slot] == 0) table[slot] = i + 1
            if (i + BLOCK >= old.size) break
            hash = (hash - (old[i].toInt() and 0xFF) * power) * HASH_BASE + (old[i + BLOCK].toInt() and 0xFF)
            i++
        }
        return table
    }

    private fun insert(
        out: ByteArrayOutputStream,
        new: ByteArray,
        from: Int,
        to: Int,
    ) {
        if (to <= from) return
        writeVarint(out, (to - from).toLong() shl 1)
        out.write(new, from, to - from)
    }

    private fun writeVarint(
        out: ByteArrayOutputStream,
        value: Long,
    ) {
        var v = value
        while (v >= 0x80) {
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        out.write(v.toInt())
    }

    private class Reader(
        private val b: ByteArray,
    ) {
        private var p = 0

        fun atEnd(): Boolean = p == b.size

        fun int(): Int {
            if (p + 4 > b.size) throw patchError("Patch is cut short", com.morpho.core.error.MorphoException.Code.PATCH_TRUNCATED)
            var v = 0
            repeat(4) { v = (v shl 8) or (b[p++].toInt() and 0xFF) }
            return v
        }

        fun varint(): Long {
            var shift = 0
            var v = 0L
            while (true) {
                if (p >= b.size || shift > 56) throw patchError("Patch is cut short or damaged", com.morpho.core.error.MorphoException.Code.PATCH_TRUNCATED)
                val x = b[p++].toInt()
                v = v or ((x and 0x7F).toLong() shl shift)
                if (x and 0x80 == 0) return v
                shift += 7
            }
        }

        fun bytes(n: Int): ByteArray {
            if (p + n > b.size) throw patchError("Patch is cut short", com.morpho.core.error.MorphoException.Code.PATCH_TRUNCATED)
            return b.copyOfRange(p, p + n).also { p += n }
        }

        fun copyTo(
            dst: ByteArray,
            at: Int,
            n: Int,
        ) {
            if (p + n > b.size) throw patchError("Patch is cut short", com.morpho.core.error.MorphoException.Code.PATCH_TRUNCATED)
            System.arraycopy(b, p, dst, at, n)
            p += n
        }
    }
}
