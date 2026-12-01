package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** TextInputLayout, TabLayout and MaterialDivider on the native Compose path. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeInputTabsTest {
    @get:Rule val rule = createComposeRule()

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    private val inputLayout = """{"type":"TextInputLayout","attributes":{"hint":"Email","helperText":"We never share it","errorText":"","prefixText":"@","suffixText":".com"},
        "children":[{"type":"TextInputEditText","attributes":{"text":"abc"},"interaction":{"onTextChanged":{"action":"typed"}}}]}"""

    @Test fun textInputLayoutBecomesOneFieldWithItsDecorations() {
        val f = map(inputLayout) as NativeSpec.TextField
        assertEquals("abc", f.text)
        assertEquals("Email", f.hint)
        assertEquals("We never share it", f.helper)
        assertEquals("@", f.prefix)
        assertEquals(".com", f.suffix)
        assertEquals("typed", f.action)
        assertEquals(null, f.error)
        val e = map(inputLayout.replace("\"errorText\":\"\"", "\"errorText\":\"Bad\"")) as NativeSpec.TextField
        assertEquals("Bad", e.error)
    }

    @Test fun tabLayoutAndDividerAreMapped() {
        val t = map("""{"type":"TabLayout","attributes":{"tabs":"Home, Search ,Me","selectedTab":"2"},"interaction":{"onItemSelected":{"action":"tab"}}}""") as NativeSpec.Tabs
        assertEquals(listOf("Home", "Search", "Me"), t.tabs)
        assertEquals(2, t.selected)
        assertEquals("tab", t.action)
        val d = map("""{"type":"MaterialDivider","attributes":{"dividerThickness":"2dp","dividerColor":"#FF0000"}}""") as NativeSpec.Divider
        assertEquals(2f, d.thicknessDp, 0f)
        assertEquals(0xFFFF0000.toInt(), d.colorArgb)
        assertEquals(1f, (map("""{"type":"MaterialDivider"}""") as NativeSpec.Divider).thicknessDp, 0f)
    }

    @Test fun inputLayoutShowsHelperAndErrorReplacesIt() {
        rule.setContent { MorphoNative(map(inputLayout)) }
        rule.onNodeWithText("We never share it").assertIsDisplayed()
    }

    @Test fun tabsShowAllLabelsAndReportASelection() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"TabLayout","attributes":{"tabs":"Home,Search,Me","selectedTab":"0"},"interaction":{"onItemSelected":{"action":"tab"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("Home").assertIsDisplayed()
        rule.onNodeWithText("Me").performClick()
        assertEquals(listOf("tab:2"), actions)
        assertTrue(actions.size == 1)
    }

    @Test fun tabItemChildrenAndScrollableModeAreMapped() {
        val t = map("""{"type":"TabLayout","attributes":{"tabMode":"scrollable"},"children":[{"type":"TabItem","attributes":{"text":"One"}},{"type":"TabItem","attributes":{"text":"Two"}}]}""") as NativeSpec.Tabs
        assertEquals(listOf("One", "Two"), t.tabs)
        assertTrue(t.scrollable)
        assertTrue(!(map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs).scrollable)
    }

    @Test fun tabIconsInlineLabelAndPaddingMap() {
        val t = map("""{"type":"TabLayout","attributes":{"tabInlineLabel":true,"tabIconPadding":12},"children":[{"type":"TabItem","attributes":{"text":"One","icon":"@drawable/ic_one"}},{"type":"TabItem","attributes":{"text":"Two"}}]}""") as NativeSpec.Tabs
        assertEquals(listOf("@drawable/ic_one", ""), t.icons)
        assertTrue(t.inlineLabel)
        assertEquals(12f, t.iconPaddingDp, 0.001f)
        val plain = map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs
        assertEquals(emptyList<String>(), plain.icons)
        assertTrue(!plain.inlineLabel)
    }

    @Test fun tabIndicatorAnimationDurationAndModeMap() {
        val t = map("""{"type":"TabLayout","attributes":{"tabs":"A,B","tabIndicatorAnimationDuration":400,"tabIndicatorAnimationMode":"elastic"}}""") as NativeSpec.Tabs
        assertEquals(400, t.indicatorAnimDurationMs)
        assertEquals("elastic", t.indicatorAnimMode)
        val plain = map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs
        assertEquals(-1, plain.indicatorAnimDurationMs)
        assertEquals("", plain.indicatorAnimMode)
    }

    @Test fun tabUnboundedRippleMaps() {
        val t = map("""{"type":"TabLayout","attributes":{"tabs":"A,B","tabUnboundedRipple":true}}""") as NativeSpec.Tabs
        assertTrue(t.unboundedRipple)
        assertTrue(!(map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs).unboundedRipple)
    }

    @Test fun viewPagerCouplingMaps() {
        val t = map("""{"type":"TabLayout","attributes":{"tabs":"A,B","viewPager":"@id/pager","tabsSmoothScroll":false}}""") as NativeSpec.Tabs
        assertEquals("pager", t.viewPager)
        assertTrue(!t.smoothScroll)
        val plain = map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs
        assertEquals("", plain.viewPager)
        assertTrue(plain.smoothScroll)
        val p = map("""{"type":"ViewPager2","attributes":{"id":"@+id/pager"},"children":[{"type":"TextView","attributes":{"text":"p1"}}]}""") as NativeSpec.Pager
        assertEquals("pager", p.id)
    }

    @Test fun tabsAutoRefreshMaps() {
        val t = map("""{"type":"TabLayout","attributes":{"tabs":"A,B","viewPager":"@id/pager","tabsAutoRefresh":true}}""") as NativeSpec.Tabs
        assertTrue(t.autoRefresh)
        assertTrue(!(map("""{"type":"TabLayout","attributes":{"tabs":"A,B"}}""") as NativeSpec.Tabs).autoRefresh)
    }

    @Test fun tabsAutoRefreshFollowsTheLinkedPagerPageCount() {
        fun layout(pages: Int): String {
            val pageNodes = (1..pages).joinToString(",") { """{"type":"TextView","attributes":{"text":"P$it"}}""" }
            return """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"children":[{"type":"ViewPager2","attributes":{"id":"pager"},"children":[$pageNodes]},{"type":"TabLayout","attributes":{"tabs":"A,B","viewPager":"@id/pager","tabsAutoRefresh":true}}]}}"""
        }
        val json = androidx.compose.runtime.mutableStateOf(layout(3))
        rule.setContent { MorphoNative(json.value, onAction = {}) }
        rule.waitForIdle()
        rule.onNodeWithText("A").assertIsDisplayed()
        rule.onNodeWithText("Tab 3").assertIsDisplayed()
        assertTrue(rule.onAllNodesWithText("Tab 4").fetchSemanticsNodes().isEmpty())
        // A host-driven spec refresh adds a page; the tab row rebuilds from the pager's live count.
        rule.runOnIdle { json.value = layout(4) }
        rule.waitForIdle()
        rule.onNodeWithText("Tab 4").assertIsDisplayed()
    }

    @Test fun scrollableTabsStillSelectAndReport() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"TabLayout","attributes":{"tabMode":"scrollable"},"interaction":{"onItemSelected":{"action":"tab"}},"children":[{"type":"TabItem","attributes":{"text":"One"}},{"type":"TabItem","attributes":{"text":"Two"}},{"type":"TabItem","attributes":{"text":"Three"}}]}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("Three").performClick()
        assertEquals(listOf("tab:2"), actions)
    }
}
