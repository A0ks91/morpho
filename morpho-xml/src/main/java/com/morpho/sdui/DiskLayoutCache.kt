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
 * wrapper parse, one sequential read. An entry also carries the layout pre-compiled to MRPH binary
 * (with its data block) when the text parsed, so a warm start decodes about 8x faster than it parses text. Legacy `.json` wrapper files are ignored (treated as a miss).
 */
public class DiskLayoutCache(
    private val dir: File,
) {
    public fun read(key: String): SduiEngine.CachedLayout? =
        try {
            val f = file(key)
            if (!f.exists()) null else DataInputStream(FileInputStream(f).buffered()).use { decode(it) }
        } catch (e: Exception) {
            null // corrupt entry behaves like a miss
        }

    public fun write(
        key: String,
        v: SduiEngine.CachedLayout,
    ) {
        try {
            dir.mkdirs()
            val target = file(key)
            val tmp = File(dir, target.name + ".tmp")
            DataOutputStream(FileOutputStream(tmp).buffered()).use { encode(it, v) }
            if (!tmp.renameTo(target)) tmp.delete()
        } catch (e: Exception) {
            // best effort: the in-memory cache still works
        }
    }

    public fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }

    // getInstance does a provider lookup every call; the digest is not
    // thread-safe, so it lives in a ThreadLocal. (write() also hashed the
    // key twice - once for the temp file, once for the rename target.)
    private val sha256 = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }

    private fun file(key: String): File {
        val d = sha256.get()!!.digest(key.toByteArray())
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            val i = b.toInt() and 0xff
            sb.append(HEX[i ushr 4]).append(HEX[i and 15])
        }
        return File(dir, sb.append(".mrpc").toString())
    }

    public companion object {
        private const val MAGIC = 0x4D525043 // "MRPC"
        private const val FORMAT = 2
        private val HEX = "0123456789abcdef".toCharArray()

        public fun encode(
            out: DataOutputStream,
            v: SduiEngine.CachedLayout,
        ) {
            out.writeInt(MAGIC)
            out.writeByte(FORMAT)
            out.writeInt(v.version)
            out.writeLong(v.cachedAt)
            writeOpt(out, v.etag)
            writeOpt(out, v.lastModified)
            val body = v.json.toByteArray(Charsets.UTF_8)
            out.writeInt(body.size)
            out.write(body)
            val bin = v.binary
            if (bin == null) {
                out.writeInt(-1)
            } else {
                out.writeInt(bin.size)
                out.write(bin)
            }
        }

        public fun decode(inp: DataInputStream): SduiEngine.CachedLayout {
            if (!(inp.readInt() == MAGIC && inp.readUnsignedByte() == FORMAT)) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.CACHE, "not an MRPC entry")
            val version = inp.readInt()
            val at = inp.readLong()
            val etag = readOpt(inp)
            val lm = readOpt(inp)
            val body = ByteArray(boundedSize(inp, inp.readInt())).also { inp.readFully(it) }
            val binLen = inp.readInt()
            val bin = if (binLen < 0) null else ByteArray(boundedSize(inp, binLen)).also { inp.readFully(it) }
            return SduiEngine.CachedLayout(String(body, Charsets.UTF_8), version, etag, lm, at, bin)
        }

        /** A corrupt length must not allocate beyond what the entry actually holds (full review F12). */
        private fun boundedSize(
            inp: DataInputStream,
            n: Int,
        ): Int {
            if (!(n >= 0 && n <= inp.available())) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.CACHE, "corrupt length $n")
            return n
        }

        private fun writeOpt(
            out: DataOutputStream,
            s: String?,
        ) {
            if (s == null) {
                out.writeShort(-1)
                return
            }
            val b = s.toByteArray(Charsets.UTF_8)
            if (b.size > Short.MAX_VALUE) { // a length that wraps negative would corrupt the entry; drop the validator
                out.writeShort(-1)
                return
            }
            out.writeShort(b.size)
            out.write(b)
        }

        private fun readOpt(inp: DataInputStream): String? {
            val n = inp.readShort().toInt()
            if (n < 0) return null
            return String(ByteArray(n).also { inp.readFully(it) }, Charsets.UTF_8)
        }
    }
}
