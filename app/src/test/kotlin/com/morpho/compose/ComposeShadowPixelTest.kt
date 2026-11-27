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
        val w = v.width; val h = v.height
        val root = RenderNode("root"); root.setPosition(0, 0, w, h); root.setClipToBounds(false)
        val canvas = root.beginRecording(w, h)
        v.draw(canvas)
        root.endRecording()
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
        val renderer = HardwareRenderer()
        renderer.setSurface(reader.surface)
        renderer.setContentRoot(root)
        renderer.setLightSourceGeometry(w / 2f, -200f, 600f, 400f)
        renderer.setLightSourceAlpha(0.039f, 0.19f)
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val img = reader.acquireNextImage()
        val plane = img.planes[0]
        val bmp = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(plane.buffer)
        img.close()
        return bmp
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
}
