package com.morpho.view

import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewTextAttrsTest {
    private fun text(attrs: Map<String, Any>): TextView {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "TextView", attributes = attrs))) as TextView
    }

    @Test fun plainViewAttrsApply() {
        val v = text(
            mapOf(
                "tooltipText" to "Help", "clipToOutline" to true, "pivotX" to 5f, "pivotY" to 7f,
                "screenReaderFocusable" to true, "accessibilityHeading" to true,
                "keyboardNavigationCluster" to true, "focusedByDefault" to true,
            ),
        )
        assertEquals("Help", v.tooltipText.toString())
        assertTrue(v.clipToOutline)
        assertEquals(5f, v.pivotX, 0f)
        assertEquals(7f, v.pivotY, 0f)
        assertTrue(v.isScreenReaderFocusable)
        assertTrue(v.isAccessibilityHeading)
        assertTrue(v.isKeyboardNavigationCluster)
        assertTrue(v.isFocusedByDefault)
    }

    @Test fun textLayoutAttrsApply() {
        val v = text(mapOf("breakStrategy" to "balanced", "hyphenationFrequency" to "full", "fontFeatureSettings" to "smcp", "fallbackLineSpacing" to false))
        assertEquals(2, v.breakStrategy)
        assertEquals(2, v.hyphenationFrequency)
        assertEquals("smcp", v.fontFeatureSettings)
        assertFalse(v.isFallbackLineSpacing)
    }

    @Test fun absentAttrsLeaveDefaults() {
        val v = text(emptyMap())
        assertNull(v.tooltipText)
        assertFalse(v.isScreenReaderFocusable)
        assertNull(v.fontFeatureSettings)
    }

    @Test fun foregroundAutofillAndScrollbarAttrsApply() {
        val v = text(
            mapOf(
                "foregroundGravity" to "center|fill", "foregroundTint" to "#FF0000",
                "autofillHints" to "username, password", "importantForAutofill" to "no", "scrollbars" to "vertical",
            ),
        )
        assertEquals(119, v.foregroundGravity)
        assertEquals(android.graphics.Color.RED, v.foregroundTintList!!.defaultColor)
        assertEquals(listOf("username", "password"), v.autofillHints!!.toList())
        assertEquals(2, v.importantForAutofill)
        assertTrue(v.isVerticalScrollBarEnabled)
        assertFalse(v.isHorizontalScrollBarEnabled)
    }

    @Test fun scrollbarsNoneTurnsBothOff() {
        val v = text(mapOf("scrollbars" to "none"))
        assertFalse(v.isVerticalScrollBarEnabled)
        assertFalse(v.isHorizontalScrollBarEnabled)
    }

    @Test fun scrollbarAndAccessibilitySweep() {
        val v = text(mapOf(
            "fadeScrollbars" to false, "scrollbarSize" to 9, "scrollbarDefaultDelayBeforeFade" to 700,
            "verticalScrollbarPosition" to "left", "accessibilityLiveRegion" to "polite", "isScrollContainer" to true,
            "forceDarkAllowed" to false, "defaultFocusHighlightEnabled" to false,
        ))
        assertEquals(false, v.isScrollbarFadingEnabled)
        assertEquals(9, v.scrollBarSize)
        assertEquals(700, v.scrollBarDefaultDelayBeforeFade)
        assertEquals(1, v.verticalScrollbarPosition)
        assertEquals(1, v.accessibilityLiveRegion)
        // isScrollContainer only reads true once the view is attached to a window, so it is not asserted here.
        assertEquals(false, v.isForceDarkAllowed)
        assertEquals(false, v.defaultFocusHighlightEnabled)
    }
}
