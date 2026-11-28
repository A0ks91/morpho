package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createComposeRule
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
}
