package com.morpho.view

import android.widget.TextView
import com.morpho.core.render.Attr
import com.morpho.view.adapter.PaddingResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PaddingResolverTest {
    @Test fun sidesBeatAxisBeatAll() {
        val r = PaddingResolver()
        r.accept(Attr.PADDING, 4); r.accept(Attr.PADDING_HORIZONTAL, 8); r.accept(Attr.PADDING_TOP, 20)
        assertEquals(8, r.resolvedLeft); assertEquals(8, r.resolvedRight)
        assertEquals(20, r.resolvedTop); assertEquals(4, r.resolvedBottom)
    }

    @Test fun startAndEndMapToLeftAndRight() {
        val r = PaddingResolver()
        r.accept(Attr.PADDING_START, 3); r.accept(Attr.PADDING_END, 5)
        assertEquals(3, r.resolvedLeft); assertEquals(5, r.resolvedRight); assertEquals(0, r.resolvedTop)
    }

    @Test fun unsetSidesFallBackToPaddingWhenOneSideIsSet() {
        val r = PaddingResolver()
        r.accept(Attr.PADDING, 6); r.accept(Attr.PADDING_LEFT, 1)
        assertEquals(1, r.resolvedLeft); assertEquals(6, r.resolvedTop)
    }

    @Test fun applyToReportsChangeOnlyOnce() {
        val v = TextView(RuntimeEnvironment.getApplication())
        val r = PaddingResolver()
        assertFalse(r.accept(Attr.VISIBILITY, 1))
        assertFalse(r.applyTo(v))
        r.accept(Attr.PADDING_VERTICAL, 7)
        assertTrue(r.applyTo(v)); assertEquals(7, v.paddingTop); assertEquals(7, v.paddingBottom)
        assertFalse(r.applyTo(v))
    }

    @Test fun startAndEndFollowTheLayoutDirection() {
        val v = TextView(RuntimeEnvironment.getApplication())
        v.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        val r = PaddingResolver()
        r.accept(Attr.PADDING_START, 3); r.accept(Attr.PADDING_END, 5)
        assertTrue(r.applyTo(v))
        assertEquals(3, v.paddingStart); assertEquals(5, v.paddingEnd)
        // Robolectric does not resolve RTL without supportsRtl, so assert the relative setter ran.
        assertTrue("start/end must use the relative setter", v.isPaddingRelative)
        assertFalse(r.applyTo(v))
    }

    @Test fun explicitLeftStillWinsWhenOnlyStartIsMixedIn() {
        val r = PaddingResolver()
        r.accept(Attr.PADDING_LEFT, 2); r.accept(Attr.PADDING_START, 9)
        assertEquals(2, r.resolvedLeft)
    }
}
