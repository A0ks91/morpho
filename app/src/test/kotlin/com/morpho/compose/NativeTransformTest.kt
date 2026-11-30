package com.morpho.compose

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeTransformTest {
    @get:Rule val rule = createComposeRule()

    private fun node(attrs: Map<String, Any>) = LayoutNode(type = "TextView", attributes = attrs + mapOf("text" to "hi"))

    @Test fun transformAttrsReachTheStyle() {
        val st =
            (NativeMapper.map(node(mapOf("rotation" to 45, "scaleX" to "2", "translationX" to "10dp", "translationY" to -4, "transformPivotX" to "0dp"))) as NativeSpec.Styled).style
        assertEquals(45f, st.rotation); assertEquals(2f, st.scaleX); assertEquals(1f, st.scaleY)
        assertEquals(10f, st.translationXDp); assertEquals(-4f, st.translationYDp); assertEquals(0f, st.pivotXDp)
        assertTrue(st.hasTransform)
    }

    @Test fun translationMovesTheDrawnView() {
        val moved = NativeMapper.map(node(mapOf("translationX" to "30dp")))
        rule.setContent { MorphoNative(moved, androidx.compose.ui.Modifier, onAction = {}) }
        val x = rule.onNodeWithText("hi").getBoundsInRoot().left
        assertTrue("moved right by about 30dp: $x", x.value >= 29f)
    }
}
