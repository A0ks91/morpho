package com.morpho.sdui

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * File-backed layout store so layouts survive process death and work offline.
 *
 * Entries use a small binary container ("MRPC" magic, version, timestamps, optional validators,
 * then the raw UTF-8 layout) instead of a JSON wrapper: no escaping of the layout text, no
 * wrapper parse, one sequential read. Legacy `.json` wrapper files are ignored (treated as a miss).
 */
internal class DiskLayoutCache(private val dir: File) {
    fun read(key: String): SduiEngine.CachedLayout? = try {
        val f = file(key)
        if (!f.exists()) null else DataInputStream(FileInputStream(f).buffered()).use { decode(it) }
    } catch (e: Exception) {
        null // corrupt entry behaves like a miss
    }

    fun write(key: String, v: SduiEngine.CachedLayout) {
        try {
            dir.mkdirs()
            val tmp = File(dir, file(key).name + ".tmp")
            DataOutputStream(FileOutputStream(tmp).buffered()).use { encode(it, v) }
            if (!tmp.renameTo(file(key))) tmp.delete()
        } catch (e: Exception) {
            // best effort: the in-memory cache still works
        }
    }

    fun clear() { dir.listFiles()?.forEach { it.delete() } }

    private fun file(key: String): File {
        val d = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        val sb = StringBuilder(d.size * 2)
        for (b in d) { val i = b.toInt() and 0xff; sb.append(HEX[i ushr 4]).append(HEX[i and 15]) }
        return File(dir, sb.append(".mrpc").toString())
    }

    internal companion object {
        private const val MAGIC = 0x4D525043 // "MRPC"
        private const val FORMAT = 1
        private val HEX = "0123456789abcdef".toCharArray()

        fun encode(out: DataOutputStream, v: SduiEngine.CachedLayout) {
            out.writeInt(MAGIC); out.writeByte(FORMAT)
            out.writeInt(v.version); out.writeLong(v.cachedAt)
            writeOpt(out, v.etag); writeOpt(out, v.lastModified)
            val body = v.json.toByteArray(Charsets.UTF_8)
            out.writeInt(body.size); out.write(body)
        }

        fun decode(inp: DataInputStream): SduiEngine.CachedLayout {
            require(inp.readInt() == MAGIC && inp.readUnsignedByte() == FORMAT) { "not an MRPC entry" }
            val version = inp.readInt(); val at = inp.readLong()
            val etag = readOpt(inp); val lm = readOpt(inp)
            val body = ByteArray(inp.readInt()).also { inp.readFully(it) }
            return SduiEngine.CachedLayout(String(body, Charsets.UTF_8), version, etag, lm, at)
        }

        private fun writeOpt(out: DataOutputStream, s: String?) {
            if (s == null) { out.writeShort(-1); return }
            val b = s.toByteArray(Charsets.UTF_8); out.writeShort(b.size); out.write(b)
        }

        private fun readOpt(inp: DataInputStream): String? {
            val n = inp.readShort().toInt()
            if (n < 0) return null
            return String(ByteArray(n).also { inp.readFully(it) }, Charsets.UTF_8)
        }
    }
}
