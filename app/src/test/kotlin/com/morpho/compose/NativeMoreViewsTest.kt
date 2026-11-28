package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Library and AppCompat aliases plus the extra text, field and enabled attributes on the native Compose path. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeMoreViewsTest {
    @get:Rule val rule = createComposeRule()

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    @Test fun libraryAliasesMapToTheSameSpecsAsTheBaseViews() {
        assertTrue(map("""{"type":"AppCompatTextView","attributes":{"text":"a"}}""") is NativeSpec.Text)
        assertTrue(map("""{"type":"MaterialTextView","attributes":{"text":"a"}}""") is NativeSpec.Text)
        assertTrue(map("""{"type":"AppCompatButton","attributes":{"text":"a"}}""") is NativeSpec.Button)
        assertTrue(map("""{"type":"MaterialCheckBox"}""") is NativeSpec.CheckBox)
        assertTrue(map("""{"type":"AppCompatCheckBox"}""") is NativeSpec.CheckBox)
        assertTrue(map("""{"type":"MaterialRadioButton"}""") is NativeSpec.RadioButton)
        assertTrue(map("""{"type":"AppCompatRadioButton"}""") is NativeSpec.RadioButton)
        assertTrue(map("""{"type":"ToggleButton"}""") is NativeSpec.Switch)
        assertTrue(map("""{"type":"ShapeableImageView"}""") is NativeSpec.Image)
        assertTrue(map("""{"type":"AppCompatImageView"}""") is NativeSpec.Image)
        assertTrue(map("""{"type":"MaterialCardView"}""") is NativeSpec.Box)
        assertTrue(map("""{"type":"CoordinatorLayout"}""") is NativeSpec.Box)
        assertTrue(map("""{"type":"LinearLayoutCompat","attributes":{"orientation":"horizontal"}}""") is NativeSpec.Row)
        assertTrue(map("""{"type":"AppCompatEditText"}""") is NativeSpec.TextField)
    }

    @Test fun textAttributesAreMapped() {
        val t = map("""{"type":"TextView","attributes":{"text":"x","lines":"2","textAllCaps":true,"letterSpacing":"0.1","ellipsize":"end","textStyle":"bold|italic"}}""") as NativeSpec.Text
        assertEquals(2, t.maxLines)
        assertTrue(t.allCaps)
        assertEquals(0.1f, t.letterSpacing, 0.0001f)
        assertTrue(t.ellipsize)
        assertTrue(t.bold && t.italic)
        val d = map("""{"type":"TextView","attributes":{"text":"x"}}""") as NativeSpec.Text
        assertFalse(d.allCaps || d.ellipsize)
        assertEquals(0f, d.letterSpacing, 0f)
    }

    @Test fun fieldAndEnabledAttributesAreMapped() {
        val f = map("""{"type":"EditText","attributes":{"inputType":"textPassword","singleLine":true,"enabled":false,"maxLines":"3"}}""") as NativeSpec.TextField
        assertTrue(f.password && f.singleLine && !f.enabled)
        assertEquals(3, f.maxLines)
        assertFalse((map("""{"type":"Button","attributes":{"text":"b","enabled":"false"}}""") as NativeSpec.Button).enabled)
        assertFalse((map("""{"type":"CheckBox","attributes":{"enabled":false}}""") as NativeSpec.CheckBox).enabled)
        assertFalse((map("""{"type":"Switch","attributes":{"enabled":false}}""") as NativeSpec.Switch).enabled)
        assertFalse((map("""{"type":"RadioButton","attributes":{"enabled":false}}""") as NativeSpec.RadioButton).enabled)
        assertTrue((map("""{"type":"EditText"}""") as NativeSpec.TextField).enabled)
    }

    @Test fun aliasedButtonRendersAndDisabledButtonIsNotEnabled() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"AppCompatButton","attributes":{"text":"Alias"}},
            {"type":"MaterialButton","attributes":{"text":"Off","enabled":false}}]}""")
        rule.setContent { MorphoNative(spec) }
        rule.onNodeWithText("Alias").assertIsDisplayed()
        rule.onNodeWithText("Off").assertIsNotEnabled()
    }

    @Test fun linesIsExactSoAShortTextReservesThatManyLines() {
        val three = map("""{"type":"TextView","attributes":{"text":"x","lines":"3"}}""") as NativeSpec.Text
        assertEquals(3, three.minLines)
        assertEquals(3, three.maxLines)
        assertEquals(0, (map("""{"type":"TextView","attributes":{"text":"x","maxLines":"3"}}""") as NativeSpec.Text).minLines)
        assertEquals(2, (map("""{"type":"TextView","attributes":{"text":"x","minLines":"2"}}""") as NativeSpec.Text).minLines)
        val both = map("""{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[
            {"type":"TextView","attributes":{"text":"alpha","lines":"1"}},{"type":"TextView","attributes":{"text":"beta","lines":"3"}}]}""")
        rule.setContent { MorphoNative(both) }
        val h1 = rule.onNodeWithText("alpha").fetchSemanticsNode().size.height
        val h3 = rule.onNodeWithText("beta").fetchSemanticsNode().size.height
        assertTrue("lines=3 must be about three times lines=1: $h1 vs $h3", h3 >= h1 * 2.5f)
    }

    @Test fun themeTintAndShapeAttrsReachTheNativeSpecs() {
        val img = map("""{"type":"ImageView","attributes":{"src":"@drawable/ic","tint":"#FF0000"}}""") as NativeSpec.Image
        assertEquals(0xFFFF0000.toInt(), img.tintArgb)
        assertEquals(null, (map("""{"type":"ImageView","attributes":{"src":"@drawable/ic"}}""") as NativeSpec.Image).tintArgb)
        val btn = map("""{"type":"MaterialButton","attributes":{"text":"Go","backgroundTint":"#00FF00","textColor":"#000000"}}""") as NativeSpec.Button
        assertEquals(0xFF00FF00.toInt(), btn.containerArgb)
        assertEquals(0xFF000000.toInt(), btn.textArgb)
        val card = map("""{"type":"MaterialCardView","attributes":{"cardCornerRadius":"12dp","cardBackgroundColor":"#EEEEEE"}}""")
        val style = (card as? NativeSpec.Styled)?.style
        assertEquals(12f, style?.cornerDp ?: -1f, 0f)
        assertEquals(0xFFEEEEEE.toInt(), style?.backgroundArgb)
        val plain = map("""{"type":"MaterialCardView","attributes":{"radius":"8dp"}}""") as? NativeSpec.Styled
        assertEquals(8f, plain?.style?.cornerDp ?: -1f, 0f)
    }

    @Test fun tintedButtonStillRendersAndClicks() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"MaterialButton","attributes":{"text":"Go","backgroundTint":"#00FF00"},"interaction":{"onClick":{"action":"go"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("Go").performClick()
        assertEquals(listOf("go"), actions)
    }
}
