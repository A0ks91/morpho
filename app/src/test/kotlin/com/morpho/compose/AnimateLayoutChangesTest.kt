package com.morpho.compose

import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.ComposeTypes
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * `android:animateLayoutChanges` on a container animates its own size when a child changes
 * (Android's LayoutTransition.CHANGING). A registered "GrowBox" child snaps from 20dp to 60dp
 * tall 500ms into composition, driven by the paused test clock, so the container's reported
 * height can be sampled mid-animation. (A state-driven spec swap is not usable here: under a
 * paused test clock recomposition does not run in this environment.)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnimateLayoutChangesTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun json(anim: Boolean) =
        "{\"version\":1,\"root\":{\"type\":\"LinearLayout\"" +
            (if (anim) ",\"attributes\":{\"animateLayoutChanges\":\"true\"}" else "") +
            ",\"layoutParams\":{\"width\":\"match_parent\",\"height\":\"wrap_content\"}" +
            ",\"children\":[{\"type\":\"GrowBox\"}]}}"

    private fun registerGrowBox() {
        ComposeTypes.register("GrowBox") { _, _, _, _ ->
            val h = remember { Animatable(20f) }
            LaunchedEffect(Unit) {
                delay(500)
                h.snapTo(60f)
            }
            Spacer(Modifier.width(10.dp).height(h.value.dp))
        }
    }

    /** Start height, height 150ms after the child snaps, final height. */
    private fun runCase(anim: Boolean): Triple<Int, Int, Int> {
        rule.mainClock.autoAdvance = false
        registerGrowBox()
        var height by mutableIntStateOf(0)
        val d = rule.activity.resources.displayMetrics.density
        val node = MoshiStreamingParser().parse(json(anim).byteInputStream())
        rule.setContent { MorphoNative(NativeMapper.map(node), Modifier.onSizeChanged { height = it.height }) {} }
        rule.waitForIdle()
        val start = height
        assertEquals((20 * d).toInt(), start)
        rule.mainClock.advanceTimeBy(650)
        rule.waitForIdle()
        val mid = height
        rule.mainClock.advanceTimeBy(5000)
        rule.waitForIdle()
        return Triple(start, mid, height)
    }

    @Test fun animateLayoutChangesAnimatesTheContainerSize() {
        val (start, mid, end) = runCase(anim = true)
        val target = (60 * rule.activity.resources.displayMetrics.density).toInt()
        assertTrue("mid-animation height between $start and $target, was $mid", mid in (start + 1) until target)
        assertEquals("settles at the new size", target, end)
    }

    @Test fun withoutTheFlagTheSizeSnaps() {
        val (_, mid, end) = runCase(anim = false)
        val target = (60 * rule.activity.resources.displayMetrics.density).toInt()
        assertEquals("no flag: the size snaps with the child", target, mid)
        assertEquals(target, end)
    }
}
