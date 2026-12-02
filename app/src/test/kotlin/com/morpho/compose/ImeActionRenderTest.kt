package com.morpho.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.text.input.ImeAction
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ImeActionRenderTest {
    @get:Rule val rule = createComposeRule()

    @Test fun theFieldGetsTheRequestedActionKey() {
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "", hint = "q", imeAction = "search", singleLine = true), androidx.compose.ui.Modifier, onAction = {})
        }
        val node = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(SemanticsProperties.ImeAction)).fetchSemanticsNodes().first()
        assertEquals(ImeAction.Search, node.config[SemanticsProperties.ImeAction])
    }

    @Test fun aReadOnlyFieldCannotBeEdited() {
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "fixed", hint = "q", readOnly = true), androidx.compose.ui.Modifier, onAction = {})
        }
        val editable = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetText)).fetchSemanticsNodes()
        assertEquals(0, editable.size)
    }

    @Test fun anEditableFieldCanBeEdited() {
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "x", hint = "q"), androidx.compose.ui.Modifier, onAction = {})
        }
        val editable = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.SetText)).fetchSemanticsNodes()
        assertEquals(1, editable.size)
    }

    @Test fun theImeActionRunsOnEditorActionWithTheAndroidId() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "x", hint = "q", imeAction = "search", singleLine = true, editorAction = "ime"), androidx.compose.ui.Modifier, onAction = { seen += it })
        }
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("ime:3"), seen)
    }

    @Test fun aDoneKeyReportsSix() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "x", hint = "q", imeAction = "done", singleLine = true, editorAction = "ime"), androidx.compose.ui.Modifier, onAction = { seen += it })
        }
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("ime:6"), seen)
    }

    @Test fun aFieldWithoutOnEditorActionStaysQuiet() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(NativeSpec.TextField(text = "x", hint = "q", imeAction = "done", singleLine = true), androidx.compose.ui.Modifier, onAction = { seen += it })
        }
        rule.onNode(hasSetTextAction()).performImeAction()
        assertEquals(emptyList<String>(), seen)
    }

    @Test fun theMapperReadsOnEditorAction() {
        val s = map("""{"type":"EditText","attributes":{"text":"x","imeOptions":"actionGo"},"interaction":{"onEditorAction":{"action":"ime"}}}""") as NativeSpec.TextField
        assertEquals("ime", s.editorAction)
        assertEquals("go", s.imeAction)
    }

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))
}
