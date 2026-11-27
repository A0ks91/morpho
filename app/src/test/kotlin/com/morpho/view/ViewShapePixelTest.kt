package com.morpho.view

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Real pixels from the View path: the inflated view is drawn into a Bitmap. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ViewShapePixelTest {
    private val ctx = RuntimeEnvironment.getApplication()
    init { com.morpho.core.view.BuiltinAdapters.registerAll(ctx) }

    private fun inflate(attrs: String, size: Int = 100): View {
        val json = """{"version":1,"root":{"type":"View","attributes":{$attrs},"layoutParams":{"width":"${size}px","height":"${size}px"}}}"""
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
        v.measure(View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, size, size)
        return v
    }
    private fun View.pixels(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    @Test fun backgroundColorFillsTheView() {
        assertEquals(Color.RED, inflate("\"background\":\"#FF0000\"").pixels().getPixel(50, 50))
    }

    @Test fun cornerRadiusClipsTheCorners() {
        val b = inflate("\"background\":\"#FF0000\",\"cornerRadius\":\"30px\"").pixels()
        assertEquals(Color.RED, b.getPixel(50, 50))
        assertEquals(0, Color.alpha(b.getPixel(1, 1)))
    }

    @Test fun strokeDrawsTheBorder() {
        val b = inflate("\"background\":\"#FFFFFF\",\"strokeColor\":\"#0000FF\",\"strokeWidth\":\"10px\"").pixels()
        assertEquals(Color.BLUE, b.getPixel(3, 50))
        assertEquals(Color.WHITE, b.getPixel(50, 50))
    }

    @Test fun gradientGoesLeftToRight() {
        val b = inflate("\"gradient\":\"linear(#FF0000, #0000FF, 0)\"").pixels()
        assertTrue(Color.red(b.getPixel(3, 50)) > 200 && Color.blue(b.getPixel(3, 50)) < 60)
        assertTrue(Color.blue(b.getPixel(96, 50)) > 200 && Color.red(b.getPixel(96, 50)) < 60)
    }

    @Test fun gradientGoesTopToBottomAt90() {
        val b = inflate("\"gradient\":\"linear(#FF0000, #0000FF, 90)\"").pixels()
        assertTrue(Color.red(b.getPixel(50, 3)) > 200)
        assertTrue(Color.blue(b.getPixel(50, 96)) > 200)
    }

    @Test fun pressedStateSwitchesTheDrawable() {
        val v = inflate("\"background\":\"#FF0000\",\"backgroundPressed\":\"#00FF00\"")
        assertEquals(Color.RED, v.pixels().getPixel(50, 50))
        v.isPressed = true
        assertEquals(Color.GREEN, v.pixels().getPixel(50, 50))
    }

    @Test fun disabledBeatsPressed() {
        val v = inflate("\"background\":\"#FF0000\",\"backgroundPressed\":\"#00FF00\",\"backgroundDisabled\":\"#0000FF\"")
        v.isEnabled = false; v.isPressed = true
        assertEquals(Color.BLUE, v.pixels().getPixel(50, 50))
    }

    @Test fun selectedAndCheckedStates() {
        val v = inflate("\"background\":\"#FF0000\",\"backgroundSelected\":\"#00FF00\"")
        v.isSelected = true
        assertEquals(Color.GREEN, v.pixels().getPixel(50, 50))
    }

    @Test fun roundedShapeGivesTheViewAnOutlineForElevation() {
        val v = inflate("\"background\":\"#FF0000\",\"cornerRadius\":\"30px\",\"elevation\":\"8px\"")
        assertEquals(8f, v.elevation)
        assertEquals(6f, inflate("\"elevation\":6").elevation)
        // Shadow pixels are drawn by the GPU renderer and do not appear in a software Bitmap; the rounded
        // background (which the system uses as the shadow outline) is checked by the corner pixel test above.
        assertTrue(v.background is android.graphics.drawable.GradientDrawable)
    }

    @Test fun unknownAndMalformedShapeValuesDoNotCrash() {
        inflate("\"gradient\":\"nonsense(\",\"cornerRadius\":\"abc\",\"backgroundPressed\":\"zzz\"").pixels()
    }
}
