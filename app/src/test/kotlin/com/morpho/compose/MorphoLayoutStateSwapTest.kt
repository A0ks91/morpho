package com.morpho.compose

import android.os.Looper
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/**
 * Full review #3: MorphoLayout(state) must show the CURRENT Ready view.
 * AndroidView's factory runs once per position, so without keying on the
 * view, a state swap Ready(A) -> Ready(B) kept drawing A. Regression test
 * drives a real ComposeView under Robolectric.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MorphoLayoutStateSwapTest {

    @Test fun readyStateSwapShowsTheNewView() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val composeView = ComposeView(activity)
        activity.setContentView(composeView)
        val viewA = FrameLayout(activity)
        val viewB = FrameLayout(activity)
        var state by mutableStateOf<MorphoLayoutState>(MorphoLayoutState.Ready(viewA))
        composeView.setContent { MorphoLayout(state) }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNotNull("first view should be attached", viewA.parent)

        state = MorphoLayoutState.Ready(viewB)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertNull("old view should be detached after the swap", viewA.parent)
        assertNotNull("new view should be attached after the swap", viewB.parent)
    }
}
