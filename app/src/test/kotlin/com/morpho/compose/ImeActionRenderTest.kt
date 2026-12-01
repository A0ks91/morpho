package com.morpho.compose

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.input.ImeAction
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeSpec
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
}
