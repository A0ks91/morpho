package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One store holds every attribute, sorted by key, with the value's type kept, so no reader has to guess. */
class AttributeStoreTest {
    private val store =
        AttributeStore.of(
            30 to "text",
            10 to 42,
            20 to 1.5f,
            40 to true,
        )

    @Test
    fun keysComeBackSorted() {
        assertEquals(listOf(10, 20, 30, 40), (0 until store.size).map { store.keyAt(it) })
        assertEquals(4, store.size)
    }

    @Test
    fun eachValueKeepsItsType() {
        assertEquals(42, store.getInt(10))
        assertEquals(1.5f, store.getFloat(20), 0f)
        assertEquals("text", store.getString(30))
        assertTrue(store.getBoolean(40))
        assertEquals(AttributeType.INT, store.tagOf(10))
        assertEquals(AttributeType.FLOAT, store.tagOf(20))
        assertEquals(AttributeType.STRING, store.tagOf(30))
        assertEquals(AttributeType.BOOLEAN, store.tagOf(40))
    }

    @Test
    fun aMissingKeyIsAbsentNotDefaulted() {
        assertFalse(store.hasKey(99))
        assertNull(store.get(99))
        assertEquals(-1, store.indexOfKey(99))
        assertEquals(-1, store.tagOf(99).toInt())
    }

    @Test
    fun typedGettersFallBackToTheCallersDefault() {
        assertEquals(7, store.getInt(99, 7))
        assertEquals(0.5f, store.getFloat(99, 0.5f), 0f)
        assertTrue(store.getBoolean(99, true))
        assertNull(store.getString(99))
    }

    @Test
    fun aGetterDoesNotCoerceAnotherType() {
        // A string attribute read as an int is the caller's bug, not a silent 0 from a cast: it returns the default.
        assertEquals(-1, store.getInt(30, -1))
        assertNull(store.getString(10))
    }

    @Test
    fun aRepeatedKeyKeepsTheValueWrittenLast() {
        val b = AttributeStore.builder()
        b.put(5, 1).put(5, 2)
        val s = b.build()
        assertEquals(1, s.size)
        assertEquals(2, s.getInt(5))
    }

    @Test
    fun aCopyIsIndependent() {
        val copy = store.copy()
        assertEquals(store.size, copy.size)
        for (i in 0 until store.size) assertEquals(store.valueAt(i), copy.valueAt(i))
        assertTrue(copy !== store)
    }

    @Test
    fun collectKeysFillsTheArrayFromTheOffset() {
        val out = IntArray(6) { -1 }
        assertEquals(4, store.collectKeys(out, 2))
        assertEquals(listOf(-1, -1, 10, 20, 30, 40), out.toList())
    }

    @Test
    fun theEmptyStoreHoldsNothing() {
        assertEquals(0, AttributeStore.EMPTY.size)
        assertFalse(AttributeStore.EMPTY.hasKey(1))
        assertNull(AttributeStore.EMPTY.get(1))
    }
}
