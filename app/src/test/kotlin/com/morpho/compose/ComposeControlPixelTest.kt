package com.morpho.compose

import android.graphics.Bitmap
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.down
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
 * Pixel checks for the controls added in the workaround pass (card shape, RatingBar stars). Real pixels: the composition is drawn into a software Bitmap through the window's decor view
 * (captureToImage times out under Robolectric). Density is 1, so 1dp is 1px, and content sits at the top left.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeControlPixelTest {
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

    @Test fun cardUsesItsCardBackgroundColorAndRoundedCorners() {
        show("""{"type":"MaterialCardView","attributes":{"cardBackgroundColor":"#00FF00","cardCornerRadius":"30dp"},"layoutParams":{"width":"100dp","height":"100dp"},"children":[{"type":"Space","layoutParams":{"width":"100dp","height":"100dp"}}]}""")
        val b = bitmap()
        assertEquals(AColor.GREEN, b.getPixel(50, 50))
        assertNotEquals("corner pixel is outside the rounded card", AColor.GREEN, b.getPixel(1, 1))
    }

    private fun paintedPixels(rating: String): Int {
        show("""{"type":"RatingBar","attributes":{"numStars":"1","rating":"$rating","isIndicator":true}}""")
        val b = bitmap()
        return (0 until 40).flatMap { y -> (0 until 40).map { x -> b.getPixel(x, y) } }.count { it != b.getPixel(0, 0) }
    }

    @Test fun ratedStarPaintsManyPixels() {
        val n = paintedPixels("1"); assertTrue("a rated star must paint a filled shape (got $n pixels, outline alone is under 340)", n > 380)
    }

    @Test fun emptyStarPaintsOnlyAThinOutline() {
        val n = paintedPixels("0")
        assertTrue("an empty star paints a thin outline (got $n pixels)", n in 20..340)
    }
}
