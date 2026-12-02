package com.morpho.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.getBoundsInRoot
import com.morpho.compose.nativeui.NativeSpec
import com.morpho.compose.nativeui.MorphoNative
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PickerRenderTest {
    @get:Rule val rule = createComposeRule()

    @Test fun numberWheelReportsTheSettledValue() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(NativeSpec.Picker(NativeSpec.PickerKind.NUMBER, value = 3, min = 1, max = 9, action = "n"), androidx.compose.ui.Modifier, onAction = { seen += it })
        }
        rule.onNodeWithTag("number-wheel").assertIsDisplayed()
        rule.onNodeWithTag("number-wheel").performScrollToIndex(6)
        rule.waitForIdle()
        assertTrue(seen.toString(), seen.contains("n:7"))
    }

    private fun weekdayOrder(firstDay: Int): List<String> {
        rule.setContent {
            MorphoNative(NativeSpec.Picker(NativeSpec.PickerKind.DATE, dateMillis = 1767312000000L, firstDayOfWeek = firstDay), androidx.compose.ui.Modifier, onAction = { })
        }
        val names = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
        return names
            .mapNotNull { n ->
                val nodes = rule.onAllNodesWithContentDescription(n).fetchSemanticsNodes()
                nodes.firstOrNull()?.let { n to it.boundsInRoot.left }
            }.sortedBy { it.second }
            .map { it.first }
    }

    @Test fun datePickerStartsTheWeekOnTheRequestedDay() {
        assertEquals("Monday", weekdayOrder(2).first())
    }
}

@RunWith(RobolectricTestRunner::class)
class SheetRenderTest {
    @get:Rule val rule = createComposeRule()

    private fun sheet(state: String, modal: Boolean = false, edge: NativeSpec.SheetEdge = NativeSpec.SheetEdge.BOTTOM, seen: MutableList<String> = mutableListOf()) {
        rule.setContent {
            MorphoNative(
                NativeSpec.Sheet(edge, listOf(NativeSpec.Text("inside sheet")), state = state, modal = modal, action = "s"),
                androidx.compose.ui.Modifier,
                onAction = { seen += it },
            )
        }
    }

    @Test fun handleDragCollapsesAndExpandsAndReports() {
        val seen = mutableListOf<String>()
        sheet("expanded", seen = seen)
        rule.onNodeWithText("inside sheet").assertIsDisplayed()
        rule.onNodeWithTag("sheet-handle").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(0f, 40f)); moveBy(androidx.compose.ui.geometry.Offset(0f, 80f)); up() }
        rule.waitForIdle()
        assertTrue(seen.toString(), seen == listOf("s:collapsed"))
        rule.onNodeWithTag("sheet-handle").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(0f, -40f)); moveBy(androidx.compose.ui.geometry.Offset(0f, -80f)); up() }
        rule.waitForIdle()
        assertEquals(listOf("s:collapsed", "s:expanded"), seen)
    }

    @Test fun tapOnTheHandleToggles() {
        val seen = mutableListOf<String>()
        sheet("collapsed", seen = seen)
        rule.onNodeWithTag("sheet-handle").performClick()
        rule.waitForIdle()
        assertEquals(listOf("s:expanded"), seen)
    }

    @Test fun hiddenSheetDrawsNothing() {
        sheet("hidden")
        rule.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test fun modalBottomSheetShowsItsContent() {
        sheet("expanded", modal = true)
        rule.onNodeWithText("inside sheet").assertIsDisplayed()
    }

    @Test fun modalSideSheetShowsItsContent() {
        sheet("expanded", modal = true, edge = NativeSpec.SheetEdge.SIDE)
        rule.onNodeWithText("inside sheet").assertIsDisplayed()
    }

    private fun dragHandle(dx: Float, dy: Float) {
        rule.onNodeWithTag("sheet-handle").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(dx / 2, dy / 2)); moveBy(androidx.compose.ui.geometry.Offset(dx / 2, dy / 2)); up() }
        rule.waitForIdle()
    }

    @Test fun hideableSheetHidesOnADownDragFromCollapsed() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(
                NativeSpec.Sheet(NativeSpec.SheetEdge.BOTTOM, listOf(NativeSpec.Text("inside sheet")), state = "collapsed", hideable = true, action = "s"),
                androidx.compose.ui.Modifier,
                onAction = { seen += it },
            )
        }
        dragHandle(0f, 120f)
        assertEquals(listOf("s:hidden"), seen)
        rule.onNodeWithTag("sheet").assertDoesNotExist()
    }

    @Test fun aStandardSheetNeverHidesByDefault() {
        val seen = mutableListOf<String>()
        sheet("collapsed", seen = seen)
        dragHandle(0f, 120f)
        assertEquals(emptyList<String>(), seen)
        rule.onNodeWithTag("sheet").assertIsDisplayed()
    }

    @Test fun sideSheetHideFrictionSlowsTheHideDrag() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(
                NativeSpec.Sheet(NativeSpec.SheetEdge.SIDE, listOf(NativeSpec.Text("inside sheet")), state = "expanded", hideFriction = 0.1f, action = "s"),
                androidx.compose.ui.Modifier,
                onAction = { seen += it },
            )
        }
        dragHandle(100f, 0f)
        assertEquals(emptyList<String>(), seen)
        rule.onNodeWithText("inside sheet").assertIsDisplayed()
    }

    @Test fun sideSheetWithoutFrictionCollapsesOnTheSameDrag() {
        val seen = mutableListOf<String>()
        rule.setContent {
            MorphoNative(
                NativeSpec.Sheet(NativeSpec.SheetEdge.SIDE, listOf(NativeSpec.Text("inside sheet")), state = "expanded", hideFriction = 1f, action = "s"),
                androidx.compose.ui.Modifier,
                onAction = { seen += it },
            )
        }
        dragHandle(100f, 0f)
        assertEquals(listOf("s:collapsed"), seen)
    }
}
