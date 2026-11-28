package com.morpho.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.morpho.compose.nativeui.ColorRefsForTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Each tintMode name must paint the same pixels with Compose as Android's own PorterDuffColorFilter does. */
@RunWith(RobolectricTestRunner::class)
class TintModePixelTest {
    private fun source(): Bitmap {
        val b = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)
        // opaque, half transparent, fully transparent, opaque dark
        b.setPixel(0, 0, 0xFF80C040.toInt())
        b.setPixel(1, 0, 0x8040A0E0.toInt())
        b.setPixel(2, 0, 0x00000000)
        b.setPixel(3, 0, 0xFF202020.toInt())
        return b
    }

    private val tint = 0xFF3080F0.toInt()

    private fun androidResult(mode: PorterDuff.Mode): IntArray {
        val out = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)
        val p = Paint().apply { colorFilter = PorterDuffColorFilter(tint, mode) }
        Canvas(out).drawBitmap(source(), 0f, 0f, p)
        return IntArray(4) { out.getPixel(it, 0) }
    }

    private fun composeResult(name: String): IntArray {
        val out = Bitmap.createBitmap(4, 1, Bitmap.Config.ARGB_8888)
        val blend = ColorRefsForTest.blendMode(name)
        assertNotNull(name, blend)
        val target = out.asImageBitmap()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(target), Size(4f, 1f)) {
            drawImage(source().asImageBitmap(), topLeft = Offset.Zero, colorFilter = ColorFilter.tint(Color(tint), blend!!))
        }
        return IntArray(4) { out.getPixel(it, 0) }
    }

    private fun check(
        name: String,
        mode: PorterDuff.Mode,
    ) {
        val a = androidResult(mode)
        val c = composeResult(name)
        for (i in 0 until 4) {
            for (shift in intArrayOf(24, 16, 8, 0)) {
                val da = (a[i] shr shift) and 0xFF
                val dc = (c[i] shr shift) and 0xFF
                assertEquals("$name pixel $i channel@$shift android=${Integer.toHexString(a[i])} compose=${Integer.toHexString(c[i])}", da.toDouble(), dc.toDouble(), 2.0)
            }
        }
    }

    @Test fun srcIn() = check("src_in", PorterDuff.Mode.SRC_IN)

    @Test fun srcOver() = check("src_over", PorterDuff.Mode.SRC_OVER)

    @Test fun srcAtop() = check("src_atop", PorterDuff.Mode.SRC_ATOP)

    @Test fun multiply() = check("multiply", PorterDuff.Mode.MULTIPLY)

    @Test fun screen() = check("screen", PorterDuff.Mode.SCREEN)

    @Test fun add() = check("add", PorterDuff.Mode.ADD)
}
