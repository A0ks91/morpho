package com.morpho.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayoutAnimationPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private val rowJson = """{"type":"LinearLayout","attributes":{"orientation":"horizontal","layoutAnimation":"@anim/morpho_test_fall_down"},"layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[
        {"type":"TextView","attributes":{"text":"A","textColor":"#000000"},"layoutParams":{"width":"30dp","height":"40dp"}},
        {"type":"TextView","attributes":{"text":"B","textColor":"#000000"},"layoutParams":{"width":"30dp","height":"40dp"}},
        {"type":"TextView","attributes":{"text":"C","textColor":"#000000"},"layoutParams":{"width":"30dp","height":"40dp"}}]}"""

    /**
     * Non-white pixel counts in the three 30dp-wide bands, split at the 40dp line: the animation
     * starts each child 100%p (one row height) lower, so "above" fills as a child slides in.
     * The threshold counts half-faded text too; exact alphas are frame-timing sensitive, positions are not.
     */
    private fun pixelsPerBand(): Pair<List<Int>, List<Int>> {
        val v = rule.activity.window.decorView
        val bm = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bm))
        val d = rule.activity.resources.displayMetrics.density
        val above = MutableList(3) { 0 }
        val below = MutableList(3) { 0 }
        val split = (40 * d).toInt()
        for (x in 0 until (90 * d).toInt().coerceAtMost(bm.width)) {
            for (y in 0 until (80 * d).toInt().coerceAtMost(bm.height)) {
                val c = bm.getPixel(x, y)
                if (android.graphics.Color.red(c) < 200 && android.graphics.Color.green(c) < 200 && android.graphics.Color.blue(c) < 200) {
                    (if (y < split) above else below)[(x / (30 * d).toInt()).coerceIn(0, 2)]++
                }
            }
        }
        return above to below
    }

    @Test fun layoutAnimationStaggersChildrenInControllerOrder() {
        rule.mainClock.autoAdvance = false
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$rowJson}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        // The controller plays fade+slide over 120ms per child, delay 1.0: B starts at 120ms, C at 240ms.
        pixelsPerBand().let { (a, b) -> assertTrue("nothing visible before the clock advances: $a/$b", a == listOf(0, 0, 0) && b == listOf(0, 0, 0)) }
        rule.mainClock.advanceTimeBy(60)
        rule.waitForIdle()
        pixelsPerBand().let { (a, _) -> assertTrue("only the first child has slid into place: $a", a[0] > 0 && a[1] == 0 && a[2] == 0) }
        rule.mainClock.advanceTimeBy(120)
        rule.waitForIdle()
        pixelsPerBand().let { (a, _) -> assertTrue("first settled, second mid-slide, third waiting: $a", a[0] > 0 && a[1] > 0 && a[2] == 0) }
        rule.mainClock.advanceTimeBy(1000)
        rule.waitForIdle()
        pixelsPerBand().let { (a, b) -> assertTrue("all children settled in their slots: $a/$b", a[0] > 0 && a[1] > 0 && a[2] > 0 && b == listOf(0, 0, 0)) }
    }

    @Test fun noLayoutAnimationDrawsEverythingAtOnce() {
        rule.mainClock.autoAdvance = false
        val json = rowJson.replace(""","layoutAnimation":"@anim/morpho_test_fall_down"""", "")
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        pixelsPerBand().let { (a, _) -> assertTrue("no animation, all drawn immediately: $a", a[0] > 0 && a[1] > 0 && a[2] > 0) }
    }
}
