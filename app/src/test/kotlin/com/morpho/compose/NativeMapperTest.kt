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
}
