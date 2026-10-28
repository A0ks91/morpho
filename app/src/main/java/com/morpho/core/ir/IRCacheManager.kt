package com.morpho.core.ir

import android.content.Context
import android.util.Log
import android.util.LruCache
import com.morpho.core.pool.ThreadLocalBuffers
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

object IRCacheManager {
    private val memoryCache = LruCache<String, DirectMappedBinary>(16)
    private val binaryCache = LruCache<String, ByteArray>(8)
    private const val VERSION = 2

    private const val MAGIC_MRPH = 0x4D524850

    fun saveDirectMapped(context: Context, key: String, data: ByteBuffer) {
        try {
            val file = getCacheFile(context, key)
            file.parentFile?.mkdirs()
            file.writeBytes(ByteArray(data.remaining()).also { data.get(it) })
            data.rewind()
            DirectMappedBinary.mmapFromBytes(file.readBytes())?.let { memoryCache.put(key, it) }
        } catch (e: Exception) {
            Log.w("IRCacheManager", "Failed to save direct mapped binary for key: $key", e)
        }
    }

    fun loadDirectMapped(context: Context, key: String): DirectMappedBinary? {
        memoryCache.get(key)?.let { return it }

        val file = getCacheFile(context, key)
        if (!file.exists()) return null

        return try {
            val binary = DirectMappedBinary.mmap(context, file)
            if (binary != null) {
                if (binary.isValid) {
                    memoryCache.put(key, binary)
                    binary
                } else null
            } else {
                val bytes = file.readBytes()
                DirectMappedBinary.mmapFromBytes(bytes)?.also { memoryCache.put(key, it) }
            }
        } catch (e: Exception) {
            Log.w("IRCacheManager", "Failed to load direct mapped binary for key: $key", e)
            null
        }
    }

    fun save(context: Context, key: String, data: ByteArray): Boolean {
        return try {
            val file = getCacheFile(context, key)
            file.parentFile?.mkdirs()
            file.writeBytes(data)
            binaryCache.put(key, data)
            true
        } catch (e: Exception) {
            Log.w("IRCacheManager", "Failed to save binary for key: $key", e)
            false
        }
    }

    fun load(context: Context, key: String): ByteArray? {
        binaryCache.get(key)?.let { return it }
        val file = getCacheFile(context, key)
        if (!file.exists()) return null
        return try {
            val bytes = file.readBytes()
            binaryCache.put(key, bytes)
            bytes
        } catch (e: Exception) {
            Log.w("IRCacheManager", "Failed to load binary for key: $key", e)
            null
        }
    }

    fun contains(context: Context, key: String): Boolean {
        if (memoryCache.get(key) != null) return true
        if (binaryCache.get(key) != null) return true
        return getCacheFile(context, key).exists()
    }

    fun remove(context: Context, key: String) {
        memoryCache.remove(key)
        binaryCache.remove(key)
        getCacheFile(context, key).delete()
    }

    fun clear() {
        memoryCache.evictAll()
        binaryCache.evictAll()
    }

    private fun getCacheFile(context: Context, key: String): File {
        return File(File(context.filesDir, "morpho_ir"), "$key.mir")
    }
}

object IREncoder {
    private const val MAGIC = 0x4D5248
    private const val ENC_VERSION = 1
    private const val INITIAL_CAPACITY = 512

    fun encode(node: com.morpho.core.parser.LayoutNode): ByteArray {
        val estimate = estimateSize(node)
        val buf = ThreadLocalBuffers.byteBuffer(maxOf(estimate, INITIAL_CAPACITY))
        buf.order(ByteOrder.LITTLE_ENDIAN)
        buf.put(MAGIC.toByte()).put((MAGIC shr 8).toByte()).put((MAGIC shr 16).toByte())
        buf.put(ENC_VERSION.toByte())
        encodeNode(node, buf)
        buf.flip()
        val result = ByteArray(buf.remaining())
        buf.get(result)
        return result
    }

    private fun estimateSize(node: com.morpho.core.parser.LayoutNode): Int {
        var size = 64
        node.type.let { size += 4 + it.length }
        node.id?.let { size += 4 + it.length }
        node.attributes?.size?.let { size += it * 64 }
        node.children?.size?.let { size += it * 128 }
        return size
    }

    private fun encodeNode(node: com.morpho.core.parser.LayoutNode, buf: ByteBuffer) {
        writeString(buf, node.type)
        writeString(buf, node.id ?: "")

        val lp = node.layoutParams
        writeVarInt(buf, lp?.get("width") as? Int ?: -1)
        writeVarInt(buf, lp?.get("height") as? Int ?: -1)

        val attrs = node.attributes
        if (!attrs.isNullOrEmpty()) {
            writeVarInt(buf, attrs.size)
            attrs.forEach { (k, v) ->
                writeString(buf, k)
                writeString(buf, v?.toString() ?: "")
            }
        } else {
            buf.put(0)
        }

        val bindings = node.bindings
        if (!bindings.isNullOrEmpty()) {
            writeVarInt(buf, bindings.size)
            bindings.forEach { (k, v) ->
                writeString(buf, k)
                writeString(buf, v)
            }
        } else {
            buf.put(0)
        }

        val children = node.children
        if (!children.isNullOrEmpty()) {
            writeVarInt(buf, children.size)
            children.forEach { encodeNode(it, buf) }
        } else {
            buf.put(0)
        }
    }

    private fun writeString(buf: ByteBuffer, s: String) {
        val bytes = s.toByteArray()
        writeVarInt(buf, bytes.size)
        buf.put(bytes)
    }

    private fun writeVarInt(buf: ByteBuffer, v: Int) {
        if (v < 0) {
            buf.put((-1 shl 1).or(1).toByte())
        } else if (v < 64) {
            buf.put((v shl 1).or(0).toByte())
        } else if (v < 8192) {
            buf.put(((v and 0x3F) shl 2).or(1).toByte())
            buf.put((v shr 6).toByte())
        } else {
            buf.put(((v and 0x0F) shl 4).or(3).toByte())
            buf.put((v shr 4).toByte())
            buf.put((v shr 12).toByte())
        }
    }
}

object IRDecoder {
    private const val MAGIC = 0x4D5248

    fun decode(data: ByteArray): com.morpho.core.parser.LayoutNode {
        if (data.size < 4) throw IllegalArgumentException("Invalid IR")
        val buf = ByteBuffer.wrap(data)
        buf.order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.get().toInt() or (buf.get().toInt() shl 8) or (buf.get().toInt() shl 16)
        if (magic != MAGIC) throw IllegalArgumentException("Invalid magic")
        return decodeNode(buf)
    }

    fun decodeToPacked(data: ByteArray): List<PackedAttrNode> {
        if (data.size < 4) throw IllegalArgumentException("Invalid IR")
        val buf = ByteBuffer.wrap(data)
        buf.order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.get().toInt() or (buf.get().toInt() shl 8) or (buf.get().toInt() shl 16)
        if (magic != MAGIC) throw IllegalArgumentException("Invalid magic")
        val nodes = mutableListOf<PackedAttrNode>()
        decodeNodes(buf, nodes)
        return nodes
    }

    private fun decodeNodes(buf: ByteBuffer, out: MutableList<PackedAttrNode>) {
        val type = readString(buf)
        val id = readString(buf).takeIf { it.isNotBlank() }
        val width = readVarInt(buf)
        val height = readVarInt(buf)

        val attrCount = readVarInt(buf)
        val keys = IntArray(attrCount)
        val values = IntArray(attrCount)
        var ai = 0
        repeat(attrCount) {
            keys[ai] = com.morpho.core.render.Attr.fromString(readString(buf))
            val v = readString(buf)
            values[ai] = when {
                v.toIntOrNull() != null -> v.toInt()
                else -> 0
            }
            ai++
        }

        val bindingCount = readVarInt(buf)
        repeat(bindingCount) { readString(buf); readString(buf) }

        val childCount = readVarInt(buf)
        val children = mutableListOf<PackedAttrNode>()
        repeat(childCount) { decodeNodes(buf, children) }

        out.add(PackedAttrNode(type, id, width, height, keys, values, children))
    }

    private fun decodeNode(buf: ByteBuffer): com.morpho.core.parser.LayoutNode {
        val type = readString(buf)
        val id = readString(buf).takeIf { it.isNotBlank() }
        val width = readVarInt(buf)
        val height = readVarInt(buf)

        val lp = if (width >= 0 || height >= 0) {
            mutableMapOf<String, Any>().apply {
                if (width >= 0) put("width", width)
                if (height >= 0) put("height", height)
            }
        } else null

        val attrCount = readVarInt(buf)
        val attrs = if (attrCount > 0) {
            mutableMapOf<String, Any>().apply {
                repeat(attrCount) {
                    put(readString(buf), readString(buf))
                }
            }
        } else null

        val bindingCount = readVarInt(buf)
        val bindings = if (bindingCount > 0) {
            mutableMapOf<String, String>().apply {
                repeat(bindingCount) {
                    put(readString(buf), readString(buf))
                }
            }
        } else null

        val childCount = readVarInt(buf)
        val children = if (childCount > 0) {
            mutableListOf<com.morpho.core.parser.LayoutNode>().apply {
                repeat(childCount) { add(decodeNode(buf)) }
            }
        } else null

        return com.morpho.core.parser.LayoutNode(
            type = type,
            id = id,
            layoutParams = lp as Map<String, Any>?,
            attributes = attrs as Map<String, Any>?,
            children = children,
            bindings = bindings
        )
    }

    private fun readString(buf: ByteBuffer): String {
        val len = readVarInt(buf)
        if (len <= 0) return ""
        val bytes = ByteArray(len)
        buf.get(bytes)
        return String(bytes)
    }

    private fun readVarInt(buf: ByteBuffer): Int {
        val first = buf.get().toInt()
        return when (first and 0x03) {
            0 -> first shr 1
            1 -> (first shr 2) or ((buf.get().toInt() and 0x3F) shl 6)
            2 -> (first shr 4) or ((buf.get().toInt() and 0x0F) shl 12) or ((buf.get().toInt() and 0xFF) shl 4)
            else -> -(first shr 1)
        }
    }
}

data class PackedAttrNode(
    val type: String,
    val id: String?,
    val width: Int,
    val height: Int,
    val keys: IntArray,
    val values: IntArray,
    val children: List<PackedAttrNode>
)
