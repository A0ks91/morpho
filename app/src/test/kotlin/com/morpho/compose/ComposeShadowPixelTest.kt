package com.morpho.compose

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Compose shadows are RenderNode layers, which a software Bitmap skips. Here the window's decor view is recorded into a
 * RecordingCanvas (so Compose draws its layers as render nodes) and rendered by the real HardwareRenderer.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ComposeShadowPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private var shown = false
    private val attrsState = androidx.compose.runtime.mutableStateOf("")

    private fun show(attrs: String) {
        attrsState.value = attrs
        if (shown) { rule.waitForIdle(); return }
        shown = true
        rule.setContent {
          val a = attrsState.value
          val json = """{"type":"FrameLayout","attributes":{$a},"layoutParams":{"width":"80dp","height":"80dp"},"children":[{"type":"Space","layoutParams":{"width":"80dp","height":"80dp"}}]}"""
          val node = androidx.compose.runtime.remember(a) { MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream()) }
            Box(Modifier.fillMaxSize().background(Color.White).padding(60.dp)) {
                Box(Modifier.size(80.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} }
            }
        }
        rule.waitForIdle()
    }

    private fun render(): Bitmap {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        return com.morpho.testing.ShadowRenderer.render(v.width, v.height) { v.draw(it) }
    }

    // The element sits at (60,60)-(140,140) at density 1.
    @Test fun composeElevationCastsAShadowBelowTheView() {
        show("\"background\":\"#FF0000\",\"elevation\":\"24dp\"")
        val b = render()
        assertEquals("the view itself still paints", AColor.RED, b.getPixel(100, 100))
        val below = AColor.red(b.getPixel(100, 146))
        assertTrue("expected a shadow below the view, got $below", below < 250)
    }

    @Test fun noElevationMeansNoShadowInCompose() {
        show("\"background\":\"#FF0000\"")
        assertEquals(AColor.WHITE, render().getPixel(100, 146))
    }

    @Test fun biggerComposeElevationCastsADarkerShadow() {
        show("\"background\":\"#FF0000\",\"elevation\":\"6dp\"")
        val low = AColor.red(render().getPixel(100, 150))
        show("\"background\":\"#FF0000\",\"elevation\":\"30dp\"")
        val high = AColor.red(render().getPixel(100, 150))
        assertTrue("low=$low high=$high", high < low)
    }

    private fun viewRect(elev: Float): Bitmap = com.morpho.testing.ShadowRenderer.render(200, 200) { c ->
        val child = RenderNode("child"); child.setPosition(60, 60, 140, 140); child.setElevation(elev)
        val o = android.graphics.Outline(); o.setRect(0, 0, 80, 80); o.setAlpha(1f); child.setOutline(o)
        child.beginRecording(80, 80).also { cc -> cc.drawColor(AColor.RED); child.endRecording() }
        c.drawColor(AColor.WHITE); c.enableZ(); c.drawRenderNode(child); c.disableZ()
    }

    /** Same shape, same elevation, same light: Compose path and View path must paint the same shadow pixels. */
    @Test fun composeShadowMatchesViewShadowPixelForPixel() {
        for (elev in listOf(6, 12, 24)) {
            show("\"background\":\"#FF0000\",\"elevation\":\"${elev}dp\"")
            val c = render(); val v = viewRect(elev.toFloat())
            var worst = 0
            for (x in listOf(70, 100, 130)) {
                val pc = com.morpho.testing.ShadowRenderer.profile(c, x, 141, 190)
                val pv = com.morpho.testing.ShadowRenderer.profile(v, x, 141, 190)
                for (i in pc.indices) worst = maxOf(worst, kotlin.math.abs(pc[i] - pv[i]))
            }
            assertTrue("elevation $elev: worst channel difference $worst", worst <= 2)
        }
    }

    /** The shadow gets darker with elevation and reaches further; extent is the last row still darker than white. */
    @Test fun shadowExtentAndIntensityGrowWithElevation() {
        var prevExtent = -1; var prevDark = 256
        for (elev in listOf(4, 8, 16, 32)) {
            show("\"background\":\"#FF0000\",\"elevation\":\"${elev}dp\"")
            val p = com.morpho.testing.ShadowRenderer.profile(render(), 100, 141, 199)
            val extent = p.indexOfLast { it < 255 } + 1
            assertTrue("elev $elev extent $extent <= previous $prevExtent", extent > prevExtent)
            assertTrue("elev $elev must not be lighter right below the edge: ${p[2]} vs $prevDark", p[2] <= prevDark)
            prevExtent = extent; prevDark = p[2]
            for (i in 1 until p.size) if (p[i] < 255) assertTrue("fades monotonically away from the view at $i: ${p.toList()}", p[i] >= p[i - 1] - 1)
        }
    }
}
