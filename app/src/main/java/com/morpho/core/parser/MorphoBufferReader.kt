package com.morpho.core.parser

import com.morpho.core.pool.ThreadLocalBuffers
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

object MorphoBufferReaderPool {
    private val pool = java.util.ArrayDeque<ByteBuffer>(4)
    private val counter = AtomicInteger(0)
    private const val MAX_POOL_SIZE = 4
    
    fun acquire(size: Int = 1024 * 128): ByteBuffer {
        synchronized(pool) {
            return pool.pollFirst()?.apply { rewind() } 
                ?: ByteBuffer.allocateDirect(size.coerceAtLeast(1024))
        }
    }
    
    fun release(buffer: ByteBuffer) {
        buffer.clear()
        if (counter.incrementAndGet() <= MAX_POOL_SIZE) {
            synchronized(pool) {
                if (pool.size < MAX_POOL_SIZE) pool.add(buffer)
            }
        }
    }
}

class MorphoBufferReader(private val buf: ByteBuffer) {
    @PublishedApi
    internal val stringPool = arrayOfNulls<String>(256)
    private var poolSize = 0
    private var treeStartOffset = 0
    
    init {
        buf.position(0)
        val magic = ByteArray(4)
        buf.get(magic)
        if (String(magic, StandardCharsets.US_ASCII) != "MRPH") {
            throw IllegalArgumentException("Invalid Morpho Binary")
        }
        buf.getInt()
        
        val currentPos = buf.position()
        val poolOffset = buf.getInt()
        
        buf.position(poolOffset)
        val size = buf.getInt()
        poolSize = size
        for (i in 0 until size) {
            val length = buf.getInt()
            val poolBytes = ThreadLocalBuffers.byteArray(length)
            buf.get(poolBytes, 0, length)
            val str = String(poolBytes, 0, length, StandardCharsets.UTF_8)
            stringPool[i] = str.intern()
        }
        
        treeStartOffset = currentPos + 4
        buf.position(treeStartOffset)
    }

    fun getString(id: Int): String? = stringPool[id]

    fun moveToRoot() = buf.position(treeStartOffset)

    fun readPackedAttr(out: AttrResult) {
        out.key = buf.int
        out.type = buf.get().toInt()
        when (out.type) {
            1 -> out.longValue = java.lang.Double.doubleToRawLongBits(buf.double)
            2 -> out.longValue = if (buf.get().toInt() == 1) 1L else 0L
            else -> out.longValue = buf.int.toLong()
        }
    }
}

class AttrResult {
    @JvmField var key: Int = 0
    @JvmField var type: Int = 0
    @JvmField var longValue: Long = 0
    
    fun asDouble(): Double = java.lang.Double.longBitsToDouble(longValue)
    fun asBoolean(): Boolean = longValue == 1L
    fun asStringId(): Int = longValue.toInt()
    
    fun reset() { key = 0; type = 0; longValue = 0 }
}
