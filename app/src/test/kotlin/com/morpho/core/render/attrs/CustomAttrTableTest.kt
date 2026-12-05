package com.morpho.core.render.attrs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The table holds the ids the build assigned and nothing else: no name is ever given one at runtime. */
class CustomAttrTableTest {
    @Test
    fun aSeededNameResolvesBothWaysAndAnUndeclaredOneDoesNot() {
        val t = CustomAttrTable()
        t.seed("a", 2048)
        t.seed("b", 2050)
        assertEquals(2048, t.idOf("a"))
        assertEquals("b", t.nameOf(2050))
        assertEquals(2, t.size)
        assertNull("nothing is allocated at runtime", t.idOf("c"))
    }

    @Test
    fun aSecondSeedForTheSameNameIsIgnored() {
        val t = CustomAttrTable()
        t.seed("a", 2048)
        t.seed("a", 2049)
        assertEquals(2048, t.idOf("a"))
        assertNull(t.nameOf(2049))
    }

    @Test
    fun clearStartsOver() {
        val t = CustomAttrTable()
        t.seed("x", 2048)
        t.clear()
        assertEquals(0, t.size)
        assertNull(t.idOf("x"))
    }
}
