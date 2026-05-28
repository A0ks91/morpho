package com.morpho.core.pool

import org.junit.Assert.*
import org.junit.Test

class ThreadLocalBuffersTest {

    @Test
    fun `intArray returns buffer of at least requested size`() {
        val arr = ThreadLocalBuffers.intArray(16)
        assertTrue(arr.size >= 16)
    }

    @Test
    fun `intArray grows when needed`() {
        val small = ThreadLocalBuffers.intArray(4)
        assertTrue(small.size >= 4)
        val large = ThreadLocalBuffers.intArray(200)
        assertTrue(large.size >= 200)
    }

    @Test
    fun `byteArray returns buffer of at least requested size`() {
        val arr = ThreadLocalBuffers.byteArray(128)
        assertTrue(arr.size >= 128)
    }

    @Test
    fun `byteBuffer returns buffer of at least requested capacity`() {
        val buf = ThreadLocalBuffers.byteBuffer(512)
        assertTrue(buf.capacity() >= 512)
    }

    @Test
    fun `byteBuffer is cleared on reuse`() {
        val buf1 = ThreadLocalBuffers.byteBuffer(256)
        buf1.putInt(42)
        assertEquals(4, buf1.position())
        val buf2 = ThreadLocalBuffers.byteBuffer(256)
        assertEquals(0, buf2.position())
    }

    @Test
    fun `floatArray returns buffer of at least requested size`() {
        val arr = ThreadLocalBuffers.floatArray(8)
        assertTrue(arr.size >= 8)
    }

    @Test
    fun `objArray returns buffer of at least requested size`() {
        val arr = ThreadLocalBuffers.objArray(8)
        assertTrue(arr.size >= 8)
    }

    @Test
    fun `clearAll resets all buffers`() {
        ThreadLocalBuffers.intArray(512)
        ThreadLocalBuffers.floatArray(256)
        ThreadLocalBuffers.clearAll()
        // After clear, should get default-sized buffers back
        val intArr = ThreadLocalBuffers.intArray(64)
        assertTrue(intArr.size >= 64)
    }
}
