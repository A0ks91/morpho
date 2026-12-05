package com.morpho.compose

import android.graphics.Bitmap
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * The FAB cradle: a BottomAppBar cuts a notch in its top edge where the FAB sits, and `fabAnimationMode="slide"` moves
 * that notch across when `fabAlignmentMode` changes. The bar paints over a blue background, so the notch is the one place
 * on the bar's top edge where the background shows through.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeAppBarCradleTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private val alignment = mutableStateOf("end")
    private val mode = mutableStateOf("")

    // 300dp wide, so at density 1 the cradle at "end" is centred at 300 - 16 (end margin) - 28 (FAB radius) = 256,
    // and the cradle at "center" is at 150.
    private val endCradleX = 256
    private val centerCradleX = 150
    private val barTopY = 60

    private fun appBar(): NativeSpec.AppBar =
        NativeSpec.AppBar(
            title = "bar",
            bottom = true,
            fabAlignment = alignment.value,
            fabAnimationMode = mode.value,
        )

    private fun show() {
        rule.setContent {
            val spec = NativeSpec.Styled(appBar(), NativeSpec.Style(fillWidth = true))
            Box(Modifier.size(300.dp, 200.dp).background(Color.Blue).padding(top = barTopY.dp)) {
                MorphoNative(spec, Modifier) {}
            }
        }
    }

    private fun render(settle: Boolean): Bitmap {
        if (settle) rule.waitForIdle()
        val v = rule.activity.window.decorView
        return com.morpho.testing.ShadowRenderer.render(v.width, v.height) { v.draw(it) }
    }

    /** True where the blue background shows through the bar, which is the cradle notch. */
    private fun backgroundAt(b: Bitmap, x: Int, y: Int): Boolean {
        val c = b.getPixel(x, y)
        return AColor.blue(c) > 180 && AColor.red(c) < 120
    }

    @Test
    fun cradleCutsTheBarsTopEdgeWhereTheFabSits() {
        alignment.value = "end"
        show()
        val b = render(settle = true)
        assertTrue("the cradle is a notch in the top edge at the end of the bar", backgroundAt(b, endCradleX, barTopY + 5))
        assertFalse("away from the cradle the bar paints its own colour", backgroundAt(b, 20, barTopY + 5))
    }

    @Test
    fun cradleSlidesToTheNewAlignment() {
        rule.mainClock.autoAdvance = false
        alignment.value = "center"
        mode.value = "slide"
        show()
        rule.mainClock.advanceTimeBy(2_000)
        var b = render(settle = false)
        assertTrue("the cradle starts at the centre", backgroundAt(b, centerCradleX, barTopY + 5))
        assertFalse("nothing at the end yet", backgroundAt(b, endCradleX, barTopY + 5))

        alignment.value = "end"
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeBy(100)
        b = render(settle = false)
        assertTrue("mid-slide the cradle has not jumped to the end", backgroundAt(b, centerCradleX, barTopY + 5))

        rule.mainClock.advanceTimeBy(2_000)
        b = render(settle = false)
        assertTrue("the cradle arrives at the end", backgroundAt(b, endCradleX, barTopY + 5))
        assertFalse("and leaves the centre", backgroundAt(b, centerCradleX, barTopY + 5))
    }
}
