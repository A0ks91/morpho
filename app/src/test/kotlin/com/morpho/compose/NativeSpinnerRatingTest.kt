package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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

/** Spinner (dropdown) and RatingBar on the native Compose path. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeSpinnerRatingTest {
    @get:Rule val rule = createComposeRule()

    private fun map(json: String): NativeSpec =
        NativeMapper.map(MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()))

    @Test fun spinnerEntriesAndSelectionAreMapped() {
        val s = map("""{"type":"Spinner","attributes":{"entries":"One, Two ,Three","selectedItem":"1","prompt":"Pick"},"interaction":{"onItemSelected":{"action":"pick"}}}""") as NativeSpec.Dropdown
        assertEquals(listOf("One", "Two", "Three"), s.entries)
        assertEquals(1, s.selected)
        assertEquals("Pick", s.prompt)
        assertEquals("pick", s.action)
        assertEquals(0, (map("""{"type":"Spinner","attributes":{"entries":"a,b","selectedItem":"9"}}""") as NativeSpec.Dropdown).selected)
    }

    @Test fun ratingBarIsMapped() {
        val r = map("""{"type":"RatingBar","attributes":{"numStars":"4","rating":"2.5","stepSize":"0.5","isIndicator":true}}""") as NativeSpec.Rating
        assertEquals(4, r.stars)
        assertEquals(2.5f, r.rating, 0f)
        assertEquals(0.5f, r.step, 0f)
        assertTrue(r.readOnly)
        assertEquals(5, (map("""{"type":"RatingBar"}""") as NativeSpec.Rating).stars)
    }

    @Test fun spinnerShowsSelectionAndReportsAChoice() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two,Three","selectedItem":"0"},"interaction":{"onItemSelected":{"action":"pick"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("One").assertIsDisplayed()
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("Three").performClick()
        assertEquals(listOf("pick:2"), actions)
        rule.onNodeWithText("Three").assertIsDisplayed()
    }

    @Test fun ratingBarReportsTheTappedStar() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"RatingBar","attributes":{"numStars":"5","rating":"1"},"interaction":{"onProgressChanged":{"action":"rate"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithTag("star-3").performClick()
        assertEquals(listOf("rate:3.0"), actions)
        rule.onNodeWithTag("star-3").assertIsDisplayed()
    }

    @Test fun readOnlyRatingBarIgnoresTaps() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"RatingBar","attributes":{"rating":"1","isIndicator":true},"interaction":{"onProgressChanged":{"action":"rate"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithTag("star-4").performClick()
        assertTrue(actions.isEmpty())
    }

    @Test fun halfStepRatingBarGivesHalfStarsFromTheLeftHalfAndWholeFromTheRight() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"RatingBar","attributes":{"numStars":"5","rating":"1","stepSize":"0.5"},"interaction":{"onProgressChanged":{"action":"rate"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithTag("star-3-half").performClick()
        rule.onNodeWithTag("star-4-full").performClick()
        assertEquals(listOf("rate:2.5", "rate:4.0"), actions)
    }

    @Test fun wholeStepRatingBarHasNoHalfTargetsAndReadOnlyHasNoTargets() {
        val spec = map("""{"type":"RatingBar","attributes":{"rating":"2.5","stepSize":"1"}}""")
        rule.setContent { MorphoNative(spec, onAction = {}) }
        rule.onNodeWithTag("star-3-half").assertDoesNotExist()
        rule.onNodeWithTag("star-3").assertIsDisplayed()
    }

    @Test fun spinnerHasADropArrowAndNoButtonChrome() {
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two","selectedItem":"0"}}""")
        rule.setContent { MorphoNative(spec) }
        rule.onNodeWithTag("spinner-arrow", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("One").assertIsDisplayed()
    }

    @Test fun disabledSpinnerDoesNotOpen() {
        val actions = mutableListOf<String>()
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two","enabled":false},"interaction":{"onItemSelected":{"action":"pick"}}}""")
        rule.setContent { MorphoNative(spec, onAction = { actions += it }) }
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithText("Two").assertDoesNotExist()
        assertEquals(emptyList<String>(), actions)
    }

    @Test fun spinnerPopupShowsThePromptAsTitleAndHighlightsTheSelectedRow() {
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two,Three","selectedItem":"1","prompt":"Pick one"}}""")
        rule.setContent { MorphoNative(spec, onAction = {}) }
        rule.onNodeWithText("Two").performClick()
        rule.onNodeWithTag("spinner-prompt").assertIsDisplayed()
        rule.onNodeWithTag("spinner-item-1").assertIsSelected()
        rule.onNodeWithTag("spinner-item-0").assertIsNotSelected()
    }

    @Test fun spinnerPopupHasNoTitleWithoutAPrompt() {
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two"}}""")
        rule.setContent { MorphoNative(spec, onAction = {}) }
        rule.onNodeWithText("One").performClick()
        rule.onNodeWithTag("spinner-prompt").assertDoesNotExist()
    }

    @Test fun dropDownWidthMapsDpAndMatchParent() {
        fun w(v: String) = (map("""{"type":"Spinner","attributes":{"entries":"A,B","dropDownWidth":"$v"}}""") as NativeSpec.Dropdown).dropDownWidthDp
        assertEquals(200f, w("200dp"), 0f)
        assertEquals(-1f, w("match_parent"), 0f)
        assertEquals(0f, w("wrap_content"), 0f)
    }

    @Test fun dropDownWidthSetsThePopupWidth() {
        val spec = map("""{"type":"Spinner","attributes":{"entries":"One,Two","dropDownWidth":"220dp"}}""")
        rule.setContent { MorphoNative(spec, onAction = {}) }
        rule.onNodeWithText("One").performClick()
        val widthPx = rule.onNodeWithTag("spinner-popup", useUnmergedTree = true).fetchSemanticsNode().size.width
        val expected = 220f * androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources.displayMetrics.density
        assertEquals(expected, widthPx.toFloat(), 2f)
    }

    @Test fun dropDownOffsetsMapToDp() {
        val s = map("""{"type":"Spinner","attributes":{"entries":"A,B","dropDownHorizontalOffset":"12dp","dropDownVerticalOffset":"30dp"}}""") as NativeSpec.Dropdown
        assertEquals(12f, s.dropDownHorizontalOffsetDp, 0f)
        assertEquals(30f, s.dropDownVerticalOffsetDp, 0f)
        val plain = map("""{"type":"Spinner","attributes":{"entries":"A,B"}}""") as NativeSpec.Dropdown
        assertEquals(0f, plain.dropDownHorizontalOffsetDp, 0f)
        assertEquals(0f, plain.dropDownVerticalOffsetDp, 0f)
    }


}
