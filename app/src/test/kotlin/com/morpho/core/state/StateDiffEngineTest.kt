package com.morpho.core.state

import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class StateDiffEngineTest {

    private fun createView(hash: Int): View {
        return object : View(RuntimeEnvironment.getApplication()) {
            override fun hashCode(): Int = hash
        }
    }

    @Test
    fun `DirtySet add and contains`() {
        val set = StateDiffEngine.DirtySet()
        set.markDirty(createView(42))
        assertTrue(set.isDirty(createView(42)))
    }

    @Test
    fun `DirtySet remove clears entry`() {
        val set = StateDiffEngine.DirtySet()
        val view = createView(42)
        set.markDirty(view)
        assertTrue(set.isDirty(view))
        set.unmarkDirty(view)
        assertFalse(set.isDirty(view))
    }

    @Test
    fun `DirtySet handles hash collisions`() {
        val set = StateDiffEngine.DirtySet()
        set.markDirty(createView(1))
        set.markDirty(createView(33))
        set.markDirty(createView(65))
        assertTrue(set.isDirty(createView(1)))
        assertTrue(set.isDirty(createView(33)))
        assertTrue(set.isDirty(createView(65)))
    }

    @Test
    fun `DirtySet remove with rehash maintains lookup`() {
        val set = StateDiffEngine.DirtySet()
        val v1 = createView(1)
        val v2 = createView(33)
        val v3 = createView(65)
        set.markDirty(v1)
        set.markDirty(v2)
        set.markDirty(v3)
        set.unmarkDirty(v1)
        assertTrue(set.isDirty(v2))
        assertTrue(set.isDirty(v3))
        assertFalse(set.isDirty(v1))
    }

    @Test
    fun `DirtySet clear removes all`() {
        val set = StateDiffEngine.DirtySet()
        set.markDirty(createView(1))
        set.markDirty(createView(2))
        set.markDirty(createView(3))
        assertEquals(3, set.size())
        set.clear()
        assertEquals(0, set.size())
    }

    @Test
    fun `DirtySet auto-grows at 70 percent load`() {
        val set = StateDiffEngine.DirtySet()
        for (i in 0 until 23) {
            set.markDirty(createView(i))
        }
        for (i in 0 until 23) {
            assertTrue("Entry $i should still be findable", set.isDirty(createView(i)))
        }
    }
}
