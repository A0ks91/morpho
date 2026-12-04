package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.patch.ViewOp
import com.morpho.core.patch.ViewPatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Compose path applies only the attributes a view type supports, including patch carry-over. */
@RunWith(RobolectricTestRunner::class)
class ComposePatchApplicabilityTest {

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))

    @Test fun attributesTheTypeDoesNotSupportNeverReachTheSpec() {
        // buttonTint belongs to checkable controls, progress to progress bars, scaleType to image
        // views; a TextView spec must come out exactly as if they were not there.
        val spec =
            map("""{"version":1,"root":{"type":"TextView","attributes":{"text":"Hi","buttonTint":"#FF0000","progress":7,"scaleType":"centerCrop"}}}""")
        val text = spec as NativeSpec.Text
        assertEquals("Hi", text.text)
        assertNull(text.colorArgb)
        assertEquals(0, text.maxLines)
        assertEquals(false, text.allCaps)
    }

    @Test fun replaceCarryOverAppliesWhatTheNewTypeSupportsOnTheComposePath() {
        // Button -> Text swap: the op says only the text; textColor carries and applies, the
        // CheckBox-style buttonTint also carries but means nothing on a TextView.
        val tree =
            MoshiStreamingParser().parse(
                """{"version":1,"root":{"type":"Button","id":"cta","attributes":{"text":"Old","textColor":"#FF0000","buttonTint":"#123456"}}}""".byteInputStream(),
            )
        val patched =
            ViewPatcher.apply(
                tree,
                listOf(ViewOp.Replace("root", LayoutNode(type = "TextView", attributes = mapOf("text" to "New")))),
            ).root
        val spec = NativeMapper.map(patched) as NativeSpec.Text
        assertEquals("New", spec.text)
        assertEquals(0xFFFF0000.toInt(), spec.colorArgb) // the carried textColor, not the buttonTint
    }
}
