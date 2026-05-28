package com.morpho.core.pool

import org.junit.Assert.*
import org.junit.Test

class MorphoArenaTest {

    @Test
    fun `basic alloc and reset`() {
        val arena = MorphoArena(1024)
        val block = arena.alloc(32)
        assertEquals(32, block.size)
        assertEquals(1024 - 32, arena.remaining())
        arena.reset()
        assertEquals(1024, arena.remaining())
    }

    @Test
    fun `arena overflow throws`() {
        val arena = MorphoArena(16)
        arena.alloc(16)
        assertThrows(ArenaOverflowException::class.java) { arena.alloc(1) }
    }

    @Test
    fun `int array view set and get`() {
        val arena = MorphoArena(256)
        val arr = arena.allocIntArray(5)
        assertEquals(5, arr.size)
        arr.set(0, 42)
        arr.set(4, -1)
        assertEquals(42, arr.get(0))
        assertEquals(-1, arr.get(4))
        assertEquals(0, arr.get(1))
    }

    @Test
    fun `float array view set and get`() {
        val arena = MorphoArena(256)
        val arr = arena.allocFloatArray(3)
        arr.set(0, 1.5f)
        arr.set(2, -3.14f)
        assertEquals(1.5f, arr.get(0), 0f)
        assertEquals(-3.14f, arr.get(2), 0f)
        assertEquals(0f, arr.get(1), 0f)
    }

    @Test
    fun `int array fill`() {
        val arena = MorphoArena(256)
        val arr = arena.allocIntArray(10)
        arr.fill(0xFF)
        for (i in 0 until 10) assertEquals(0xFF, arr.get(i))
    }

    @Test
    fun `reset reuses same buffer`() {
        val arena = MorphoArena(256)
        val block1 = arena.alloc(100)
        block1.setInt(0, 12345)
        arena.reset()
        val block2 = arena.alloc(100)
        block2.setInt(0, 67890)
        assertEquals(67890, block2.getInt(0))
    }

    @Test
    fun `allocIntArray at max capacity`() {
        val arena = MorphoArena(64)
        val arr = arena.allocIntArray(16)
        assertEquals(16, arr.size)
        arr.set(15, 999)
        assertEquals(999, arr.get(15))
    }

    @Test
    fun `remaining decreases correctly`() {
        val arena = MorphoArena(100)
        assertEquals(100, arena.remaining())
        arena.alloc(30)
        assertEquals(70, arena.remaining())
        arena.alloc(20)
        assertEquals(50, arena.remaining())
        arena.reset()
        assertEquals(100, arena.remaining())
    }
}
