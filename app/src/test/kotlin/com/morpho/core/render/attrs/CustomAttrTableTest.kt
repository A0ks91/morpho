package com.morpho.core.render.attrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomAttrTableTest {
    @Test fun sameNameKeepsItsIdAndNewNamesGetNextIds() {
        val t = CustomAttrTable(100, 10)
        assertEquals(100, t.register("a")); assertEquals(101, t.register("b")); assertEquals(100, t.register("a"))
        assertEquals("b", t.nameOf(101)); assertEquals(101, t.idOf("b")); assertEquals(2, t.size)
    }

    @Test fun newNameBeyondTheCapFailsButKnownNamesStillResolve() {
        val t = CustomAttrTable(0, 3)
        repeat(3) { t.register("n$it") }
        val failed = runCatching { t.register("overflow") }
        assertTrue(failed.exceptionOrNull() is com.morpho.core.error.MorphoException)
        assertNull(t.idOf("overflow")); assertEquals(1, t.register("n1")); assertEquals(3, t.size)
    }

    @Test fun clearStartsOver() {
        val t = CustomAttrTable(50, 3)
        t.register("x"); t.clear()
        assertEquals(0, t.size); assertEquals(50, t.register("y"))
    }
}
