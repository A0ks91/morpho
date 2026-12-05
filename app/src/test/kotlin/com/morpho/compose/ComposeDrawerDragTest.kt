package com.morpho.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeSpec
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A drawer drag: the pane follows the finger from a plain state the drag callback writes itself, and only the
 * release animates. The pane is 200dp wide on a density-1 screen, so a drag in pixels is a fraction of it.
 */
@RunWith(RobolectricTestRunner::class)
class ComposeDrawerDragTest {
    @get:Rule val rule = createComposeRule()

    private fun drawer(lockMode: String = "unlocked") =
        NativeSpec.Drawer(
            content = listOf(NativeSpec.Text(text = "content")),
            panes = listOf(NativeSpec.DrawerPane(spec = NativeSpec.Text(text = "pane"), end = false, widthDp = 200f)),
            lockMode = lockMode,
        )

    private fun show(spec: NativeSpec.Drawer) {
        rule.setContent { Box(Modifier.size(400.dp)) { MorphoNative(spec, Modifier) {} } }
        rule.waitForIdle()
    }

    /** Holds the closed drawer's edge strip and drags it [pixels] to the right, finger still down. */
    private fun dragEdgeOpen(pixels: Float) {
        rule.onNodeWithTag("drawer-edge-0").performTouchInput {
            down(center)
            moveBy(Offset(30f, 0f), delayMillis = 250)
            moveBy(Offset(pixels - 30f, 0f), delayMillis = 250)
        }
        rule.waitForIdle()
    }

    private fun paneLeft(): Float = rule.onNodeWithText("pane").getBoundsInRoot().left.value

    @Test fun thePaneFollowsTheFingerWhileTheDragIsStillHeld() {
        show(drawer())
        rule.onNodeWithTag("drawer-scrim-0").assertDoesNotExist()
        dragEdgeOpen(100f)
        // No release and no settle: the drag callback itself has already moved the pane out.
        rule.onNodeWithTag("drawer-scrim-0").assertExists()
        val x = paneLeft()
        assertTrue("the pane is partway out: $x", x > -200f && x < -20f)
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { up() }
    }

    @Test fun releasingPastTheHalfwayPointSettlesTheDrawerOpen() {
        show(drawer())
        dragEdgeOpen(180f)
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-scrim-0").assertExists()
        val x = paneLeft()
        assertTrue("the pane settled fully out at the start edge: $x", x > -1f)
    }

    @Test fun aTapOnTheScrimClosesTheOpenDrawer() {
        show(drawer())
        dragEdgeOpen(180f)
        rule.onNodeWithTag("drawer-edge-0").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onNodeWithTag("drawer-scrim-0").performTouchInput { click(androidx.compose.ui.geometry.Offset(280f, 200f)) }
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        // A shut drawer draws no scrim and no pane, and its edge strip is grabbable again.
        rule.onNodeWithTag("drawer-scrim-0").assertDoesNotExist()
        rule.onNodeWithTag("drawer-edge-0").assertExists()
    }

    @Test fun aLockedDrawerHasNoEdgeToDrag() {
        show(drawer("locked_closed"))
        rule.onNodeWithTag("drawer-edge-0").assertDoesNotExist()
        rule.onNodeWithTag("drawer-scrim-0").assertDoesNotExist()
    }
}
