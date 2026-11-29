package com.morpho.compose

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * View types that used to fall through to Unsupported, which dropped the whole subtree on the Compose
 * path, plus the field attributes that already had a spec field but were never filled.
 */
@RunWith(RobolectricTestRunner::class)
class ComposeViewSweepTest {
    private fun map(json: String): NativeSpec =
        unwrap(NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())))

    /** A node with any style attribute comes back wrapped; the sweep is about the spec inside. */
    private fun unwrap(spec: NativeSpec): NativeSpec = if (spec is NativeSpec.Styled) unwrap(spec.child) else spec

    private val child = """{"type":"TextView","attributes":{"text":"inside"}}"""

    @Test fun containersThatStackContentKeepIt() {
        for (type in listOf("DrawerLayout", "SwipeRefreshLayout")) {
            val spec = map("""{"type":"$type","children":[$child]}""")
            assertTrue("$type -> $spec", spec is NativeSpec.Box)
            assertEquals("$type keeps its child", 1, (spec as NativeSpec.Box).children.size)
        }
    }

    @Test fun flexboxReadsFlexDirectionAndDefaultsToARow() {
        assertTrue(map("""{"type":"FlexboxLayout","children":[$child]}""") is NativeSpec.Row)
        assertTrue(map("""{"type":"FlexboxLayout","attributes":{"flexDirection":"column"},"children":[$child]}""") is NativeSpec.Column)
        assertTrue(map("""{"type":"FlexboxLayout","attributes":{"orientation":"vertical"},"children":[$child]}""") is NativeSpec.Column)
    }

    @Test fun aToggleGroupIsARowUnlessItIsVertical() {
        assertTrue(map("""{"type":"MaterialButtonToggleGroup","children":[$child]}""") is NativeSpec.Row)
        assertTrue(map("""{"type":"MaterialButtonToggleGroup","attributes":{"orientation":"vertical"},"children":[$child]}""") is NativeSpec.Column)
    }

    @Test fun motionLayoutKeepsItsConstraints() {
        val spec = map("""{"type":"MotionLayout","children":[{"type":"TextView","id":"a","attributes":{"text":"x"}}]}""")
        assertTrue(spec is NativeSpec.ConstraintBox)
        assertEquals(1, (spec as NativeSpec.ConstraintBox).children.size)
    }

    @Test fun theAutoCompleteAndMaterialSwitchFamiliesMapToTheirSpecs() {
        for (type in listOf("AutoCompleteTextView", "MultiAutoCompleteTextView", "MaterialAutoCompleteTextView")) {
            val spec = map("""{"type":"$type","attributes":{"hint":"h","text":"t"}}""")
            assertTrue("$type -> $spec", spec is NativeSpec.TextField)
            assertEquals("h", (spec as NativeSpec.TextField).hint)
        }
        assertTrue(map("""{"type":"SwitchMaterial","attributes":{"checked":true}}""") is NativeSpec.Switch)
    }

    @Test fun oneLineMeansSingleLineOnAField() {
        assertTrue((map("""{"type":"EditText","attributes":{"maxLines":1}}""") as NativeSpec.TextField).singleLine)
        assertTrue((map("""{"type":"EditText","attributes":{"singleLine":true}}""") as NativeSpec.TextField).singleLine)
        assertTrue(!(map("""{"type":"EditText","attributes":{"maxLines":3}}""") as NativeSpec.TextField).singleLine)
    }
}
