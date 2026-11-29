package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Attr sweep 13: the four attributes added with ids 1978 to 1981 reach the real view. */
@RunWith(RobolectricTestRunner::class)
class AttrSweep13Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    private fun inflate(
        type: String,
        attrs: String,
    ): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun importantForContentCapture() {
        assertEquals(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO, inflate("View", "\"importantForContentCapture\":\"no\"").importantForContentCapture)
    }

    @Test fun autoHandwritingEnabled() {
        assertTrue(inflate("View", "\"autoHandwritingEnabled\":true").isAutoHandwritingEnabled)
    }

    @Test fun accessibilityPaneTitle() {
        assertEquals("Pane", inflate("View", "\"accessibilityPaneTitle\":\"Pane\"").accessibilityPaneTitle.toString())
    }

    @Test fun touchscreenBlocksFocus() {
        assertTrue((inflate("FrameLayout", "\"touchscreenBlocksFocus\":true") as ViewGroup).touchscreenBlocksFocus)
    }

    @Test fun sweep12HighlightColorStillWorks() {
        assertEquals(0xFF0000FF.toInt(), (inflate("TextView", "\"text\":\"x\",\"highlightColor\":\"#FF0000FF\"") as TextView).highlightColor)
    }
}
