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
        for (type in listOf("DrawerLayout")) {
            val spec = map("""{"type":"$type","children":[$child]}""")
            assertTrue("$type -> $spec", spec is NativeSpec.Box)
            assertEquals("$type keeps its child", 1, (spec as NativeSpec.Box).children.size)
        }
        val refresh = map("""{"type":"SwipeRefreshLayout","children":[$child]}""")
        assertTrue("SwipeRefreshLayout -> $refresh", refresh is NativeSpec.Refresh)
        assertEquals("SwipeRefreshLayout keeps its child", 1, (refresh as NativeSpec.Refresh).children.size)
    }

    @Test fun moreLibraryViewsMapToTheirBaseRenderer() {
        for (type in listOf("ViewGroup", "FitWindowsFrameLayout", "ContentFrameLayout", "CircularRevealFrameLayout", "MaskableFrameLayout")) {
            assertTrue(type, map("""{"type":"$type","children":[$child]}""") is NativeSpec.Box)
        }
        assertTrue(map("""{"type":"CollapsingToolbarLayout","children":[$child]}""") is NativeSpec.CollapsingToolbar)
        for (type in listOf("AppBarLayout", "ButtonBarLayout", "FitWindowsLinearLayout", "OverflowLinearLayout")) {
            assertTrue(type, map("""{"type":"$type","children":[$child]}""") is NativeSpec.Column)
        }
        assertTrue(map("""{"type":"ButtonBarLayout","attributes":{"orientation":"horizontal"},"children":[$child]}""") is NativeSpec.Row)
        assertTrue(map("""{"type":"AppCompatSeekBar"}""") is NativeSpec.Slider)
        assertTrue(map("""{"type":"AppCompatSpinner"}""") is NativeSpec.Dropdown)
        assertTrue(map("""{"type":"AppCompatRatingBar"}""") is NativeSpec.Rating)
        assertTrue(map("""{"type":"CheckedTextView","attributes":{"text":"a"}}""") is NativeSpec.CheckBox)
        assertTrue(map("""{"type":"AppCompatAutoCompleteTextView"}""") is NativeSpec.TextField)
        assertTrue(map("""{"type":"Group"}""") is NativeSpec.Spacer)
    }

    @Test fun relativeLayoutBecomesConstraintsFromItsRules() {
        val spec = map("""{"type":"RelativeLayout","children":[
            {"type":"TextView","id":"a","attributes":{"text":"a"},"layoutParams":{"layout_alignParentTop":"true","layout_centerHorizontal":"true"}},
            {"type":"TextView","id":"b","attributes":{"text":"b"},"layoutParams":{"layout_below":"@id/a","layout_toRightOf":"@id/a","layout_alignParentBottom":"false"}}]}""") as NativeSpec.ConstraintBox
        val a = spec.children[0].constraints
        assertEquals("parent", a["toptotop"])
        assertEquals("parent", a["lefttoleft"])
        assertEquals("parent", a["righttoright"])
        val b = spec.children[1].constraints
        assertEquals("@id/a", b["toptobottom"])
        assertEquals("@id/a", b["lefttoright"])
        assertTrue("bottomtobottom" !in b)
    }

    @Test fun flexboxReadsFlexDirectionAndDefaultsToARow() {
        assertEquals("row", (map("""{"type":"FlexboxLayout","children":[$child]}""") as NativeSpec.Flex).direction)
        assertEquals("column", (map("""{"type":"FlexboxLayout","attributes":{"flexDirection":"column"},"children":[$child]}""") as NativeSpec.Flex).direction)
        assertEquals("column", (map("""{"type":"FlexboxLayout","attributes":{"orientation":"vertical"},"children":[$child]}""") as NativeSpec.Flex).direction)
    }

    @Test fun flexboxReadsTheFlexAttrs() {
        val f = map("""{"type":"FlexboxLayout","attributes":{"flexWrap":"wrap","justifyContent":"space_between","alignItems":"center","alignContent":"flex_end"},"children":[
            {"type":"TextView","attributes":{"text":"a"},"layoutParams":{"flexGrow":1,"flexBasisPercent":0.5,"order":2,"alignSelf":"flex_end"}},
            {"type":"TextView","attributes":{"text":"b"}}]}""") as NativeSpec.Flex
        assertEquals("wrap", f.wrap)
        assertEquals("space_between", f.justify)
        assertEquals("center", f.alignItems)
        assertEquals("flex_end", f.alignContent)
        assertEquals(listOf(1f, 0f), f.grows)
        assertEquals(listOf(0.5f, -1f), f.basisPercents)
        assertEquals(listOf(2, 0), f.orders)
        assertEquals(listOf("flex_end", ""), f.alignSelfs)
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
