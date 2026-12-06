package com.morpho.core.parser

import android.util.SparseArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PackedAttributeArrayTest {

    @Test
    fun `empty array returns defaults`() {
        val arr = PackedAttributeArray.from(intArrayOf(), intArrayOf())
        assertEquals(0, arr.getInt(1))
        assertEquals(0f, arr.getFloat(2), 0f)
        assertFalse(arr.getBoolean(3))
        assertFalse(arr.hasKey(1))
    }

    @Test
    fun `getInt returns stored value`() {
        val arr = PackedAttributeArray.from(intArrayOf(1, 2, 3), intArrayOf(100, 200, 300))
        assertEquals(100, arr.getInt(1))
        assertEquals(200, arr.getInt(2))
        assertEquals(300, arr.getInt(3))
    }

    @Test
    fun `getInt returns default for missing key`() {
        val arr = PackedAttributeArray.from(intArrayOf(1, 3), intArrayOf(100, 300))
        assertEquals(42, arr.getInt(2, 42))
        assertEquals(0, arr.getInt(2))
    }

    @Test
    fun `getFloat returns stored float bits`() {
        // from() tags values as ints; float bits come through fromSparseArray.
        val sparse = SparseArray<Any?>(1)
        sparse.put(1, 1.5f)
        val arr = PackedAttributeArray.fromSparseArray(sparse)!!
        assertEquals(1.5f, arr.getFloat(1), 0f)
        // from() int values widen to float on getFloat (typed tags, review #3)
        val ints = PackedAttributeArray.from(intArrayOf(1), intArrayOf(7))
        assertEquals(7f, ints.getFloat(1), 0f)
        assertEquals(7, ints.getInt(1))
    }

    @Test
    fun `getBoolean returns correct values`() {
        val arr = PackedAttributeArray.from(intArrayOf(1, 2, 3), intArrayOf(0, 1, -1))
        assertFalse(arr.getBoolean(1))
        assertTrue(arr.getBoolean(2))
        assertTrue(arr.getBoolean(3))
    }

    @Test
    fun `fromSparseArray converts correctly`() {
        val sparse = SparseArray<Any?>(3)
        sparse.put(1, 42)
        sparse.put(2, 3.14f)
        sparse.put(3, true)

        val arr = PackedAttributeArray.fromSparseArray(sparse)!!
        assertEquals(42, arr.getInt(1))
        assertEquals(3.14f, arr.getFloat(2), 0.001f)
        assertTrue(arr.getBoolean(3))
    }

    @Test
    fun `fromSparseArray handles boxed doubles`() {
        val sparse = SparseArray<Any?>(1)
        sparse.put(5, 2.71)

        val arr = PackedAttributeArray.fromSparseArray(sparse)!!
        assertEquals(2.71f, arr.getFloat(5), 0.001f)
    }

    @Test
    fun `hasKey returns correct results`() {
        val arr = PackedAttributeArray.from(intArrayOf(10, 20, 30), intArrayOf(1, 2, 3))
        assertTrue(arr.hasKey(10))
        assertTrue(arr.hasKey(20))
        assertTrue(arr.hasKey(30))
        assertFalse(arr.hasKey(0))
        assertFalse(arr.hasKey(15))
        assertFalse(arr.hasKey(40))
    }

    @Test
    fun `builtin direct index returns correct values`() {
        val arr = PackedAttributeArray.from(intArrayOf(1, 101, 301), intArrayOf(0, 24, 8388608))
        assertEquals(0, arr.getInt(1))
        assertEquals(24, arr.getInt(101))
        assertEquals(8388608, arr.getInt(301))
    }

    @Test
    fun `toSparseArray round-trips correctly`() {
        val arr = PackedAttributeArray.from(intArrayOf(1, 2, 3), intArrayOf(10, 20, 30))
        val sparse = arr.toSparseArray()
        assertEquals(3, sparse.size())
        assertEquals(10, sparse.get(1))
        assertEquals(20, sparse.get(2))
        assertEquals(30, sparse.get(3))
    }

    @Test
    fun `keys are sorted after fromSparseArray`() {
        val sparse = SparseArray<Any?>(4)
        sparse.put(100, 1)
        sparse.put(50, 2)
        sparse.put(200, 3)
        sparse.put(1, 4)

        val arr = PackedAttributeArray.fromSparseArray(sparse)!!
        for (i in 1 until arr.size) {
            assertTrue(arr.keys[i - 1] < arr.keys[i])
        }
    }

    @Test
    fun `large custom attr IDs fall back to binary search`() {
        val arr = PackedAttributeArray.from(intArrayOf(1000, 2000, 3000), intArrayOf(111, 222, 333))
        assertEquals(111, arr.getInt(1000))
        assertEquals(222, arr.getInt(2000))
        assertEquals(333, arr.getInt(3000))
        assertEquals(0, arr.getInt(4000))
    }

    @Test
    fun `a pair decodes to the same float and int as the index-based accessors`() {
        // The row table is moving from (packed array, index) to (key, pair); these decoders have to agree with the
        // accessors the rows use today, or the move changes what every float row applies.
        val attrs = android.util.SparseArray<Any?>().apply {
            put(10, 7)
            put(11, 0.25f)
            put(12, true)
            put(13, 3.5f)
        }
        val arr = PackedAttributeArray.fromSparseArray(attrs)!!
        var seen = 0
        for (i in 0 until arr.size) {
            val raw = arr.pairs[i]
            val key = arr.keyAt(i)
            assertEquals("float at $key", arr.floatValueAt(i), PackedAttributeArray.floatOf(raw), 0f)
            assertEquals("int at $key", arr.intValueAt(i), PackedAttributeArray.intOf(raw))
            seen++
        }
        assertEquals("every stored pair was checked", 4, seen)
    }

    @Test
    fun `a store value packs into the pair the rows read`() {
        // The store path of the applier hands rows the same pair a packed node would, so a value written as Int,
        // Float or Boolean must pack to something these decoders read back unchanged.
                assertEquals(5, PackedAttributeArray.intOf(PackedAttributeArray.packNumber(20, 5)!!))
        assertEquals(2.5f, PackedAttributeArray.floatOf(PackedAttributeArray.packNumber(21, 2.5f)!!), 0f)
        assertEquals(1, PackedAttributeArray.intOf(PackedAttributeArray.packNumber(22, true)!!))
        assertEquals(0, PackedAttributeArray.intOf(PackedAttributeArray.packNumber(23, false)!!))
    }
}
