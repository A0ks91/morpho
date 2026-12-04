package com.morpho.api

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MorphoBindingValuesTest {
    @After
    fun tearDown() {
        MorphoBindingValues.clear()
    }

    @Test
    fun `records the last value for an attribute`() {
        MorphoBindingValues.record("screen", 7, "first")
        MorphoBindingValues.record("screen", 7, "second")
        assertEquals("second", MorphoBindingValues.snapshot("screen")[7])
    }

    @Test
    fun `screens do not see each other's values`() {
        MorphoBindingValues.record("a", 1, "x")
        MorphoBindingValues.record("b", 2, "y")
        assertEquals(mapOf(1 to "x"), MorphoBindingValues.snapshot("a"))
        assertEquals(mapOf(2 to "y"), MorphoBindingValues.snapshot("b"))
    }

    @Test
    fun `a bundle round trip keeps typed values`() {
        MorphoBindingValues.record("screen", 3, "text")
        MorphoBindingValues.record("screen", 4, 12)
        MorphoBindingValues.record("screen", 5, true)
        val saved = MorphoBindingValues.save("screen")

        MorphoBindingValues.clear("screen")
        assertTrue(MorphoBindingValues.snapshot("screen").isEmpty())

        MorphoBindingValues.restore("screen", saved)
        val back = MorphoBindingValues.snapshot("screen")
        assertEquals("text", back[3])
        assertEquals(12, back[4])
        assertEquals(true, back[5])
    }

    @Test
    fun `a null value is not recorded and a null bundle restores nothing`() {
        MorphoBindingValues.record("screen", 1, null)
        assertTrue(MorphoBindingValues.snapshot("screen").isEmpty())
        MorphoBindingValues.restore("screen", null)
        assertTrue(MorphoBindingValues.snapshot("screen").isEmpty())
    }

    @Test
    fun `clear drops one screen or all of them`() {
        MorphoBindingValues.record("a", 1, "x")
        MorphoBindingValues.record("b", 1, "y")
        MorphoBindingValues.clear("a")
        assertTrue(MorphoBindingValues.snapshot("a").isEmpty())
        assertEquals(mapOf(1 to "y"), MorphoBindingValues.snapshot("b"))
        MorphoBindingValues.clear()
        assertTrue(MorphoBindingValues.snapshot("b").isEmpty())
    }
}
