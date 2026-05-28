package com.morpho.core.pool

class MorphoArena(private val capacity: Int = 64 * 1024) {
    private val buffer = ByteArray(capacity)
    private var offset = 0

    fun reset() {
        offset = 0
    }

    fun remaining(): Int = capacity - offset

    fun alloc(size: Int): ArenaBlock {
        val start = offset
        offset += size
        if (offset > capacity) {
            throw ArenaOverflowException("Arena capacity $capacity exhausted")
        }
        return ArenaBlock(buffer, start, size)
    }

    fun allocIntArray(size: Int): IntArrayView {
        val start = offset
        val bytesNeeded = size * 4
        offset += bytesNeeded
        if (offset > capacity) {
            throw ArenaOverflowException("Arena capacity $capacity exhausted allocating IntArray($size)")
        }
        return IntArrayView(buffer, start, size)
    }

    fun allocFloatArray(size: Int): FloatArrayView {
        val start = offset
        val bytesNeeded = size * 4
        offset += bytesNeeded
        if (offset > capacity) {
            throw ArenaOverflowException("Arena capacity $capacity exhausted allocating FloatArray($size)")
        }
        return FloatArrayView(buffer, start, size)
    }

    class IntArrayView(
        private val buf: ByteArray,
        private val start: Int,
        val size: Int
    ) {
        fun get(index: Int): Int {
            val pos = start + index * 4
            return ((buf[pos].toInt() and 0xFF) shl 24) or
                    ((buf[pos + 1].toInt() and 0xFF) shl 16) or
                    ((buf[pos + 2].toInt() and 0xFF) shl 8) or
                    (buf[pos + 3].toInt() and 0xFF)
        }

        fun set(index: Int, value: Int) {
            val pos = start + index * 4
            buf[pos] = (value shr 24).toByte()
            buf[pos + 1] = (value shr 16).toByte()
            buf[pos + 2] = (value shr 8).toByte()
            buf[pos + 3] = value.toByte()
        }

        fun fill(value: Int) {
            for (i in 0 until size) set(i, value)
        }
    }

    class FloatArrayView(
        private val buf: ByteArray,
        private val start: Int,
        val size: Int
    ) {
        fun get(index: Int): Float {
            val pos = start + index * 4
            val bits = ((buf[pos].toInt() and 0xFF) shl 24) or
                    ((buf[pos + 1].toInt() and 0xFF) shl 16) or
                    ((buf[pos + 2].toInt() and 0xFF) shl 8) or
                    (buf[pos + 3].toInt() and 0xFF)
            return Float.fromBits(bits)
        }

        fun set(index: Int, value: Float) {
            val bits = value.toRawBits()
            val pos = start + index * 4
            buf[pos] = (bits shr 24).toByte()
            buf[pos + 1] = (bits shr 16).toByte()
            buf[pos + 2] = (bits shr 8).toByte()
            buf[pos + 3] = bits.toByte()
        }
    }

    class ArenaBlock(
        private val buf: ByteArray,
        private val start: Int,
        val size: Int
    ) {
        fun getInt(index: Int): Int {
            val pos = start + index * 4
            return ((buf[pos].toInt() and 0xFF) shl 24) or
                    ((buf[pos + 1].toInt() and 0xFF) shl 16) or
                    ((buf[pos + 2].toInt() and 0xFF) shl 8) or
                    (buf[pos + 3].toInt() and 0xFF)
        }

        fun setInt(index: Int, value: Int) {
            val pos = start + index * 4
            buf[pos] = (value shr 24).toByte()
            buf[pos + 1] = (value shr 16).toByte()
            buf[pos + 2] = (value shr 8).toByte()
            buf[pos + 3] = value.toByte()
        }
    }
}

class ArenaOverflowException(message: String) : RuntimeException(message)
