package com.morpho.view.adapter

import android.graphics.Color
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorStateListsTest {
    @Test fun singleColor() {
        assertEquals(Color.RED, ColorStateLists.from("#FF0000")!!.defaultColor)
        assertEquals(0x112233, ColorStateLists.from(0x112233)!!.defaultColor)
    }

    @Test fun mapOfStates() {
        val csl = ColorStateLists.from(linkedMapOf("checked" to "#00FF00", "disabled" to "#888888", "default" to "#000000"))!!
        assertEquals(Color.GREEN, csl.getColorForState(intArrayOf(android.R.attr.state_checked, android.R.attr.state_enabled), 0))
        assertEquals(Color.parseColor("#888888"), csl.getColorForState(intArrayOf(), 0))
        assertEquals(Color.BLACK, csl.getColorForState(intArrayOf(android.R.attr.state_enabled), 0))
    }

    @Test fun invalidGivesNull() {
        assertNull(ColorStateLists.from("not a color"))
        assertNull(ColorStateLists.from(mapOf("bogus" to "#fff")))
    }

    @Test fun readFromBlueprintMapAndString() {
        val bp = BlueprintCompiler().compile(LayoutNode(type = "View", attributes = mapOf(
            "backgroundTintList" to mapOf("pressed" to "#FF0000", "default" to "#0000FF"),
            "strokeTint" to "#00FF00")))
        assertNotNull(bp.colorStateList(Attr.BACKGROUND_TINT_LIST))
        assertEquals(Color.GREEN, bp.colorStateList(Attr.STROKE_TINT)!!.defaultColor)
    }
}
