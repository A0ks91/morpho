package com.morpho.core.bind

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ObservablePropertyTest {

    private class Counter : PropertyObserver {
        var calls = 0
        override fun onChanged(sender: Int, propertyId: Int) { calls++ }
    }

    private fun observerSlot(prop: ObservableValue, index: Int): Any? {
        val f = prop.javaClass.getDeclaredField("observers")
        f.isAccessible = true
        val arr = f.get(prop) as? Array<*> ?: return null
        return arr[index]
    }

    @Test fun removedObserverIsNotNotified() {
        val p = IntProperty(1, 0)
        val o = Counter()
        p.addObserver(o)
        p.set(2)
        p.removeObserver(o)
        p.set(3)
        assertEquals(1, o.calls)
    }

    @Test fun removingTheOnlyObserverScrubsItsSlot() {
        val p = IntProperty(1, 0)
        val o = Counter()
        p.addObserver(o)
        p.removeObserver(o)
        assertNull(observerSlot(p, 0))
    }

    @Test fun removingTheOnlyFloatObserverScrubsItsSlot() {
        val p = FloatProperty(2, 0f)
        val o = Counter()
        p.addObserver(o)
        p.removeObserver(o)
        assertNull(observerSlot(p, 0))
    }

    @Test fun removingMiddleObserverKeepsOrderAndScrubsTail() {
        val p = IntProperty(1, 0)
        val a = Counter(); val b = Counter(); val c = Counter()
        p.addObserver(a); p.addObserver(b); p.addObserver(c)
        p.removeObserver(b)
        p.set(5)
        assertEquals(1, a.calls)
        assertEquals(0, b.calls)
        assertEquals(1, c.calls)
        assertNull(observerSlot(p, 2))
    }

    @Test fun floatPropertyGetIntIsTheWholeNumberNotTheRawBits() {
        assertEquals(2, FloatProperty(3, 2.75f).getInt())
        assertEquals(-3, FloatProperty(4, -3.5f).getInt())
    }
}
