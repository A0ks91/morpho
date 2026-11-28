package com.morpho.core.interaction

import android.widget.Button
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.AccessibilityMetadata
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** nextFocus targets in the accessibility block reach the view (all five), and a pool reset clears them. */
@RunWith(RobolectricTestRunner::class)
class NextFocusTest {
    @Test fun allFiveTargetsAreApplied() {
        val acc = AccessibilityMetadata("d", "dn", "up", "lf", "rt", "fw")
        val bp = BlueprintCompiler().compile(LayoutNode(type = "Button", id = "b", accessibility = acc))
        val v = Button(RuntimeEnvironment.getApplication())
        AccessibilityInjector.inject(v, bp)
        assertEquals("d", v.contentDescription.toString())
        assertEquals(ViewInflator.stableViewId("dn"), v.nextFocusDownId)
        assertEquals(ViewInflator.stableViewId("up"), v.nextFocusUpId)
        assertEquals(ViewInflator.stableViewId("lf"), v.nextFocusLeftId)
        assertEquals(ViewInflator.stableViewId("rt"), v.nextFocusRightId)
        assertEquals(ViewInflator.stableViewId("fw"), v.nextFocusForwardId)
        ViewPool.reset(v)
        assertEquals(android.view.View.NO_ID, v.nextFocusLeftId)
        assertEquals(android.view.View.NO_ID, v.nextFocusDownId)
    }
}
