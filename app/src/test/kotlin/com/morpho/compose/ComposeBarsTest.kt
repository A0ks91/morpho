package com.morpho.compose

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.morpho.compose.nativeui.NativeSpec
import androidx.compose.ui.test.performClick
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Modifier
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComposeBarsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun topAppBarShowsTitleAndItemsAndReportsClicks() {
        val clicks = mutableListOf<String>()
        val json = """{"version":1,"root":{"type":"TopAppBar","attributes":{"title":"Inbox","subtitle":"3 new","menuItems":"Search,Share"},"interaction":{"onMenuItemClick":{"action":"menu"}}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { clicks += it } }
        rule.onNodeWithText("Inbox").assertExists(); rule.onNodeWithText("3 new").assertExists()
        rule.onNodeWithText("Share").performClick()
        assertEquals(listOf("menu:Share"), clicks)
    }

    private fun bar(attrs: String, clicks: MutableList<String>) {
        val json = """{"version":1,"root":{"type":"MaterialToolbar","attributes":{$attrs},"interaction":{"onMenuItemClick":{"action":"menu"}}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { clicks += it } }
    }

    private fun bottomBarMenuX(attrs: String): Float {
        val json = """{"version":1,"root":{"type":"BottomAppBar","attributes":{"title":"Title","menuItems":"Go"$attrs}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { } }
        return rule.onNodeWithTag("appbar-item-Go").fetchSemanticsNode().positionInRoot.x
    }

    @Test fun bottomAppBarMenuStaysAtTheEndByDefault() {
        val x = bottomBarMenuX("")
        assert(x > 100f) { "menu at the end: $x" }
    }

    @Test fun bottomAppBarMenuAlignmentStartMovesTheMenuToTheStart() {
        val x = bottomBarMenuX(""","menuAlignmentMode":"start"""")
        assert(x < 40f) { "menu right after the start padding: $x" }
    }

    @Test fun bottomAppBarMenuFollowsAnEndAlignedFab() {
        val x = bottomBarMenuX(""","fabAlignmentMode":"end"""")
        assert(x < 40f) { "menu moved to the start: $x" }
    }

    private fun drawerSubheaderX(extra: String): Float {
        val json = """{"version":1,"root":{"type":"NavigationView","attributes":{"menu":"@menu/morpho_test_drawer_menu"$extra}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { } }
        rule.onNodeWithText("Work").assertExists()
        rule.onNodeWithTag("drawer-separator").assertExists()
        return rule.onNodeWithText("Labels", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
    }

    private fun railDividerCount(extra: String): Int {
        val json = """{"version":1,"root":{"type":"NavigationRailView","attributes":{"menu":"@menu/morpho_test_drawer_menu","expanded":"true"$extra}}}"""
        val spec = NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()))
        rule.setContent { MorphoNative(spec, Modifier) { } }
        return rule.onAllNodesWithTag("rail-divider", useUnmergedTree = true).fetchSemanticsNodes().size
    }

    @Test fun expandedRailDrawsASubmenuDividerOnlyWhenEnabled() { assertEquals(1, railDividerCount(""","submenuDividersEnabled":"true"""")) }

    @Test fun expandedRailHasNoSubmenuDividerByDefault() { assertEquals(0, railDividerCount("")) }

    @Test fun drawerSubmenuBecomesASeparatorAndASubheaderWithTheMaterialInset() {
        val x = drawerSubheaderX("")
        // 12dp column padding + the 28dp Material3 subheader inset (density 1).
        assertEquals(40f, x, 1f)
    }

    @Test fun drawerSubheaderInsetStartMovesTheSubheaderTitle() {
        val x = drawerSubheaderX(""","subheaderInsetStart":"60dp"""")
        assertEquals(72f, x, 1f)
    }

    @Test fun actionViewExpandsAndTheCollapseButtonCarriesItsIconAndDescription() {
        val clicks = mutableListOf<String>()
        bar(""""title":"Inbox","menuItems":"Search,Share","actionViewItems":"Search","collapseIcon":"@drawable/morpho_test_square","collapseContentDescription":"Close search"""", clicks)
        rule.onNodeWithText("Inbox").assertExists()
        rule.onNodeWithTag("appbar-item-Search").performClick()
        rule.onNodeWithTag("appbar-actionview").assertExists()
        rule.onNodeWithText("Inbox").assertDoesNotExist()
        rule.onNodeWithContentDescription("Close search").assertExists()
        rule.onNodeWithTag("appbar-collapse", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Inbox").assertExists()
        assertEquals(listOf("menu:Search:expand", "menu:Search:collapse"), clicks)
    }

    @Test fun navigationIconShowsWithItsDescription() {
        bar(""""title":"Inbox","navigationIcon":"@drawable/morpho_test_square","navigationContentDescription":"Back"""", mutableListOf())
        rule.onNodeWithContentDescription("Back").assertExists()
    }

    @Test fun actionViewAttrsAreMapped() {
        val spec = NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"MaterialToolbar","attributes":{"collapseIcon":"@drawable/x","collapseContentDescription":"c","actionViewItems":"A, B","navigationIconTint":"#112233"}}}""".byteInputStream()))
        val bar = (spec as? NativeSpec.AppBar) ?: error("not an app bar: $spec")
        assertEquals("@drawable/x", bar.collapseIcon)
        assertEquals("c", bar.collapseContentDescription)
        assertEquals(listOf("A", "B"), bar.actionViewItems)
        assertEquals("#112233", bar.navigationTint)
    }
}
