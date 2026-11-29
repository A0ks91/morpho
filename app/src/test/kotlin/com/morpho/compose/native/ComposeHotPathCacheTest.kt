package com.morpho.compose.native

import androidx.compose.ui.Alignment
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.hAlign
import com.morpho.compose.nativeui.vAlign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Gravity and colour parsing run on every recomposition; the caches must keep the values and cut the cost. */
@RunWith(RobolectricTestRunner::class)
class ComposeHotPathCacheTest {
    private val gravities =
        listOf(
            "center_vertical|center_horizontal",
            "top|start",
            "bottom|end",
            "center",
            "left|bottom",
            "right|top",
        )

    private fun oldParts(g: String) = g.split('|').map { it.trim() }.toSet()

    private fun oldHAlign(g: String): Alignment.Horizontal =
        oldParts(g).let {
            when {
                "center_horizontal" in it || "center" in it -> Alignment.CenterHorizontally
                "end" in it -> Alignment.End
                "right" in it -> androidx.compose.ui.AbsoluteAlignment.Right
                "left" in it -> androidx.compose.ui.AbsoluteAlignment.Left
                else -> Alignment.Start
            }
        }

    private fun oldVAlign(g: String): Alignment.Vertical =
        oldParts(g).let {
            when {
                "center_vertical" in it || "center" in it -> Alignment.CenterVertically
                "bottom" in it -> Alignment.Bottom
                else -> Alignment.Top
            }
        }

    private inline fun medianOf(
        rounds: Int,
        block: () -> Unit,
    ): Long {
        val samples = LongArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            block()
            samples[r] = System.nanoTime() - t0
        }
        samples.sort()
        return samples[rounds / 2]
    }

    @Test fun alignValuesAreUnchanged() {
        for (g in gravities) {
            assertEquals("hAlign($g)", oldHAlign(g), hAlign(g))
            assertEquals("vAlign($g)", oldVAlign(g), vAlign(g))
        }
    }

    @Test fun colorValuesAreUnchanged() {
        assertEquals(android.graphics.Color.parseColor("#FF00FF00"), NativeMapper.color("#FF00FF00"))
        assertEquals(android.graphics.Color.parseColor("#123456"), NativeMapper.color("#123456"))
        assertEquals(null, NativeMapper.color("@color/brand"))
        assertEquals(null, NativeMapper.color("not a colour"))
    }

    @Test fun cachedGravityParsingIsFasterThanRebuildingIt() {
        val rounds = 41
        repeat(20_000) { for (g in gravities) { oldHAlign(g); hAlign(g); oldVAlign(g); vAlign(g) } }
        val old = medianOf(rounds) { repeat(20_000) { for (g in gravities) { oldHAlign(g); oldVAlign(g) } } }
        val cached = medianOf(rounds) { repeat(20_000) { for (g in gravities) { hAlign(g); vAlign(g) } } }
        assertTrue("cached ${cached}ns should beat uncached ${old}ns", cached < old)
    }

    @Test fun cachedColourParsingIsFasterThanParsingAgain() {
        val rounds = 41
        val hexes = listOf("#FF00FF00", "#123456", "#FFFFFFFF", "#00000000")
        repeat(20_000) { for (h in hexes) { android.graphics.Color.parseColor(h); NativeMapper.color(h) } }
        val old = medianOf(rounds) { repeat(20_000) { for (h in hexes) android.graphics.Color.parseColor(h) } }
        val cached = medianOf(rounds) { repeat(20_000) { for (h in hexes) NativeMapper.color(h) } }
        assertTrue("cached ${cached}ns should beat uncached ${old}ns", cached < old)
    }
}
