package com.morpho.compose

import com.morpho.compose.nativeui.Anchor
import com.morpho.compose.nativeui.ConstraintRule
import com.morpho.compose.nativeui.ConstraintRules
import com.morpho.compose.nativeui.ConstraintSolver
import com.morpho.compose.nativeui.Edge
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
}
