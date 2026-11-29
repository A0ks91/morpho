package com.morpho.core.inflate

import android.content.Context
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser.DataBlock
import java.io.File
import java.security.MessageDigest

/**
 * Remembers a layout that arrived as text as MRPH binary, keyed by the SHA-256 of its bytes, so
 * opening the same layout again decodes it instead of parsing it.
 *
 * This is for layouts that come from a server and are inflated once: a layout with a cache key is
 * already remembered by the engine, and a shipped layout is precompiled at build time. Opt-in: the
 * in-memory map always works, and nothing touches the disk until [install] is called.
 *
 * The entry holds the parsed tree and its data block, not the compiled blueprint, so a hit is
 * exactly as safe as a fresh parse: the blueprint is still compiled from the same tree.
 */
public object LayoutBinaryCache {
    private const val MEMORY_ENTRIES = 16
    private const val DEFAULT_MAX_BYTES = 4L * 1024 * 1024

    /** The tree a text parsed into, with its data block. */
    @com.morpho.annot.MorphoInternalApi
    public class Entry(
        public val node: LayoutNode,
        public val data: DataBlock?,
    )

    private val memory =
        object : LinkedHashMap<String, Entry>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > MEMORY_ENTRIES
        }

    @Volatile
    private var dir: File? = null

    @Volatile
    private var maxBytes: Long = DEFAULT_MAX_BYTES

    /** Turns the disk half on, under `context.cacheDir/morpho-layouts`, capped at [maxBytes]. */
    public fun install(
        context: Context,
        maxBytes: Long = DEFAULT_MAX_BYTES,
    ) {
        dir = File(context.applicationContext.cacheDir, "morpho-layouts")
        this.maxBytes = maxBytes
    }

    public fun uninstall() {
        dir = null
        synchronized(memory) { memory.clear() }
    }

    public fun clear() {
        synchronized(memory) { memory.clear() }
        dir?.listFiles()?.forEach { it.delete() }
    }

    /** The tree this exact text was parsed into before, or null. */
    public fun read(bytes: ByteArray): LayoutNode? = readEntry(bytes)?.node

    /** The whole entry (tree and data block), for the engine. [read] when only the tree is needed. */
    @com.morpho.annot.MorphoInternalApi
    public fun readEntry(bytes: ByteArray): Entry? {
        val key = key(bytes)
        synchronized(memory) { memory[key] }?.let { return it }
        val d = dir ?: return null
        val f = File(d, "$key.mrph")
        if (!f.isFile) return null
        return try {
            val (node, data) = MorphoBinary.decodeWithData(f.readBytes())
            Entry(node, data).also { e -> synchronized(memory) { memory[key] = e } }
        } catch (e: Exception) {
            f.delete() // a corrupt entry behaves like a miss
            null
        }
    }

    /** Stores the tree [node] that [bytes] parsed into, in memory and, when installed, on disk. */
    public fun write(
        bytes: ByteArray,
        node: LayoutNode,
        data: DataBlock? = null,
    ) {
        val key = key(bytes)
        synchronized(memory) { memory[key] = Entry(node, data) }
        val d = dir ?: return
        try {
            d.mkdirs()
            val target = File(d, "$key.mrph")
            val tmp = File(d, "$key.tmp")
            tmp.writeBytes(MorphoBinary.encode(node, data))
            if (!tmp.renameTo(target)) tmp.delete()
            evict(d)
        } catch (e: Exception) {
            // best effort: the in-memory entry still works
        }
    }

    /** Deletes the oldest entries until the directory fits in [maxBytes]. */
    private fun evict(d: File) {
        val files = d.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxBytes) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total <= maxBytes) break
            val len = f.length()
            if (f.delete()) total -= len
        }
    }

    private val digest = ThreadLocal.withInitial { MessageDigest.getInstance("SHA-256") }

    private fun key(bytes: ByteArray): String {
        val d = digest.get()!!.digest(bytes)
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            val v = b.toInt() and 0xff
            sb.append(HEX[v ushr 4]).append(HEX[v and 15])
        }
        return sb.toString()
    }

    private const val HEX = "0123456789abcdef"
}
