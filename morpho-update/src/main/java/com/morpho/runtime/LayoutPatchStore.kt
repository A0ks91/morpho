package com.morpho.runtime

import com.morpho.core.error.ErrorContext
import com.morpho.core.error.MorphoException
import com.morpho.core.parser.MorphoBinaryException

/**
 * The on-disk form of a persisted layout patch: one binary envelope, written and read in a single
 * forward pass, so an app start never parses JSON to bring a patch back. It wraps the patch exactly
 * as it arrived (the canonical ops JSON for a manifest-inline patch, the MVP payload for a
 * downloaded one) plus the integrity data restore verifies before anything registers: the manifest
 * sha256 of those source bytes, the optional signature, and the device [LayoutPatchSeal].
 *
 * ```
 * "MVP" 0x02
 * layout:    varint byte length, UTF-8 bytes
 * sha256:    varint byte length, UTF-8 bytes (hash of source)
 * signature: varint byte length, bytes (length 0 when unsigned)
 * seal:      varint byte length, UTF-8 bytes
 * format:    one byte (FORMAT_JSON_OPS or FORMAT_MVP)
 * source:    varint byte length, the source bytes
 * ```
 */
internal object LayoutPatchStore {
    const val FORMAT_JSON_OPS = 0
    const val FORMAT_MVP = 1

    private val MAGIC = byteArrayOf('M'.code.toByte(), 'V'.code.toByte(), 'P'.code.toByte(), 2)

    fun isStoreEnvelope(head: ByteArray, length: Int = head.size): Boolean =
        length >= 4 && head[0] == MAGIC[0] && head[1] == MAGIC[1] && head[2] == MAGIC[2] && head[3] == 2.toByte()

    class Stored(
        val layout: String,
        val sha256: String,
        val signature: ByteArray?,
        val seal: String,
        val format: Int,
        val source: ByteArray,
    )

    fun encode(
        layout: String,
        sha256: String,
        signature: ByteArray?,
        seal: String,
        format: Int,
        source: ByteArray,
    ): ByteArray {
        val out = java.io.ByteArrayOutputStream(source.size + 200)
        out.write(MAGIC)
        writeString(out, layout)
        writeString(out, sha256)
        val sig = signature ?: ByteArray(0)
        writeVarint(out, sig.size)
        out.write(sig)
        writeString(out, seal)
        out.write(format)
        writeVarint(out, source.size)
        out.write(source)
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): Stored {
        var p = 0

        fun fail(msg: String): MorphoBinaryException =
            MorphoBinaryException(msg, null, ErrorContext(source = "layout patch store", offset = p.toLong()), MorphoException.Code.BINARY_FORMAT)

        fun need(n: Int) {
            if (n < 0 || p + n > bytes.size) throw fail("Unexpected end of stored patch")
        }

        fun varint(): Int {
            var r = 0
            var s = 0
            while (true) {
                need(1)
                val x = bytes[p++].toInt() and 0xFF
                r = r or ((x and 0x7F) shl s)
                if (x and 0x80 == 0) return r
                s += 7
                if (s > 28) throw fail("Varint too long")
            }
        }

        fun string(): String {
            val n = varint()
            need(n)
            val s = String(bytes, p, n, Charsets.UTF_8)
            p += n
            return s
        }

        fun bytes(): ByteArray {
            val n = varint()
            need(n)
            val out = bytes.copyOfRange(p, p + n)
            p += n
            return out
        }

        need(4)
        if (!isStoreEnvelope(bytes)) throw fail("Not a layout patch store envelope")
        p = 4
        val stored = Stored(string(), string(), bytes().let { if (it.isEmpty()) null else it }, string(), varint().also { if (it != FORMAT_JSON_OPS && it != FORMAT_MVP) throw fail("Unknown source format") }, bytes())
        if (p != bytes.size) throw fail("Trailing bytes after the source")
        return stored
    }

    private fun writeVarint(out: java.io.ByteArrayOutputStream, v: Int) {
        var x = v
        while (x and 0x7F.inv() != 0) {
            out.write((x and 0x7F) or 0x80)
            x = x ushr 7
        }
        out.write(x)
    }

    private fun writeString(out: java.io.ByteArrayOutputStream, s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        writeVarint(out, b.size)
        out.write(b)
    }
}
