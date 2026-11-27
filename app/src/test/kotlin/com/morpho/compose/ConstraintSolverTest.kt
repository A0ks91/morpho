package com.morpho.compose

import com.morpho.compose.nativeui.Anchor
import com.morpho.compose.nativeui.ConstraintRule
import com.morpho.compose.nativeui.ConstraintRules
import com.morpho.compose.nativeui.ConstraintSolver
import com.morpho.compose.nativeui.BarrierSpec
import com.morpho.compose.nativeui.Edge
import com.morpho.compose.nativeui.Guide
import com.morpho.compose.nativeui.PARENT
import org.junit.Assert.assertEquals
import org.junit.Test

class ConstraintSolverTest {
    private val sizes = mapOf("a" to (40 to 20), "b" to (30 to 10), "c" to (0 to 0))
    private fun solve(rules: List<ConstraintRule>) = ConstraintSolver.solve(rules, 200, 100) { i, ew, eh ->
        val base = sizes[rules[i].id] ?: (10 to 10)
        (ew ?: base.first) to (eh ?: base.second)
    }

    @Test fun pinnedToParentStartAndTop() {
        val p = solve(listOf(ConstraintRule("a", left = Anchor(PARENT, Edge.LEFT), top = Anchor(PARENT, Edge.TOP))))[0]
        assertEquals(0, p.x); assertEquals(0, p.y)
    }

    @Test fun centeredBetweenParentEdgesWithBias() {
        val rule = ConstraintRule("a", left = Anchor(PARENT, Edge.LEFT), right = Anchor(PARENT, Edge.RIGHT),
            top = Anchor(PARENT, Edge.TOP), bottom = Anchor(PARENT, Edge.BOTTOM))
        val p = solve(listOf(rule))[0]
        assertEquals(80, p.x); assertEquals(40, p.y)
        val biased = solve(listOf(rule.copy(hBias = 0f)))[0]
        assertEquals(0, biased.x)
    }

    @Test fun siblingChainsAndMatchConstraintSpansBetweenAnchors() {
        val a = ConstraintRule("a", left = Anchor(PARENT, Edge.LEFT), top = Anchor(PARENT, Edge.TOP))
        val b = ConstraintRule("b", left = Anchor("a", Edge.RIGHT), right = Anchor(PARENT, Edge.RIGHT),
            top = Anchor("a", Edge.BOTTOM), matchWidth = true)
        val r = solve(listOf(b, a)) // dependency order must not depend on list order
        assertEquals(40, r[0].x); assertEquals(160, r[0].w); assertEquals(20, r[0].y)
    }

    @Test fun cycleFallsBackWithoutHanging() {
        val a = ConstraintRule("a", left = Anchor("b", Edge.RIGHT))
        val b = ConstraintRule("b", left = Anchor("a", Edge.RIGHT))
        assertEquals(2, solve(listOf(a, b)).size)
    }

    private val c = mapOf<String, Any?>("starttostart" to "parent", "endtostart" to "x", "horizontalbias" to 0.25)

    @Test fun startEndMapToLeftRightInLtr() {
        val r = ConstraintRules.resolve("a", c, rtl = false, matchWidth = false, matchHeight = false)
        assertEquals(Anchor(PARENT, Edge.LEFT), r.left)
        assertEquals(Anchor("x", Edge.LEFT), r.right)
        assertEquals(0.25f, r.hBias)
    }

    @Test fun startEndMirrorInRtlIncludingBias() {
        val r = ConstraintRules.resolve("a", c, rtl = true, matchWidth = false, matchHeight = false)
        assertEquals(Anchor(PARENT, Edge.RIGHT), r.right)
        assertEquals(Anchor("x", Edge.RIGHT), r.left) // endToStart: end is left in RTL, start edge of x is its right
        assertEquals(0.75f, r.hBias)
    }

    private val P = PARENT
    private fun lr(id: String, l: Anchor, r: Anchor, vararg more: Pair<String, Any>) = ConstraintRule(id, left = l, right = r, top = Anchor(P, Edge.TOP))

    @Test fun percentWidthIsAFractionOfTheParent() {
        val r = ConstraintRule("a", left = Anchor(P, Edge.LEFT), right = Anchor(P, Edge.RIGHT), top = Anchor(P, Edge.TOP), matchWidth = true, widthPercent = 0.25f)
        assertEquals(50, solve(listOf(r))[0].w)
    }

    @Test fun ratioDerivesHeightFromWidth() {
        val r = ConstraintRule("a", left = Anchor(P, Edge.LEFT), right = Anchor(P, Edge.RIGHT), top = Anchor(P, Edge.TOP),
            matchWidth = true, matchHeight = true, ratio = 2f)
        val p = solve(listOf(r))[0]
        assertEquals(200, p.w); assertEquals(100, p.h)
        val byHeight = solve(listOf(r.copy(matchWidth = false, ratioBy = 'W', bottom = Anchor(P, Edge.BOTTOM))))[0]
        assertEquals(200, byHeight.w)
    }

    @Test fun verticalGuidelineAtPercentAndFromEnd() {
        val g = ConstraintRule("g", guide = Guide(vertical = true, percent = 0.25f))
        val a = ConstraintRule("a", left = Anchor("g", Edge.RIGHT), top = Anchor(P, Edge.TOP))
        assertEquals(50, solve(listOf(g, a))[1].x)
        val ge = ConstraintRule("g", guide = Guide(vertical = true, end = 30))
        assertEquals(170, solve(listOf(ge, a))[1].x)
        val gh = ConstraintRule("g", guide = Guide(vertical = false, begin = 60))
        val b = ConstraintRule("b", top = Anchor("g", Edge.BOTTOM), left = Anchor(P, Edge.LEFT))
        assertEquals(60, solve(listOf(gh, b))[1].y)
    }

    @Test fun barrierSitsAtTheFarthestReferencedEdge() {
        val a = ConstraintRule("a", left = Anchor(P, Edge.LEFT), top = Anchor(P, Edge.TOP)) // 40 wide
        val b = ConstraintRule("b", left = Anchor(P, Edge.LEFT), top = Anchor("a", Edge.BOTTOM)) // 30 wide
        val bar = ConstraintRule("bar", barrier = BarrierSpec(Edge.RIGHT, listOf("a", "b")))
        val c = ConstraintRule("c", left = Anchor("bar", Edge.RIGHT), top = Anchor(P, Edge.TOP))
        val r = solve(listOf(c, bar, b, a))
        assertEquals(40, r[0].x)
    }

    private fun chain(style: Int, vararg extra: ConstraintRule): List<ConstraintRule> {
        val a = ConstraintRule("a", left = Anchor(P, Edge.LEFT), right = Anchor("b", Edge.LEFT), top = Anchor(P, Edge.TOP), hStyle = style)
        val b = ConstraintRule("b", left = Anchor("a", Edge.RIGHT), right = Anchor(P, Edge.RIGHT), top = Anchor(P, Edge.TOP))
        return listOf(a, b) + extra
    }

    @Test fun spreadChainSharesTheFreeSpace() {
        val r = solve(chain(0)) // a=40, b=30, free=130, 3 gaps
        assertEquals(43, r[0].x); assertEquals(43 + 40 + 43, r[1].x)
    }

    @Test fun spreadInsidePinsTheEnds() {
        val r = solve(chain(1))
        assertEquals(0, r[0].x); assertEquals(170, r[1].x)
    }

    @Test fun packedChainIsCenteredAsAGroup() {
        val r = solve(chain(2))
        assertEquals(65, r[0].x); assertEquals(105, r[1].x)
    }

    @Test fun weightedMatchConstraintMembersSplitTheSpace() {
        val a = ConstraintRule("a", left = Anchor(P, Edge.LEFT), right = Anchor("b", Edge.LEFT), top = Anchor(P, Edge.TOP), matchWidth = true, hWeight = 1f)
        val b = ConstraintRule("b", left = Anchor("a", Edge.RIGHT), right = Anchor(P, Edge.RIGHT), top = Anchor(P, Edge.TOP), matchWidth = true, hWeight = 3f)
        val r = solve(listOf(a, b))
        assertEquals(50, r[0].w); assertEquals(150, r[1].w); assertEquals(50, r[1].x)
    }

    @Test fun verticalChainWorksOnTheYAxis() {
        val a = ConstraintRule("a", top = Anchor(P, Edge.TOP), bottom = Anchor("b", Edge.TOP), left = Anchor(P, Edge.LEFT), vStyle = 1)
        val b = ConstraintRule("b", top = Anchor("a", Edge.BOTTOM), bottom = Anchor(P, Edge.BOTTOM), left = Anchor(P, Edge.LEFT))
        val r = solve(listOf(a, b)) // a h=20, b h=10, parent 100, spread inside
        assertEquals(0, r[0].y); assertEquals(90, r[1].y)
    }

    @Test fun resolveReadsPercentRatioChainAndWeights() {
        val c = mapOf<String, Any?>("widthpercent" to 0.5, "dimensionratio" to "H,16:9", "horizontalchainstyle" to "packed", "horizontalweight" to 2, "verticalchainstyle" to "spread_inside")
        val r = ConstraintRules.resolve("a", c, rtl = false, matchWidth = true, matchHeight = true)
        assertEquals(0.5f, r.widthPercent); assertEquals(16f / 9f, r.ratio, 0.001f); assertEquals('H', r.ratioBy)
        assertEquals(2, r.hStyle); assertEquals(1, r.vStyle); assertEquals(2f, r.hWeight)
    }

    @Test fun resolveReadsGuidelineAndBarrier() {
        val g = ConstraintRules.resolve("g", mapOf("orientation" to "vertical", "guidebegin" to "20dp"), rtl = false, matchWidth = false, matchHeight = false, kind = "Guideline", density = 2f)
        assertEquals(Guide(vertical = true, begin = 40), g.guide)
        val b = ConstraintRules.resolve("b", mapOf("barrierdirection" to "end", "referencedids" to "a, b"), rtl = true, matchWidth = false, matchHeight = false, kind = "Barrier")
        assertEquals(BarrierSpec(Edge.LEFT, listOf("a", "b")), b.barrier)
    }
}

class ConstraintSolverBaselineTest {
    @org.junit.Test fun baselineAlignsToTarget() {
        val rules = listOf(
            ConstraintRule("a", left = Anchor(PARENT, Edge.LEFT), top = Anchor(PARENT, Edge.TOP)),
            ConstraintRule("b", left = Anchor("a", Edge.RIGHT), baseline = "a")
        )
        val sizes = listOf(40 to 60, 30 to 20)
        val bases = listOf(50, 15)
        val p = ConstraintSolver.solve(rules, 400, 400, baselineOf = { bases[it] }) { i, _, _ -> sizes[i] }
        // a at y=0, baseline 50; b baseline 15 -> y = 35
        org.junit.Assert.assertEquals(35, p[1].y)
        org.junit.Assert.assertEquals(40, p[1].x)
    }
    @org.junit.Test fun missingBaselineKeepsPosition() {
        val rules = listOf(
            ConstraintRule("a", left = Anchor(PARENT, Edge.LEFT), top = Anchor(PARENT, Edge.TOP)),
            ConstraintRule("b", left = Anchor("a", Edge.RIGHT), baseline = "a")
        )
        val p = ConstraintSolver.solve(rules, 400, 400) { _, _, _ -> 10 to 10 }
        org.junit.Assert.assertEquals(0, p[1].y)
    }
    @org.junit.Test fun resolveParsesBaseline() {
        val r = ConstraintRules.resolve("b", mapOf("baselinetobaseline" to "@id/a"), false, false, false)
        org.junit.Assert.assertEquals("a", r.baseline)
    }
}
