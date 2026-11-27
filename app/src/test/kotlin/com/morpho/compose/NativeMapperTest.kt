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
}
