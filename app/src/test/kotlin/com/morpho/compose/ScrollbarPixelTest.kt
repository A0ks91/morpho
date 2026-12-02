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
class ScrollbarPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun scrollJson(attrs: String) = """{"type":"ScrollView","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"100dp"},"children":[
        {"type":"TextView","attributes":{"text":"tall","textColor":"#000000"},"layoutParams":{"width":"match_parent","height":"400dp"}}]}"""

    /** Non-white pixels in the 4dp-wide strip at the right edge of the 200dp-wide, 100dp-tall scroller. */
    private fun thumbPixels(): Int {
        val v = rule.activity.window.decorView
        val bm = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bm))
        val d = rule.activity.resources.displayMetrics.density
        var n = 0
        for (x in ((196 * d).toInt()).coerceAtLeast(0) until ((200 * d).toInt()).coerceAtMost(bm.width)) {
            for (y in 0 until (100 * d).toInt().coerceAtMost(bm.height)) {
                val c = bm.getPixel(x, y)
                if (android.graphics.Color.red(c) < 200 && android.graphics.Color.green(c) < 200 && android.graphics.Color.blue(c) < 200) n++
            }
        }
        return n
    }

    @Test fun scrollbarFlashesThenFadesOut() {
        rule.mainClock.autoAdvance = false
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${scrollJson("")}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp, 100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        assertTrue("thumb flashes when the scroller attaches", thumbPixels() > 0)
        // Past the 300ms default delay plus the 250ms default fade, the thumb is gone.
        rule.mainClock.advanceTimeBy(700)
        rule.waitForIdle()
        assertTrue("thumb faded after the delay", thumbPixels() == 0)
    }

    private fun listJson(attrs: String) = """{"type":"RecyclerView","id":"feed","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"100dp"},"children":[
        {"type":"TextView","attributes":{"text":"@{item.t}"},"layoutParams":{"width":"match_parent","height":"40dp"}}]}"""

    private fun listThumbPixels(attrs: String): Int {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${listJson(attrs)}}""".byteInputStream())
        val rows = (1..12).map { mapOf<String, Any?>("t" to "row $it") }
        rule.setContent { Box(Modifier.size(200.dp, 100.dp)) { MorphoNative(NativeMapper.map(node), Modifier, lists = mapOf("feed" to rows)) {} } }
        rule.waitForIdle()
        return thumbPixels()
    }

    @Test fun fastScrollDrawsItsThumbEvenWithNoScrollbars() {
        rule.mainClock.autoAdvance = false
        assertTrue("fast scroll thumb shows", listThumbPixels(""""fastScrollEnabled":"true","scrollbars":"none"""") > 0)
        rule.mainClock.advanceTimeBy(700)
        rule.waitForIdle()
        assertTrue("fast scroll thumb faded", thumbPixels() == 0)
    }

    @Test fun withoutFastScrollTheListDrawsNoThumb() {
        rule.mainClock.autoAdvance = false
        assertTrue("no fast scroll thumb", listThumbPixels(""""scrollbars":"none"""") == 0)
    }

    @Test fun scrollbarsNoneDrawsNoThumb() {
        rule.mainClock.autoAdvance = false
        val node = MoshiStreamingParser().parse("""{"version":1,"root":${scrollJson(""""scrollbars":"none"""")}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp, 100.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        assertTrue("scrollbars=none draws no thumb", thumbPixels() == 0)
    }
}
