package com.morpho.view

import android.view.ContextThemeWrapper
import android.widget.TextView
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.FamilyAttrs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The rare-attr path looks up only the attrs a node holds and remembers the result on the blueprint. */
@RunWith(RobolectricTestRunner::class)
class FamilyAttrsPlanTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun bp(attrs: String): ViewBlueprint =
        BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"TextView","attributes":{$attrs}}}""".byteInputStream()))

    @Test fun theSamePlanIsReusedAndGivesTheSameResultOnEveryView() {
        val b = bp("\"firstBaselineToTopHeight\":300,\"minLines\":2")
        val first = TextView(ctx).also { FamilyAttrs.apply(it, b) }
        val plan = b.handlerPlan
        assertNotNull(plan)
        val second = TextView(ctx).also { FamilyAttrs.apply(it, b) }
        assertEquals(plan, b.handlerPlan)
        assertEquals(300, first.firstBaselineToTopHeight)
        assertEquals(300, second.firstBaselineToTopHeight)
    }

    @Test fun changingAnAttrDropsThePlanSoTheNextApplyUsesTheNewSet() {
        val b = bp("\"firstBaselineToTopHeight\":5")
        FamilyAttrs.apply(TextView(ctx), b)
        assertNotNull(b.handlerPlan)
        b.setAttr(Attr.S5_FIRST_BASELINE_TO_TOP_HEIGHT, 7)
        assertNull(b.handlerPlan)
        FamilyAttrs.apply(TextView(ctx), b)
        assertNotNull(b.handlerPlan)
    }

    @Test fun aNodeWithNoRareAttrsAppliesNothingAndRestoreIsHarmless() {
        val b = bp("\"text\":\"hi\"")
        val v = TextView(ctx)
        FamilyAttrs.apply(v, b)
        FamilyAttrs.restore(v)
        assertEquals("", v.text.toString())
    }

    @Test fun rareKeysAreWorkedOutWhenTheNodeIsCompiled() {
        val withRare = bp("\"firstBaselineToTopHeight\":300,\"alpha\":0.5")
        assertEquals(listOf(Attr.S5_FIRST_BASELINE_TO_TOP_HEIGHT), withRare.rareAttrKeys().toList())
        assertEquals(0, bp("\"alpha\":0.5").rareAttrKeys().size)
    }

    @Test fun aNodeWithNoRareAttrBuildsNoPlanAndStillInflatesFine() {
        val b = bp("\"alpha\":0.5")
        TextView(ctx).also { FamilyAttrs.apply(it, b) }
        assertNull(b.handlerPlan)
    }

    @Test fun rareKeysFollowAttrChangesAndSurviveADeepCopy() {
        val b = bp("\"alpha\":0.5")
        assertEquals(0, b.rareAttrKeys().size)
        b.setAttr(Attr.S5_FIRST_BASELINE_TO_TOP_HEIGHT, 300)
        assertEquals(1, b.rareAttrKeys().size)
        assertEquals(1, b.deepCopy().rareAttrKeys().size)
        b.removeAttr(Attr.S5_FIRST_BASELINE_TO_TOP_HEIGHT)
        assertEquals(0, b.rareAttrKeys().size)
    }
}
