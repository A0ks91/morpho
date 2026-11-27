package com.morpho.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader

/** Renders [draw] through the real HardwareRenderer so RenderNode shadows are drawn, then returns the pixels. */
object ShadowRenderer {
    /** One fixed light for every test, in absolute pixels, so different paths can be compared pixel for pixel. */
    const val LIGHT_X = 100f
    const val LIGHT_Y = -200f
    const val LIGHT_RADIUS = 600f

    fun render(w: Int, h: Int, draw: (Canvas) -> Unit): Bitmap {
        val root = RenderNode("root"); root.setPosition(0, 0, w, h); root.setClipToBounds(false)
        val canvas = root.beginRecording(w, h)
        draw(canvas)
        root.endRecording()
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
        val renderer = HardwareRenderer()
        renderer.setSurface(reader.surface)
        renderer.setContentRoot(root)
        renderer.setLightSourceGeometry(LIGHT_X, LIGHT_Y, LIGHT_RADIUS, 400f)
        renderer.setLightSourceAlpha(0.039f, 0.19f)
        renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
        val img = reader.acquireNextImage()
        val plane = img.planes[0]
        val bmp = Bitmap.createBitmap(plane.rowStride / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(plane.buffer)
        img.close(); renderer.destroy(); reader.close()
        return bmp
    }

    /** Red channel down the column [x] from [fromY] to [toY] inclusive: the shadow profile below a white-background view. */
    fun profile(b: Bitmap, x: Int, fromY: Int, toY: Int): IntArray = IntArray(toY - fromY + 1) { android.graphics.Color.red(b.getPixel(x, fromY + it)) }
}
