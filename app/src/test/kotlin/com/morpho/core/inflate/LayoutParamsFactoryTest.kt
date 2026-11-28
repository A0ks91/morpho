package com.morpho.core.inflate

import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.constraintlayout.widget.ConstraintLayout
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.LayoutParamsBlueprint
import com.morpho.core.render.GravityParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.RuntimeEnvironment

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class LayoutParamsFactoryTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    // The constraint hook comes from the widget sets; without this the test only passed when an earlier test in the same JVM had registered them.
    @Before fun registerWidgets() = com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
    private val id = { name: String -> ViewInflatorIds.of(name) }

    private fun compile(vararg p: Pair<String, Any>): LayoutParamsBlueprint =
        BlueprintCompiler().compile(LayoutNode(type = "View", layoutParams = mapOf(*p))).layoutParams

    @Test fun gravityNamesCombineWithPipe() {
        assertEquals(Gravity.START or Gravity.CENTER_VERTICAL, GravityParser.parse("start|center_vertical"))
        assertEquals(17, GravityParser.parse(17))
    }

    @Test fun layoutGravityAndWeightReachLinearLayoutParams() {
        val lp = LayoutParamsFactory.create(LinearLayout(ctx), compile("width" to "match_parent", "weight" to 2, "layoutGravity" to "center_horizontal"), id) as LinearLayout.LayoutParams
        assertEquals(2f, lp.weight, 0f)
        assertEquals(Gravity.CENTER_HORIZONTAL, lp.gravity)
        val fl = LayoutParamsFactory.create(FrameLayout(ctx), compile("layoutGravity" to "bottom|end"), id) as FrameLayout.LayoutParams
        assertEquals(Gravity.BOTTOM or Gravity.END, fl.gravity)
    }

    @Test fun marginVariants() {
        val lp = LayoutParamsFactory.create(LinearLayout(ctx), compile("marginHorizontal" to 8, "marginVertical" to 4, "marginStart" to 20), id) as ViewGroup.MarginLayoutParams
        assertEquals(8, lp.rightMargin); assertEquals(4, lp.topMargin); assertEquals(20, lp.marginStart)
    }

    @Test fun constraintLayoutParams() {
        val lp = LayoutParamsFactory.create(ConstraintLayout(ctx), compile(
            "width" to 0, "constraintTop_toTopOf" to "parent", "constraintStart_toEndOf" to "@id/title",
            "constraintHorizontal_bias" to 0.25f, "constraintDimensionRatio" to "16:9"), id) as ConstraintLayout.LayoutParams
        assertEquals(ConstraintLayout.LayoutParams.PARENT_ID, lp.topToTop)
        assertEquals(ViewInflatorIds.of("title"), lp.startToEnd)
        assertEquals(0.25f, lp.horizontalBias, 0f)
        assertEquals("16:9", lp.dimensionRatio)
    }

    @Test fun relativeLayoutRules() {
        val lp = LayoutParamsFactory.create(RelativeLayout(ctx), compile("alignParentTop" to true, "below" to "header"), id) as RelativeLayout.LayoutParams
        assertEquals(RelativeLayout.TRUE, lp.rules[RelativeLayout.ALIGN_PARENT_TOP])
        assertEquals(ViewInflatorIds.of("header"), lp.rules[RelativeLayout.BELOW])
    }

    @Test fun gridCells() {
        val lp = LayoutParamsFactory.create(GridLayout(ctx), compile("row" to 1, "column" to 2, "columnSpan" to 2), id) as GridLayout.LayoutParams
        assertTrue(lp.rowSpec != null && lp.columnSpec != null)
    }
}

private object ViewInflatorIds { fun of(name: String) = ViewInflator.stableViewId(name) }
