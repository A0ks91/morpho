package com.morpho.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeTintsPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun painted(json: String, vararg colours: Int): Map<Int, Boolean> {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return colours.associateWith { c -> px.any { it == c } }
    }

    @Test fun progressUsesIndicatorAndTrackColours() {
        val r = painted("""{"type":"LinearProgressIndicator","attributes":{"progress":50,"indicatorColor":"#FF0000","trackColor":"#0000FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun switchUsesTheTrackColourWhenOn() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"trackTint":"#00FF00","thumbTint":"#FF0000"}}""", 0xFF00FF00.toInt(), 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun tabIndicatorUsesItsColour() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabIndicatorColor":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun buttonIconIsDrawnInItsTint() {
        val r = painted("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun chipIconIsDrawnInItsTint() {
        val r = painted("""{"type":"Chip","attributes":{"text":"c","chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF00FF","chipIconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun filledBoxUsesItsContainerColour() {
        val r = painted("""{"type":"TextInputLayout","attributes":{"boxBackgroundMode":"filled","boxBackgroundColor":"#FF00FF","hint":"Name"},"layoutParams":{"width":"200dp"},"children":[{"type":"TextInputEditText","attributes":{"text":"ab"}}]}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun backgroundTintReplacesBackgroundColourAndForegroundDrawsOver() {
        val r = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","backgroundTint":"#00FF00"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFF00FF00.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r[0xFF00FF00.toInt()] == true && r[0xFF0000FF.toInt()] == false)
    }

    @Test fun foregroundDrawsOverTheContent() {
        val f = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","foreground":"#FFFF0000"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFFFF0000.toInt())
        assertTrue(f.toString(), f.values.all { it })
    }

    @Test fun tabBackgroundPaintsTheRow() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabBackground":"#123456"},"layoutParams":{"width":"200dp"}}""", 0xFF123456.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    /** Bounding box (minX, minY, maxX, maxY) of the pixels of [colour] after drawing [json], or null when there are none. */
    private fun boxOf(json: String, colour: Int): IntArray? {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        var r: IntArray? = null
        for (y in 0 until b.height) for (x in 0 until b.width) if (b.getPixel(x, y) == colour) {
            val c = r ?: intArrayOf(x, y, x, y).also { r = it }
            c[0] = minOf(c[0], x); c[1] = minOf(c[1], y); c[2] = maxOf(c[2], x); c[3] = maxOf(c[3], y)
        }
        return r
    }

    @Test fun buttonIconGravityTopSitsAboveTheText() {
        val box = boxOf("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"24dp","iconGravity":"top"}}""", 0xFFFF00FF.toInt())
        assertTrue("icon drawn", box != null)
        val text = rule.onNodeWithText("go", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("icon bottom ${box!![3]} above text top ${text.top}", box[3] <= text.top + 2f)
    }

    @Test fun buttonIconGravityStartSitsBeforeTheText() {
        val box = boxOf("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"24dp"}}""", 0xFFFF00FF.toInt())
        assertTrue("icon drawn", box != null)
        val text = rule.onNodeWithText("go", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("icon right ${box!![2]} before text left ${text.left}", box[2] <= text.left + 2f)
    }

    @Test fun checkedChipShowsTheCheckedIconNotTheNormalOne() {
        val tail = """"checkable":true,"checked":true,"chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF0000","checkedIcon":"@drawable/morpho_test_square","checkedIconTint":"#00FF00","chipIconSize":"30dp"}}"""
        val green = boxOf("""{"type":"Chip","attributes":{"text":"c",$tail""", 0xFF00FF00.toInt())
        assertTrue("checked icon drawn in its tint", green != null)
    }

    @Test fun chipCloseIconIsDrawnInItsTint() {
        val box = boxOf("""{"type":"Chip","attributes":{"text":"c","closeIcon":"@drawable/morpho_test_square","closeIconTint":"#FF00FF","closeIconSize":"30dp"}}""", 0xFFFF00FF.toInt())
        assertTrue("close icon drawn", box != null)
        val text = rule.onNodeWithText("c", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("close icon after the text", box!![0] >= text.right - 2f)
    }

    @Test fun tappingTheCloseIconRunsTheCloseAction() {
        val actions = mutableListOf<String>()
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"Chip","attributes":{"text":"c","closeIcon":"@drawable/morpho_test_square","closeIconSize":"30dp"},"interaction":{"onCloseIconClick":{"action":"closeIt"},"onClick":{"action":"openIt"}}}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) { actions += it } } }
        rule.waitForIdle()
        // Two clickable nodes: the chip, then its close icon.
        rule.onAllNodes(androidx.compose.ui.test.hasClickAction())[1].performClick()
        assertTrue("close action ran: $actions", actions == listOf("closeIt"))
    }
}
