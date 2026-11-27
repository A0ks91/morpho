package com.morpho.compose.nativeui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StableItemKeysTest {
    @Test fun usesIdWhenAllDistinct() {
        val keys = stableItemKeys(listOf(mapOf("id" to "a"), mapOf("id" to 2), mapOf("id" to "c")))
        assertNotNull(keys); assertEquals("a", keys!!(0)); assertEquals("2", keys(1)); assertEquals("c", keys(2))
    }

    @Test fun fallsBackToIndexOnDuplicateMissingOrBlankIds() {
        assertNull(stableItemKeys(listOf(mapOf("id" to "a"), mapOf("id" to "a"))))
        assertNull(stableItemKeys(listOf(mapOf("id" to "a"), mapOf("name" to "x"))))
        assertNull(stableItemKeys(listOf(mapOf("id" to " "))))
        assertNull(stableItemKeys(emptyList()))
    }
}
