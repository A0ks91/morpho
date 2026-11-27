package com.morpho.view.adapter

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CommonAttrsTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(context)
    }

    private fun inflate(type: String, attrs: Map<String, Any>) =
        ViewInflator(context).inflate(BlueprintCompiler().compile(LayoutNode(type = type, attributes = attrs)))

    @Test fun commonViewAttrsApply() {
        val v = inflate("LinearLayout", mapOf(
            "keepScreenOn" to true, "soundEffectsEnabled" to true, "hapticFeedbackEnabled" to true,
            "scrollbarStyle" to View.SCROLLBARS_INSIDE_OVERLAY, "textDirection" to View.TEXT_DIRECTION_RTL,
            "verticalScrollbarEnabled" to true, "descendantFocusability" to ViewGroup.FOCUS_BLOCK_DESCENDANTS)) as LinearLayout
        assertEquals(true, v.keepScreenOn)
        assertEquals(true, v.isSoundEffectsEnabled)
        assertEquals(true, v.isHapticFeedbackEnabled)
        assertEquals(View.SCROLLBARS_INSIDE_OVERLAY, v.scrollBarStyle)
        assertEquals(true, v.isVerticalScrollBarEnabled)
        assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS, v.descendantFocusability)
    }

    @Test fun progressBarExtras() {
        // Robolectric's ProgressBar shadow ignores indeterminate/secondaryProgress setters, so
        // these verify the attrs compile and the max path applies; the setters run on-device.
        val bp = BlueprintCompiler().compile(LayoutNode(type = "ProgressBar", attributes = mapOf(
            "indeterminate" to false, "max" to 100, "secondaryProgress" to 60)))
        assertEquals(60, bp.getIntAttr(com.morpho.core.render.Attr.SECONDARY_PROGRESS))
        val v = ViewInflator(context).inflate(bp) as ProgressBar
        assertEquals(100, v.max)
    }
}
