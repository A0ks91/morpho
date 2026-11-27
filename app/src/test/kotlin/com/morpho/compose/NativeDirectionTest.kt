package com.morpho.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.compose.nativeui.boxAlign
import com.morpho.compose.nativeui.hAlign
import com.morpho.compose.nativeui.hArrangement
import com.morpho.compose.nativeui.textAlignFor
import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Test

class NativeDirectionTest {
    private val ltr = LayoutDirection.Ltr
    private val rtl = LayoutDirection.Rtl

    @Test fun startAndEndFlipInRtl() {
        assertEquals(0, hAlign("start").align(10, 100, ltr)); assertEquals(90, hAlign("start").align(10, 100, rtl))
        assertEquals(90, hAlign("end").align(10, 100, ltr)); assertEquals(0, hAlign("end").align(10, 100, rtl))
    }

    @Test fun leftAndRightAreAbsolute() {
        for (d in listOf(ltr, rtl)) {
            assertEquals(0, hAlign("left").align(10, 100, d))
            assertEquals(90, hAlign("right").align(10, 100, d))
        }
    }

    @Test fun centerIsDirectionNeutral() {
        assertEquals(45, hAlign("center_horizontal").align(10, 100, ltr))
        assertEquals(45, hAlign("center_horizontal").align(10, 100, rtl))
    }

    private fun positions(a: Arrangement.Horizontal, d: LayoutDirection): Int {
        val out = IntArray(1)
        with(a) { Density(1f).arrange(100, intArrayOf(10), d, out) }
        return out[0]
    }

    @Test fun arrangementFollowsDirectionOnlyForStartEnd() {
        assertEquals(0, positions(hArrangement("start"), ltr)); assertEquals(90, positions(hArrangement("start"), rtl))
        assertEquals(90, positions(hArrangement("end"), ltr)); assertEquals(0, positions(hArrangement("end"), rtl))
        assertEquals(90, positions(hArrangement("right"), ltr)); assertEquals(90, positions(hArrangement("right"), rtl))
        assertEquals(0, positions(hArrangement("left"), ltr)); assertEquals(0, positions(hArrangement("left"), rtl))
    }

    @Test fun boxAlignmentLogicalVersusAbsolute() {
        val size = androidx.compose.ui.unit.IntSize(10, 10); val space = androidx.compose.ui.unit.IntSize(100, 100)
        assertEquals(0, boxAlign("start").align(size, space, ltr).x); assertEquals(90, boxAlign("start").align(size, space, rtl).x)
        assertEquals(0, boxAlign("left|bottom").align(size, space, rtl).x)
        assertEquals(90, boxAlign("right|bottom").align(size, space, rtl).x)
        assertEquals(90, boxAlign("right|bottom").align(size, space, rtl).y)
        assertEquals(90, boxAlign("end").align(size, space, ltr).x); assertEquals(0, boxAlign("end").align(size, space, rtl).x)
    }

    @Test fun textAlignKeepsLogicalAndAbsoluteApart() {
        assertEquals(TextAlign.Start, textAlignFor("start")); assertEquals(TextAlign.End, textAlignFor("end"))
        assertEquals(TextAlign.Left, textAlignFor("left")); assertEquals(TextAlign.Right, textAlignFor("right"))
        assertEquals(TextAlign.Center, textAlignFor("center"))
    }

    private fun map(json: String) = NativeMapper.map(com.morpho.core.parser.MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    @Test fun logicalAndAbsoluteInsetsStaySeparate() {
        val spec = map("""{"type":"FrameLayout","children":[{"type":"TextView","attributes":{"text":"t",
            "paddingStart":"4dp","paddingEnd":"6dp","paddingLeft":"1dp","paddingHorizontal":"9dp"},
            "layoutParams":{"marginStart":"2dp","marginRight":"3dp"}}]}""") as NativeSpec.Box
        val st = (spec.children.single() as NativeSpec.Styled).style
        assertEquals(NativeSpec.Insets(left = 1f, start = 4f, end = 6f), st.padding)
        assertEquals(NativeSpec.Insets(right = 3f, start = 2f), st.margin)
    }

    @Test fun layoutDirectionAttrMaps() {
        fun dir(v: String) = ((map("""{"type":"FrameLayout","children":[{"type":"TextView","attributes":{"text":"t","layoutDirection":"$v"}}]}""")
            as NativeSpec.Box).children.single() as? NativeSpec.Styled)?.style?.direction
        assertEquals(NativeSpec.Direction.RTL, dir("rtl"))
        assertEquals(NativeSpec.Direction.LTR, dir("ltr"))
        assertEquals(null, dir("inherit"))
    }
}
