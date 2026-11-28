package com.morpho.view.adapter

import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MarginWithSidesTest {
    private fun child(attrs: Map<String, Any>): ViewGroup.MarginLayoutParams {
        val ctx = RuntimeEnvironment.getApplication()
        val v = android.widget.TextView(ctx)
        v.layoutParams = android.widget.LinearLayout.LayoutParams(-2, -2)
        ViewPropertyApplier.applyCommonAttributes(v, BlueprintCompiler().compile(LayoutNode(type = "TextView", attributes = attrs)))
        return v.layoutParams as ViewGroup.MarginLayoutParams
    }

    @Test fun layoutMarginAlonePutsItOnAllSides() {
        val lp = child(mapOf("layoutMargin" to 16))
        assertEquals(listOf(16, 16, 16, 16), listOf(lp.leftMargin, lp.topMargin, lp.rightMargin, lp.bottomMargin))
    }

    @Test fun namedSideOverridesOnlyThatSide() {
        val lp = child(mapOf("layoutMargin" to 16, "layoutMarginTop" to 4))
        assertEquals(listOf(16, 4, 16, 16), listOf(lp.leftMargin, lp.topMargin, lp.rightMargin, lp.bottomMargin))
    }

    @Test fun sidesWithoutLayoutMarginStayZero() {
        val lp = child(mapOf("layoutMarginLeft" to 8))
        assertEquals(listOf(8, 0, 0, 0), listOf(lp.leftMargin, lp.topMargin, lp.rightMargin, lp.bottomMargin))
    }
}
