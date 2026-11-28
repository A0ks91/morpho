package com.morpho.core.pool

import java.nio.ByteBuffer

@com.morpho.annot.MorphoInternalApi public object ThreadLocalBuffers {
    private val intArrayTL = ThreadLocal.withInitial { IntArray(64) }
    private val byteArrayTL = ThreadLocal.withInitial { ByteArray(4096) }
    private val byteBufferTL = ThreadLocal.withInitial { ByteBuffer.allocateDirect(4096) }
    private val floatArrayTL = ThreadLocal.withInitial { FloatArray(32) }
    private val objArrayTL = ThreadLocal.withInitial { arrayOfNulls<Any?>(32) }

    public fun intArray(minSize: Int): IntArray {
        val arr = intArrayTL.get()!!
        return if (arr.size >= minSize) {
            arr
        } else {
            IntArray(minSize).also { intArrayTL.set(it) }
        }
    }

    public fun byteArray(minSize: Int): ByteArray {
        val arr = byteArrayTL.get()!!
        return if (arr.size >= minSize) {
            arr
        } else {
            ByteArray(minSize).also { byteArrayTL.set(it) }
        }
    }

    public fun byteBuffer(minSize: Int): ByteBuffer {
        val buf = byteBufferTL.get()!!
        return if (buf.capacity() >= minSize) {
            buf.clear()
            buf
        } else {
            ByteBuffer.allocateDirect(minSize).also { byteBufferTL.set(it) }
        }
    }

    public fun floatArray(minSize: Int): FloatArray {
        val arr = floatArrayTL.get()!!
        return if (arr.size >= minSize) {
            arr
        } else {
            FloatArray(minSize).also { floatArrayTL.set(it) }
        }
    }

    public fun objArray(minSize: Int): Array<Any?> {
        val arr = objArrayTL.get()!!
        return if (arr.size >= minSize) {
            arr
        } else {
            arrayOfNulls<Any?>(minSize).also { objArrayTL.set(it) }
        }
    }

    public fun clearAll() {
        // remove(), not set(new): a fresh array still pins the memory to the
        // thread forever (review memory notes).
        intArrayTL.remove()
        byteArrayTL.remove()
        byteBufferTL.remove()
        floatArrayTL.remove()
        objArrayTL.remove()
    }
}
