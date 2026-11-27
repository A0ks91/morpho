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
    private fun render(elevationPx: Float, radius: Float = 0f, source: View? = null): Bitmap = com.morpho.testing.ShadowRenderer.render(200, 200) { c ->
        val child = RenderNode("child"); child.setPosition(60, 60, 140, 140)
        child.setElevation(elevationPx)
        val outline = android.graphics.Outline()
        if (source != null) source.background.getOutline(outline)
        else if (radius > 0f) outline.setRoundRect(0, 0, 80, 80, radius) else outline.setRect(0, 0, 80, 80)
        outline.setAlpha(1f)
        child.setOutline(outline)
        child.beginRecording(80, 80).also { cc -> if (source != null) source.background.draw(cc) else cc.drawColor(Color.RED); child.endRecording() }
        c.drawColor(Color.WHITE); c.enableZ(); c.drawRenderNode(child); c.disableZ()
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

    /** Goldens come from this same renderer (see docs/SUPPORTED.md); a changed shadow pipeline fails here. */
    @Test fun shadowProfileMatchesGolden() {
        val p = com.morpho.testing.ShadowRenderer.profile(render(24f), 100, 141, 180)
        val golden = GOLDEN_24
        for (i in p.indices) assertTrue("y=${141 + i}: ${p[i]} vs ${golden[i]}", kotlin.math.abs(p[i] - golden[i]) <= 2)
    }

    companion object { val GOLDEN_24 = intArrayOf(206,208,211,213,216,219,222,225,228,230,232,235,237,239,241,243,244,246,247,249,250,251,252,252,253,254,254,254,255,255,255,255,255,255,255,255,255,255,255,255) }
}
