package com.morpho.view

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.morpho.compose.nativeui.MorphoShimmerPlaceholder
import com.morpho.view.placeholder.ShimmerDrawable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The shimmer placeholders are opt-in: they draw only when used, animate only while visible and started, and stop on hide. */
@RunWith(RobolectricTestRunner::class)
class ShimmerPlaceholderTest {
    @get:Rule val rule = createComposeRule()

    @Test fun drawableRunsOnlyWhenStartedAndStopsWhenHidden() {
        val d = ShimmerDrawable(baseColor = 0xFF102030.toInt(), highlightColor = 0xFFFFFFFF.toInt())
        d.setBounds(0, 0, 40, 10)
        val bmp = Bitmap.createBitmap(40, 10, Bitmap.Config.ARGB_8888)
        d.draw(Canvas(bmp))
        d.draw(Canvas(bmp)) // drawing twice reuses the one gradient and does not throw
        assertFalse(d.isRunning)
        d.start()
        assertTrue(d.isRunning)
        d.setVisible(false, false)
        assertFalse(d.isRunning)
        @Suppress("DEPRECATION")
        assertEquals(PixelFormat.TRANSLUCENT, d.opacity)
    }

    @Test fun drawableWithEmptyBoundsDrawsNothing() {
        val d = ShimmerDrawable()
        val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        d.draw(Canvas(bmp))
        assertEquals(0, bmp.getPixel(1, 1))
    }

    @Test fun composablePlaceholderComposes() {
        rule.setContent { MorphoShimmerPlaceholder(Modifier) }
        rule.waitForIdle()
    }
}
