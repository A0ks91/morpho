package com.morpho.core.ir

import android.content.Context
import android.util.Log
import com.morpho.core.parser.PackedAttributeArray
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class DirectMappedBinary(private val buffer: ByteBuffer) {
    companion object {
        private const val MAGIC = 0x4D525048
        private const val VERSION = 2
        internal const val HEADER_SIZE = 32
        internal const val NODE_ENTRY_SIZE = 12

        fun mmap(context: Context, file: File): DirectMappedBinary? {
            return try {
                val channel = RandomAccessFile(file, "r").channel
                val buf = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size())
                channel.close()
                buf.order(ByteOrder.LITTLE_ENDIAN)
                if (buf.getInt(0) != MAGIC || buf.getInt(4) != VERSION) return null
                DirectMappedBinary(buf)
            } catch (e: Exception) {
                Log.w("DirectMappedBinary", "Failed to mmap file: ${file.absolutePath}", e)
                null
            }
        }

        fun mmapFromBytes(data: ByteArray): DirectMappedBinary? {
            return try {
                val buf = ByteBuffer.wrap(data)
                buf.order(ByteOrder.LITTLE_ENDIAN)
                if (buf.getInt(0) != MAGIC || buf.getInt(4) != VERSION) return null
                DirectMappedBinary(buf)
            } catch (e: Exception) {
                Log.w("DirectMappedBinary", "Failed to mmap from bytes", e)
                null
            }
        }
    }

    private val nodeCount: Int get() = buffer.getInt(8)
    private val totalAttrs: Int get() = buffer.getInt(12)
    private val attrsBase: Int get() = HEADER_SIZE + nodeCount * NODE_ENTRY_SIZE
    private val keyBlockBase: Int get() = attrsBase
    private val valueBlockBase: Int get() = attrsBase + totalAttrs * 4

    val isValid: Boolean get() = buffer.getInt(0) == MAGIC && buffer.getInt(4) == VERSION

    fun getNodeAttributes(nodeIndex: Int): PackedAttributeArray {
        val entryPos = HEADER_SIZE + nodeIndex * NODE_ENTRY_SIZE
        val offset = buffer.getInt(entryPos)
        val count = buffer.getInt(entryPos + 4)

        val keyStart = keyBlockBase + offset * 4
        val valueStart = valueBlockBase + offset * 4

        val keys = IntArray(count)
        val values = IntArray(count)
        for (i in 0 until count) {
            keys[i] = buffer.getInt(keyStart + i * 4)
            values[i] = buffer.getInt(valueStart + i * 4)
        }
        return PackedAttributeArray.from(keys, values)
    }

    fun getNodeAttrDirect(nodeIndex: Int, attrKey: Int, default: Int = 0): Int {
        val entryPos = HEADER_SIZE + nodeIndex * NODE_ENTRY_SIZE
        val offset = buffer.getInt(entryPos)
        val count = buffer.getInt(entryPos + 4)

        val keyStart = keyBlockBase + offset * 4
        val valueStart = valueBlockBase + offset * 4

        var low = 0
        var high = count - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val midKey = buffer.getInt(keyStart + mid * 4)
            when {
                midKey < attrKey -> low = mid + 1
                midKey > attrKey -> high = mid - 1
                else -> return buffer.getInt(valueStart + mid * 4)
            }
        }
        return default
    }

    fun getNodeAttrCount(nodeIndex: Int): Int {
        val entryPos = HEADER_SIZE + nodeIndex * NODE_ENTRY_SIZE
        return buffer.getInt(entryPos + 8)
    }

    fun getKeys(nodeIndex: Int): IntArray {
        val entryPos = HEADER_SIZE + nodeIndex * NODE_ENTRY_SIZE
        val offset = buffer.getInt(entryPos)
        val count = buffer.getInt(entryPos + 4)
        val keys = IntArray(count)
        val start = keyBlockBase + offset * 4
        for (i in 0 until count) {
            keys[i] = buffer.getInt(start + i * 4)
        }
        return keys
    }

    fun getValues(nodeIndex: Int): IntArray {
        val entryPos = HEADER_SIZE + nodeIndex * NODE_ENTRY_SIZE
        val offset = buffer.getInt(entryPos)
        val count = buffer.getInt(entryPos + 4)
        val values = IntArray(count)
        val start = valueBlockBase + offset * 4
        for (i in 0 until count) {
            values[i] = buffer.getInt(start + i * 4)
        }
        return values
    }

    object Builder {
        private const val MAGIC = 0x4D525048
        private const val VERSION = 2

        fun build(nodeKeys: List<IntArray>, nodeValues: List<IntArray>): ByteBuffer {
            val n = nodeKeys.size
            var totalAttrs = 0
            for (keys in nodeKeys) totalAttrs += keys.size

            val bufSize = HEADER_SIZE + n * NODE_ENTRY_SIZE + totalAttrs * 8
            val buf = ByteBuffer.allocate(bufSize)
            buf.order(ByteOrder.LITTLE_ENDIAN)

            buf.putInt(MAGIC)
            buf.putInt(VERSION)
            buf.putInt(n)
            buf.putInt(totalAttrs)
            buf.putInt(0)
            buf.putInt(0)
            buf.putInt(0)
            buf.putInt(0)

            var attrOffset = 0
            for (i in 0 until n) {
                val entryPos = HEADER_SIZE + i * NODE_ENTRY_SIZE
                val count = nodeKeys[i].size
                buf.putInt(entryPos, attrOffset)
                buf.putInt(entryPos + 4, count)
                buf.putInt(entryPos + 8, count)
                attrOffset += count
            }

            val keyStart = HEADER_SIZE + n * NODE_ENTRY_SIZE
            val valueStart = keyStart + totalAttrs * 4
            var writePos = 0
            for (i in 0 until n) {
                val keys = nodeKeys[i]
                val values = nodeValues[i]
                for (j in keys.indices) {
                    buf.putInt(keyStart + writePos * 4, keys[j])
                    buf.putInt(valueStart + writePos * 4, values[j])
                    writePos++
                }
            }

            return buf
        }
    }
}
