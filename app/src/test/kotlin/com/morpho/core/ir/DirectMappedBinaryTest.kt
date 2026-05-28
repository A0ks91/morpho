package com.morpho.core.ir

import org.junit.Assert.*
import org.junit.Test

class DirectMappedBinaryTest {

    @Test
    fun `build and read back`() {
        val nodeKeys = listOf(
            intArrayOf(1, 2, 3),
            intArrayOf(100, 101)
        )
        val nodeValues = listOf(
            intArrayOf(0, 0xFF, 24),
            intArrayOf(200, 14)
        )
        val buf = DirectMappedBinary.Builder.build(nodeKeys, nodeValues)
        val binary = DirectMappedBinary.mmapFromBytes(buf.array())
        assertNotNull(binary)
        assertTrue(binary!!.isValid)

        val attrs0 = binary.getNodeAttributes(0)
        assertEquals(0, attrs0.getInt(1))
        assertEquals(0xFF, attrs0.getInt(2))
        assertEquals(24, attrs0.getInt(3))

        val attrs1 = binary.getNodeAttributes(1)
        assertEquals(200, attrs1.getInt(100))
        assertEquals(14, attrs1.getInt(101))
    }

    @Test
    fun `getNodeAttrDirect reads single attribute`() {
        val nodeKeys = listOf(intArrayOf(1, 5, 10))
        val nodeValues = listOf(intArrayOf(100, 200, 300))
        val buf = DirectMappedBinary.Builder.build(nodeKeys, nodeValues)
        val binary = DirectMappedBinary.mmapFromBytes(buf.array())!!

        assertEquals(100, binary.getNodeAttrDirect(0, 1))
        assertEquals(200, binary.getNodeAttrDirect(0, 5))
        assertEquals(300, binary.getNodeAttrDirect(0, 10))
        assertEquals(0, binary.getNodeAttrDirect(0, 999))
        assertEquals(42, binary.getNodeAttrDirect(0, 999, 42))
    }

    @Test
    fun `getKeys and getValues return correct arrays`() {
        val nodeKeys = listOf(intArrayOf(1, 2))
        val nodeValues = listOf(intArrayOf(10, 20))
        val buf = DirectMappedBinary.Builder.build(nodeKeys, nodeValues)
        val binary = DirectMappedBinary.mmapFromBytes(buf.array())!!

        assertArrayEquals(intArrayOf(1, 2), binary.getKeys(0))
        assertArrayEquals(intArrayOf(10, 20), binary.getValues(0))
    }

    @Test
    fun `invalid magic returns null`() {
        val data = ByteArray(32) { 0xFF.toByte() }
        val binary = DirectMappedBinary.mmapFromBytes(data)
        assertNull(binary)
    }

    @Test
    fun `multiple nodes have correct counts`() {
        val nodeKeys = listOf(
            intArrayOf(1),
            intArrayOf(2, 3),
            intArrayOf(4, 5, 6)
        )
        val nodeValues = listOf(
            intArrayOf(10),
            intArrayOf(20, 30),
            intArrayOf(40, 50, 60)
        )
        val buf = DirectMappedBinary.Builder.build(nodeKeys, nodeValues)
        val binary = DirectMappedBinary.mmapFromBytes(buf.array())!!

        assertEquals(1, binary.getNodeAttrCount(0))
        assertEquals(2, binary.getNodeAttrCount(1))
        assertEquals(3, binary.getNodeAttrCount(2))
    }
}
