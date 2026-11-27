package com.morpho.view

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RenderNode
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.view.View
import android.graphics.drawable.GradientDrawable
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Renders through the real hardware renderer (RenderNode shadow pipeline) into an ImageReader and reads pixels. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShadowPixelTest {
    private fun render(elevationPx: Float, radius: Float = 0f, source: View? = null): Bitmap {
        val w = 200; val h = 200
        val root = RenderNode("root"); root.setPosition(0, 0, w, h)
        val child = RenderNode("child"); child.setPosition(60, 60, 140, 140)
        child.setElevation(elevationPx)
        val outline = android.graphics.Outline()
        if (source != null) {
            // The view's own background drawable provides the outline, exactly as the framework does for a View.
            source.background.getOutline(outline)
        } else if (radius > 0f) outline.setRoundRect(0, 0, 80, 80, radius) else outline.setRect(0, 0, 80, 80)
        outline.setAlpha(1f)
        child.setOutline(outline)
        child.beginRecording(80, 80).also { c -> if (source != null) source.background.draw(c) else c.drawColor(Color.RED); child.endRecording() }
        root.setClipToBounds(false)
        root.beginRecording(w, h).also { c -> c.drawColor(Color.WHITE); c.enableZ(); c.drawRenderNode(child); c.disableZ(); root.endRecording() }
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
        val renderer = HardwareRenderer()
        renderer.setSurface(reader.surface)
        renderer.setContentRoot(root)
        renderer.setLightSourceGeometry(100f, -200f, 600f, 400f)
        renderer.setLightSourceAlpha(0.039f, 0.19f)
        val r = renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val img = reader.acquireNextImage()
        val plane = img.planes[0]
        val bmp = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(plane.buffer)
        img.close()
        return bmp
    }

    @Test fun elevationDarkensThePixelsBelowTheView() {
        val flat = render(0f); val raised = render(24f)
        val below = Color.red(raised.getPixel(100, 145)) // just below the red square (bottom edge at y=140)
        val flatBelow = Color.red(flat.getPixel(100, 145))
        assertTrue("flat=$flatBelow raised=$below", below < flatBelow)
    }

    private fun morphoView(attrs: String): View {
        com.morpho.core.view.BuiltinAdapters.registerAll(RuntimeEnvironment.getApplication())
        val json = """{"version":1,"root":{"type":"View","attributes":{$attrs},"layoutParams":{"width":"80px","height":"80px"}}}"""
        val v = com.morpho.core.inflate.ViewInflator(RuntimeEnvironment.getApplication()).inflate(
            com.morpho.core.parser.BlueprintCompiler().compile(com.morpho.core.parser.MoshiStreamingParser().parse(json.byteInputStream())))
        v.measure(View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(80, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 80, 80)
        v.draw(Canvas(Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888))) // applies the background bounds
        return v
    }

    @Test fun morphoElevationAndRoundedBackgroundProduceARoundedShadow() {
        val v = morphoView("\"background\":\"#FF0000\",\"cornerRadius\":\"40px\",\"elevation\":\"24px\"")
        org.junit.Assert.assertEquals(24f, v.elevation)
        val outline = android.graphics.Outline(); v.background.getOutline(outline)
        assertTrue("outline should be a rounded rect", !outline.isEmpty && outline.radius > 0f)
        val bmp = render(v.elevation, source = v)
        val belowCenter = Color.red(bmp.getPixel(100, 146))
        assertTrue("shadow below the view, got $belowCenter", belowCenter < 250)
        // The corner of a fully round shape is cut away, so the red fill is absent there.
        val corner = bmp.getPixel(62, 62)
        assertTrue("rounded corner is not red fill", !(Color.red(corner) > 200 && Color.green(corner) < 60))
    }

    @Test fun noElevationMeansNoShadow() {
        val v = morphoView("\"background\":\"#FF0000\",\"cornerRadius\":\"40px\"")
        val bmp = render(v.elevation, source = v)
        org.junit.Assert.assertEquals(Color.WHITE, bmp.getPixel(100, 146))
    }

    @Test fun biggerElevationCastsADarkerWiderShadow() {
        val low = render(6f); val high = render(30f)
        assertTrue(Color.red(high.getPixel(100, 150)) < Color.red(low.getPixel(100, 150)))
    }
}
