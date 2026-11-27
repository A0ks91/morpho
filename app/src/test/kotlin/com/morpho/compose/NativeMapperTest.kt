package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeMapperTest {
    private fun map(json: String, unsupported: MutableList<String> = mutableListOf()) =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())) { unsupported += it }

    @Test fun verticalLinearLayoutBecomesColumnWithPaddingAndText() {
        val spec = map("""{"type":"LinearLayout","attributes":{"orientation":"vertical","padding":"16dp"},
            "children":[{"type":"TextView","attributes":{"text":"Hi","textSize":"18sp","textColor":"#FF0000"}}]}""")
        val col = spec as NativeSpec.Column
        assertEquals(16f, col.paddingDp)
        val text = col.children.single() as NativeSpec.Text
        assertEquals("Hi", text.text)
        assertEquals(18f, text.sizeSp)
        assertEquals(0xFFFF0000.toInt(), text.colorArgb)
    }

    @Test fun horizontalBecomesRowAndButtonKeepsAction() {
        val spec = map("""{"type":"LinearLayout","attributes":{"orientation":"horizontal"},
            "children":[{"type":"Button","attributes":{"text":"Go"},"interaction":{"onClick":{"action":"navigate"}}}]}""")
        val btn = (spec as NativeSpec.Row).children.single() as NativeSpec.Button
        assertEquals("Go", btn.text)
        assertEquals("navigate", btn.action)
    }

    @Test fun unknownTypesAreReportedNotCrashed() {
        val seen = mutableListOf<String>()
        val spec = map("""{"type":"FrameLayout","children":[{"type":"WebView"}]}""", seen)
        assertTrue((spec as NativeSpec.Box).children.single() is NativeSpec.Unsupported)
        assertEquals(listOf("WebView"), seen)
    }

    @Test fun editTextCheckBoxSwitchSliderMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"EditText","attributes":{"text":"x","hint":"Name"},"interaction":{"onTextChanged":{"action":"typed"}}},
            {"type":"CheckBox","attributes":{"text":"Agree","checked":true},"interaction":{"onCheckedChanged":{"action":"toggled"}}},
            {"type":"Switch","attributes":{"checked":false}},
            {"type":"SeekBar","attributes":{"progress":30,"max":50},"interaction":{"onProgressChanged":{"action":"vol"}}}]}""") as NativeSpec.Column
        val tf = spec.children[0] as NativeSpec.TextField
        assertEquals("x", tf.text); assertEquals("Name", tf.hint); assertEquals("typed", tf.action)
        val cb = spec.children[1] as NativeSpec.CheckBox
        assertEquals(true, cb.checked); assertEquals("toggled", cb.action)
        val sw = spec.children[2] as NativeSpec.Switch
        assertEquals(false, sw.checked)
        val sl = spec.children[3] as NativeSpec.Slider
        assertEquals(30f, sl.value); assertEquals(50f, sl.valueTo); assertEquals("vol", sl.action)
    }

    @Test fun imageAndSpacerMap() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"ImageView","attributes":{"src":"@drawable/logo","contentDescription":"Logo","width":"48dp","height":"48dp"}},
            {"type":"Space","attributes":{"width":"8dp","height":"16dp"}}]}""") as NativeSpec.Column
        val img = spec.children[0] as NativeSpec.Image
        assertEquals("logo", img.drawableName); assertEquals("Logo", img.contentDescription); assertEquals(48f, img.widthDp)
        val sp = spec.children[1] as NativeSpec.Spacer
        assertEquals(8f, sp.widthDp); assertEquals(16f, sp.heightDp)
    }

    @Test fun commonStyleBecomesAStyledWrapper() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"a","background":"#112233","alpha":0.5,"visibility":"invisible"},
             "layoutParams":{"width":"match_parent","height":"48dp","weight":1,"margin":"8dp"}}]}""") as NativeSpec.Column
        val styled = spec.children.single() as NativeSpec.Styled
        assertTrue(styled.child is NativeSpec.Text)
        val st = styled.style
        assertEquals(0xFF112233.toInt(), st.backgroundArgb)
        assertEquals(0.5f, st.alpha); assertEquals(NativeSpec.Visibility.INVISIBLE, st.visibility)
        assertTrue(st.fillWidth); assertEquals(48f, st.heightDp); assertEquals(1f, st.weight); assertEquals(8f, st.marginDp)
    }

    @Test fun goneViewsAreDroppedAndPlainViewsAreNotWrapped() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"hidden","visibility":"gone"}},
            {"type":"TextView","attributes":{"text":"plain"}}]}""") as NativeSpec.Column
        assertEquals(1, spec.children.size)
        assertTrue(spec.children.single() is NativeSpec.Text)
    }

    @Test fun textStyleProgressRadioAndDivider() {
        val spec = map("""{"type":"LinearLayout","children":[
            {"type":"TextView","attributes":{"text":"b","textStyle":"bold|italic","maxLines":2}},
            {"type":"ProgressBar","attributes":{"progress":40,"max":80}},
            {"type":"ProgressBar","attributes":{"indeterminate":true}},
            {"type":"RadioButton","attributes":{"text":"r","checked":true},"interaction":{"onCheckedChanged":{"action":"pick"}}},
            {"type":"View","attributes":{"height":"1dp","background":"#CCCCCC"}}]}""") as NativeSpec.Column
        val t = spec.children[0] as NativeSpec.Text
        assertTrue(t.bold); assertTrue(t.italic); assertEquals(2, t.maxLines)
        val p = spec.children[1] as NativeSpec.Progress
        assertEquals(0.5f, p.fraction); assertEquals(false, p.indeterminate)
        assertEquals(true, (spec.children[2] as NativeSpec.Progress).indeterminate)
        val r = spec.children[3] as NativeSpec.RadioButton
        assertEquals(true, r.checked); assertEquals("pick", r.action)
        assertTrue(spec.children[4] is NativeSpec.Styled)
    }

    @Test fun gravityAndPerSideInsetsMap() {
        val spec = map("""{"type":"LinearLayout","attributes":{"gravity":"center_horizontal|bottom"},"children":[
            {"type":"TextView","attributes":{"text":"t","gravity":"center","paddingStart":"4dp","paddingTop":"2dp"},
             "layoutParams":{"marginLeft":"6dp","marginBottom":"3dp"}}]}""") as NativeSpec.Column
        assertEquals("center_horizontal|bottom", spec.gravity)
        val styled = spec.children.single() as NativeSpec.Styled
        assertEquals(NativeSpec.Insets(6f, 0f, 0f, 3f), styled.style.margin)
        assertEquals(NativeSpec.Insets(4f, 2f, 0f, 0f), styled.style.padding)
        assertEquals("center", (styled.child as NativeSpec.Text).gravity)
    }

    @Test fun horizontalAndVerticalInsetsShorthands() {
        val spec = map("""{"type":"FrameLayout","children":[
            {"type":"TextView","attributes":{"text":"t","paddingHorizontal":"5dp","paddingVertical":"7dp"}}]}""") as NativeSpec.Box
        val st = (spec.children.single() as NativeSpec.Styled).style
        assertEquals(NativeSpec.Insets(5f, 7f, 5f, 7f), st.padding)
    }
}
