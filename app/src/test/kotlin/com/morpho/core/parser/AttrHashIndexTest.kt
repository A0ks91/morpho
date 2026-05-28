package com.morpho.core.parser

import org.junit.Assert.*
import org.junit.Test

class AttrHashIndexTest {

    @Test
    fun `index returns consistent results for known attrs`() {
        val knownIds = intArrayOf(1, 2, 3, 10, 100, 101, 200, 300, 301, 400, 500, 600, 607)
        for (id in knownIds) {
            val idx = AttrHashIndex.index(id)
            val idx2 = AttrHashIndex.index(id)
            assertEquals("Attr $id should have consistent index", idx, idx2)
        }
    }

    @Test
    fun `index is consistent for same input`() {
        val r1 = AttrHashIndex.index(1)
        val r2 = AttrHashIndex.index(1)
        assertEquals(r1, r2)
    }

    @Test
    fun `isKnown returns true for known attr`() {
        assertTrue(AttrHashIndex.isKnown(1))
        assertTrue(AttrHashIndex.isKnown(100))
        assertTrue(AttrHashIndex.isKnown(607))
    }

    @Test
    fun `isKnown returns false for unknown attr`() {
        assertFalse(AttrHashIndex.isKnown(9999))
        assertFalse(AttrHashIndex.isKnown(-1))
    }

    @Test
    fun `registerCustomAttr adds to known set`() {
        assertFalse(AttrHashIndex.isKnown(1234))
        AttrHashIndex.registerCustomAttr(1234)
        assertTrue(AttrHashIndex.isKnown(1234))
    }

    @Test
    fun `index deterministic for different attrs`() {
        val ids = intArrayOf(1, 2, 3, 4, 5, 100, 101, 200, 300, 400, 500, 600)
        for (id in ids) {
            val r1 = AttrHashIndex.index(id)
            val r2 = AttrHashIndex.index(id)
            assertEquals(r1, r2)
        }
    }
}
