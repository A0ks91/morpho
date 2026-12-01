package com.morpho.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeFocusTest {
    @get:Rule val rule = createComposeRule()

    private val json = """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
        {"type":"TextView","id":"a","attributes":{"text":"A","focusable":"true","nextFocusDown":"@id/c"}},
        {"type":"TextView","id":"b","attributes":{"text":"B","focusable":"true"}},
        {"type":"TextView","id":"c","attributes":{"text":"C","focusable":"true"}}]}}"""

    @Test fun nextFocusDownSkipsTheNearestViewAndGoesToTheNamedOne() {
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) {} }
        rule.onNodeWithText("A").requestFocus()
        rule.onNodeWithText("A").assertIsFocused()
        rule.onNodeWithText("A").performKeyInput { keyDown(Key.DirectionDown); keyUp(Key.DirectionDown) }
        rule.onNodeWithText("C").assertIsFocused()
    }

    @Test fun nextFocusAttrsAreMappedWithTheViewId() {
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        fun find(n: NativeSpec): NativeSpec.Styled? = when (n) {
            is NativeSpec.Styled -> if (n.style.viewId == "a") n else find(n.child)
            is NativeSpec.Column -> n.children.firstNotNullOfOrNull { find(it) }
            else -> null
        }
        val first = find(spec) ?: error("no styled view with id a in $spec")
        assertEquals("a", first.style.viewId)
        assertEquals(mapOf("down" to "c"), first.style.nextFocus)
    }
}
