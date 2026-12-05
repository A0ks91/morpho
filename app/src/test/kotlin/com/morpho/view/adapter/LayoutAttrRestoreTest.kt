package com.morpho.view.adapter

import android.view.ContextThemeWrapper
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.RelativeLayout
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * `orientation` and `gravity` read the same way on every layout, and a pooled view goes back to the values
 * it was created with when the next layout does not name the attribute.
 */
@RunWith(RobolectricTestRunner::class)
class LayoutAttrRestoreTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private val themed: android.content.Context =
        ContextThemeWrapper(ctx, androidx.appcompat.R.style.Theme_AppCompat)

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    private fun blueprint(
        type: String,
        vararg attrs: Pair<String, Any>,
    ): ViewBlueprint = BlueprintCompiler().compile(LayoutNode(type = type, id = "v", attributes = attrs.toMap()))

    @Test fun `a radio group written vertical stays vertical`() {
        val view = RadioGroup(ctx)
        RadioGroupAdapter().applyAttributes(view, blueprint("RadioGroup", "orientation" to "vertical"))
        assertEquals(LinearLayout.VERTICAL, view.orientation)
    }

    @Test fun `a radio group written horizontal turns horizontal`() {
        val view = RadioGroup(ctx)
        RadioGroupAdapter().applyAttributes(view, blueprint("RadioGroup", "orientation" to "horizontal"))
        assertEquals(LinearLayout.HORIZONTAL, view.orientation)
    }

    @Test fun `an int gravity reaches a relative layout`() {
        val view = RelativeLayout(ctx)
        RelativeLayoutAdapter().applyAttributes(view, blueprint("RelativeLayout", "gravity" to Gravity.CENTER))
        assertEquals(Gravity.CENTER, view.gravity)
    }

    @Test fun `an int orientation reaches a compat linear layout`() {
        val view = LinearLayoutCompat(ctx)
        LinearLayoutCompatAdapter().applyAttributes(view, blueprint("LinearLayoutCompat", "orientation" to LinearLayout.VERTICAL))
        assertEquals(LinearLayout.VERTICAL, view.orientation)
    }

    @Test fun `a recycled linear layout goes back to its own orientation and gravity`() {
        val created = LinearLayout(ctx)
        val view = ViewPool.acquire(ctx, "LinearLayout") as LinearLayout
        view.orientation = LinearLayout.VERTICAL
        view.gravity = Gravity.CENTER
        ViewPool.release("LinearLayout", view)

        val again = ViewPool.acquire(ctx, "LinearLayout") as LinearLayout
        assertSame(view, again)
        assertEquals(created.orientation, again.orientation)
        assertEquals(created.gravity, again.gravity)
    }

    @Test fun `a recycled switch goes back to its own on and off text and track flags`() {
        val adapter = SwitchCompatAdapter()
        val view = adapter.createView(themed) as SwitchCompat
        adapter.captureDefaults(view)
        val createdOn = view.textOn
        val createdSplit = view.splitTrack

        view.textOn = "yes"
        view.textOff = "no"
        view.splitTrack = !createdSplit
        adapter.resetForPool(view)

        assertEquals(createdOn, view.textOn)
        assertEquals(createdSplit, view.splitTrack)
    }

    @Test fun `a toolbar that took a title color is not pooled`() {
        val view = ToolbarAdapter().createView(themed) as Toolbar
        ToolbarAdapter().applyAttributes(view, blueprint("Toolbar", "titleTextColor" to 0xFFFF0000.toInt()))
        assertTrue(PostChildrenAttrs.isUnpoolable(view))
    }

    @Test fun `a toolbar without a color stays poolable`() {
        val view = ToolbarAdapter().createView(themed) as Toolbar
        ToolbarAdapter().applyAttributes(view, blueprint("Toolbar", "title" to "Inbox"))
        assertFalse(PostChildrenAttrs.isUnpoolable(view))
    }
}
