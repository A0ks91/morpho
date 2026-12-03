package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** RadioGroup, ChipGroup and SearchView on the native Compose path. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeGroupsSearchTest {
    @get:Rule val rule = createComposeRule()

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    private val radios = """{"type":"RadioGroup","attributes":{"orientation":"horizontal"},"interaction":{"onCheckedChanged":{"action":"pick"}},"children":[
        {"type":"RadioButton","attributes":{"text":"Red","checked":true}},{"type":"RadioButton","attributes":{"text":"Blue"}}]}"""

    private val chips = """{"type":"ChipGroup","attributes":{"singleSelection":true},"interaction":{"onCheckedChanged":{"action":"tag"}},"children":[
        {"type":"Chip","attributes":{"text":"One","checked":true}},{"type":"Chip","attributes":{"text":"Two"}}]}"""

    @Test fun radioGroupIsMappedWithTheCheckedChild() {
        val g = map(radios) as NativeSpec.RadioGroup
        assertEquals(listOf("Red", "Blue"), g.options.map { it.text })
        assertEquals(0, g.checked)
        assertEquals(false, g.vertical)
        assertEquals("pick", g.action)
        assertEquals(-1, (map("""{"type":"RadioGroup","children":[{"type":"RadioButton","attributes":{"text":"A"}}]}""") as NativeSpec.RadioGroup).checked)
    }

    @Test fun chipGroupAndSearchViewAreMapped() {
        val g = map(chips) as NativeSpec.ChipGroup
        assertEquals(listOf("One", "Two"), g.labels)
        assertEquals(setOf(0), g.checked)
        assertTrue(g.singleSelection)
        assertEquals("tag", g.action)
        val s = map("""{"type":"SearchView","attributes":{"query":"abc","queryHint":"Find"},"interaction":{"onTextChanged":{"action":"q"}}}""") as NativeSpec.TextField
        assertEquals("abc", s.text)
        assertEquals("Find", s.hint)
        assertTrue(s.singleLine)
        assertEquals("q", s.action)
        assertEquals(false, s.autoShowKeyboard)
        assertTrue((map("""{"type":"SearchView","attributes":{"autoShowKeyboard":true},"children":[]}""") as NativeSpec.TextField).autoShowKeyboard)
    }

    @Test fun searchBarInAnAppBarLayoutGetsScrollFlagsByDefault() {
        // SearchBar.setOrClearDefaultScrollFlags: a direct AppBarLayout child gets scroll|enterAlways|snap|snapMargins
        // unless defaultScrollFlagsEnabled=false; the Morpho equivalent is scrollOut on the mapped search field.
        fun scrollOutOf(json: String): Boolean {
            val bar = ((map(json) as NativeSpec.Column).children[0] as NativeSpec.Styled).child as NativeSpec.TextField
            return bar.scrollOut
        }
        assertTrue(scrollOutOf("""{"type":"AppBarLayout","children":[{"type":"SearchBar","attributes":{"queryHint":"x"},"layoutParams":{"width":"match_parent","height":"48dp"}}]}"""))
        assertFalse(scrollOutOf("""{"type":"AppBarLayout","children":[{"type":"SearchBar","attributes":{"queryHint":"x","defaultScrollFlagsEnabled":"false"},"layoutParams":{"width":"match_parent","height":"48dp"}}]}"""))
    }

    @Test fun searchBarParsesOnLoadAnimationFadeInEnabledForFidelity() {
        // The vendor flag only animates the optional centre view of a manually started on-load animation, which a
        // Morpho search bar has no counterpart for; the value is parsed and kept, and defaults to enabled.
        assertTrue((map("""{"type":"SearchBar","attributes":{"queryHint":"x"}}""") as NativeSpec.TextField).loadFadeInEnabled)
        assertFalse((map("""{"type":"SearchBar","attributes":{"queryHint":"x","onLoadAnimationFadeInEnabled":"false"}}""") as NativeSpec.TextField).loadFadeInEnabled)
    }

    @Test fun searchViewParsesOverlayOnlyFlagsForFidelity() {
        val d = map("""{"type":"SearchView","attributes":{"queryHint":"x"}}""") as NativeSpec.TextField
        assertTrue(d.animatedNavigationIcon && d.menuItemsAnimated && d.statusBarSpacerEnabled && d.useWindowInsetsController)
        val o = map("""{"type":"SearchView","attributes":{"queryHint":"x","animatedNavigationIcon":"false","menuItemsAnimated":"false","statusBarSpacerEnabled":"false","useWindowInsetsController":"false"}}""") as NativeSpec.TextField
        assertFalse(o.animatedNavigationIcon || o.menuItemsAnimated || o.statusBarSpacerEnabled || o.useWindowInsetsController)
    }

    private val search = """{"type":"SearchView","attributes":{"query":"abc","queryHint":"Find"},"interaction":{"onTextChanged":{"action":"q"}}}"""
    private val pw = """{"type":"TextInputLayout","attributes":{"hint":"Password","endIconMode":"password_toggle"},"children":[{"type":"TextInputEditText","attributes":{"text":"secret","inputType":"textPassword"},"interaction":{"onTextChanged":{"action":"pw"}}}]}"""

    @Test fun searchViewShowsSearchIconAndClearButtonThatEmptiesTheQuery() {
        val actions = mutableListOf<String>()
        rule.setContent { MorphoNative(map(search), onAction = { actions += it }) }
        rule.onNodeWithTag("search-icon", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("search-clear", useUnmergedTree = true).assertExists().performClick()
        assertEquals(listOf("q:"), actions)
        rule.onNodeWithTag("search-clear", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun autoShowKeyboardFocusesTheSearchFieldOnlyWhenSet() {
        // Vendor SearchView: the keyboard opens when the view shows (keyboard display itself is device-side);
        // here the field's focus is the testable part.
        rule.setContent {
            androidx.compose.foundation.layout.Column {
                MorphoNative(map("""{"type":"SearchView","attributes":{"autoShowKeyboard":true},"interaction":{"onTextChanged":{"action":"a"}}}"""), onAction = {})
                MorphoNative(map(search), onAction = {})
            }
        }
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0].assertIsFocused()
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[1].assertIsNotFocused()
    }

    private fun shown(): String =
        rule.onNode(androidx.compose.ui.test.hasSetTextAction())
            .fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text

    @Test fun passwordToggleMapsAndRevealsTheText() {
        val s = map(pw) as NativeSpec.TextField
        assertTrue(s.passwordToggle)
        assertTrue(s.password)
        rule.setContent { MorphoNative(s, onAction = { }) }
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022", shown())
        rule.onNodeWithTag("password-toggle", useUnmergedTree = true).performClick()
        assertEquals("secret", shown())
        rule.onNodeWithTag("password-toggle", useUnmergedTree = true).performClick()
        assertEquals("\u2022\u2022\u2022\u2022\u2022\u2022", shown())
    }

    @Test fun radioGroupKeepsExactlyOneSelectedAndReportsIt() {
        val actions = mutableListOf<String>()
        rule.setContent { MorphoNative(map(radios), onAction = { actions += it }) }
        rule.onNodeWithText("Red").assertIsDisplayed()
        rule.onNodeWithText("Blue").performClick()
        assertEquals(listOf("pick:1"), actions)
        rule.onNodeWithText("Blue").assertIsSelected()
        rule.onNodeWithText("Red").assertIsNotSelected()
    }

    @Test fun singleSelectionChipsSwitchAndReport() {
        val actions = mutableListOf<String>()
        rule.setContent { MorphoNative(map(chips), onAction = { actions += it }) }
        rule.onNodeWithText("One").assertIsSelected()
        rule.onNodeWithText("Two").performClick()
        rule.onNodeWithText("Two").assertIsSelected()
        rule.onNodeWithText("One").assertIsNotSelected()
        assertEquals(listOf("tag:1"), actions)
    }

    @Test fun multiSelectionChipsToggleIndependently() {
        val actions = mutableListOf<String>()
        val spec = map(chips.replace("\"singleSelection\":true", "\"singleSelection\":false"))
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("Two").performClick()
        rule.onNodeWithText("One").assertIsSelected()
        rule.onNodeWithText("Two").assertIsSelected()
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("One").assertIsNotSelected()
        assertEquals(listOf("tag:1:true", "tag:0:false"), actions)
    }

    @Test fun manyChipsWrapOntoSeveralLinesInANarrowContainer() {
        val kids = (1..6).joinToString(",") { """{"type":"Chip","attributes":{"text":"Chip number $it"}}""" }
        val spec = map("""{"type":"ChipGroup","children":[$kids]}""")
        rule.setContent {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(220.dp)) { MorphoNative(spec) }
        }
        val tops = (1..6).map { rule.onNodeWithText("Chip number $it").fetchSemanticsNode().boundsInRoot.top }
        assertTrue("chips should use more than one line: $tops", tops.distinct().size > 1)
        val rights = (1..6).map { rule.onNodeWithText("Chip number $it").fetchSemanticsNode().boundsInRoot.right }
        assertTrue("no chip may overflow the container", rights.all { it <= rule.density.run { 220.dp.toPx() } + 1f })
    }

    private fun roleOf(text: String) =
        rule.onNodeWithText(text).fetchSemanticsNode().let { n ->
            var cur: androidx.compose.ui.semantics.SemanticsNode? = n
            var role: androidx.compose.ui.semantics.Role? = null
            while (cur != null && role == null) {
                role = (if (androidx.compose.ui.semantics.SemanticsProperties.Role in cur.config) cur.config[androidx.compose.ui.semantics.SemanticsProperties.Role] else null)
                cur = cur.parent
            }
            role
        }

    @Test fun singleSelectionChipsAreRadioButtons() {
        rule.setContent { MorphoNative(map(chips)) }
        assertEquals(androidx.compose.ui.semantics.Role.RadioButton, roleOf("One"))
    }

    @Test fun multiSelectionChipsAreCheckboxes() {
        val multi = map(chips.replace("\"singleSelection\":true", "\"singleSelection\":false"))
        rule.setContent { MorphoNative(multi) }
        assertEquals(androidx.compose.ui.semantics.Role.Checkbox, roleOf("One"))
    }
}
