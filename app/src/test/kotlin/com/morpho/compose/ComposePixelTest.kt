package com.morpho.compose

import android.graphics.Bitmap
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.up
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Real pixels: the composition is drawn into a software Bitmap through the window's decor view
 * (captureToImage times out under Robolectric). Density is 1, so 1dp is 1px, and content sits at the top left.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposePixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun show(json: String, size: Int = 100) {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(size.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
    }

    private fun bitmap(): Bitmap {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        return b
    }

    private fun box(attrs: String) = """{"type":"FrameLayout","attributes":{$attrs},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}"""

    @Test fun solidBackgroundPaintsItsColor() {
        show(box("\"background\":\"#FF0000\""))
        val b = bitmap()
        assertEquals(AColor.RED, b.getPixel(50, 50)); assertEquals(AColor.RED, b.getPixel(2, 2))
    }

    @Test fun cornerRadiusClipsTheCornerButNotTheCenter() {
        show(box("\"background\":\"#FF0000\",\"cornerRadius\":\"30dp\""))
        val b = bitmap()
        assertEquals(AColor.RED, b.getPixel(50, 50))
        assertNotEquals("corner pixel is outside the rounded shape", AColor.RED, b.getPixel(1, 1))
    }

    @Test fun strokeTintPaintsTheBorderFromAColor() {
        show(box("\"background\":\"#FFFFFF\",\"strokeTint\":\"#00FF00\",\"strokeWidth\":\"6dp\""))
        assertEquals(AColor.GREEN, bitmap().getPixel(2, 50))
    }

    @Test fun strokeTintStateMapUsesItsDefaultColor() {
        show(box("\"background\":\"#FFFFFF\",\"strokeTint\":{\"pressed\":\"#FF0000\",\"default\":\"#0000FF\"},\"strokeWidth\":\"6dp\""))
        assertEquals(AColor.BLUE, bitmap().getPixel(2, 50))
    }

    @Test fun strokePaintsTheBorderColor() {
        show(box("\"background\":\"#FFFFFF\",\"strokeColor\":\"#0000FF\",\"strokeWidth\":\"6dp\""))
        val b = bitmap()
        assertEquals(AColor.BLUE, b.getPixel(2, 50))
        assertEquals(AColor.WHITE, b.getPixel(50, 50))
    }

    @Test fun gradientGoesFromFirstToLastColor() {
        show(box("\"gradient\":\"linear(#FF0000,#0000FF,0)\""))
        val b = bitmap()
        val l = b.getPixel(3, 50); val r = b.getPixel(96, 50)
        assertTrue("left is mostly red", AColor.red(l) > 200 && AColor.blue(l) < 60)
        assertTrue("right is mostly blue", AColor.blue(r) > 200 && AColor.red(r) < 60)
    }

    @Test fun alphaMakesTheViewTranslucent() {
        show(box("\"background\":\"#FF0000\",\"alpha\":\"0.5\""))
        val c = bitmap().getPixel(50, 50)
        // Composited over the window background, so just check it is no longer pure red.
        assertNotEquals(AColor.RED, c); assertTrue("dimmed, got #${Integer.toHexString(c)}", AColor.alpha(c) < 255 || AColor.red(c) < 255 || AColor.green(c) > 0)
    }

    @Test fun pressedStateSwitchesTheBackground() {
        show("""{"type":"FrameLayout","attributes":{"background":"#FF0000","backgroundPressed":"#00FF00"},"layoutParams":{"width":"100dp","height":"100dp"},
            "children":[{"type":"TextView","attributes":{"text":"tap"},"layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        assertEquals(AColor.RED, bitmap().getPixel(80, 80))
        rule.onNodeWithText("tap").performTouchInput { down(center) }
        assertEquals(AColor.GREEN, bitmap().getPixel(80, 80))
    }

    private fun styled(attrs: String) = show("""{"type":"FrameLayout","attributes":{$attrs},"layoutParams":{"width":"100dp","height":"100dp"},
        "children":[{"type":"TextView","attributes":{"text":"x"},"layoutParams":{"width":"100dp","height":"100dp"}}]}""")

    @Test fun disabledBackgroundWinsOverPressedAndBase() {
        styled("\"background\":\"#FF0000\",\"enabled\":\"false\",\"backgroundDisabled\":\"#0000FF\",\"backgroundPressed\":\"#00FF00\"")
        assertEquals(AColor.BLUE, bitmap().getPixel(80, 80))
    }

    @Test fun selectedAndCheckedBackgrounds() {
        styled("\"background\":\"#FF0000\",\"selected\":\"true\",\"backgroundSelected\":\"#00FF00\"")
        assertEquals(AColor.GREEN, bitmap().getPixel(80, 80))
    }

    @Test fun enabledViewKeepsBaseBackground() {
        styled("\"background\":\"#FF0000\",\"backgroundDisabled\":\"#0000FF\"")
        assertEquals(AColor.RED, bitmap().getPixel(80, 80))
    }

    // A 100px blue box holds a ScrollView padded 20px whose content is a 400px red column. A drag scrolls 60px
    // with the finger held down, then real pixels decide whether the content drew into the padding zone.
    private fun scrolledClipPixels(clip: Boolean): Bitmap {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":{"type":"ScrollView","attributes":{"padding":"20dp"${if (clip) "" else ",\"clipToPadding\":\"false\""}},"layoutParams":{"width":"match_parent","height":"match_parent"},
            "children":[{"type":"FrameLayout","attributes":{"background":"#FF0000"},"layoutParams":{"width":"match_parent","height":"400dp"}}]}}""".byteInputStream())
        rule.setContent { Box(Modifier.size(100.dp).background(androidx.compose.ui.graphics.Color.Blue)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            down(androidx.compose.ui.geometry.Offset(50f, 80f))
            moveTo(androidx.compose.ui.geometry.Offset(50f, 20f), delayMillis = 500)
        }
        rule.waitForIdle()
        val b = bitmap()
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
        return b
    }

    @Test fun clipToPaddingKeepsContentOutOfThePaddingZoneWhileScrolled() {
        val b = scrolledClipPixels(clip = true)
        assertEquals(AColor.BLUE, b.getPixel(50, 5))
        assertEquals(AColor.RED, b.getPixel(50, 50))
        assertEquals(AColor.BLUE, b.getPixel(50, 95))
    }

    @Test fun clipToPaddingFalseDrawsContentIntoThePaddingZoneWhileScrolled() {
        val b = scrolledClipPixels(clip = false)
        assertEquals(AColor.RED, b.getPixel(50, 5))
        assertEquals(AColor.RED, b.getPixel(50, 50))
        assertEquals(AColor.RED, b.getPixel(50, 95))
    }
}
