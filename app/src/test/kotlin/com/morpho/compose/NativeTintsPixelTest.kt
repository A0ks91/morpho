package com.morpho.compose

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.morpho.compose.nativeui.MorphoNative
import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeTintsPixelTest {
    @get:Rule val rule: AndroidComposeTestRule<*, ComponentActivity> = createAndroidComposeRule<ComponentActivity>()

    private fun painted(json: String, vararg colours: Int): Map<Int, Boolean> {
        val node = MoshiStreamingParser().parse("""{"version":1,"root":$json}""".byteInputStream())
        rule.setContent { Box(Modifier.size(200.dp)) { MorphoNative(NativeMapper.map(node), Modifier) {} } }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val b = Bitmap.createBitmap(v.width.coerceAtLeast(1), v.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b))
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return colours.associateWith { c -> px.any { it == c } }
    }

    @Test fun progressUsesIndicatorAndTrackColours() {
        val r = painted("""{"type":"LinearProgressIndicator","attributes":{"progress":50,"indicatorColor":"#FF0000","trackColor":"#0000FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF0000.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun switchUsesTheTrackColourWhenOn() {
        val r = painted("""{"type":"MaterialSwitch","attributes":{"checked":true,"trackTint":"#00FF00","thumbTint":"#FF0000"}}""", 0xFF00FF00.toInt(), 0xFFFF0000.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun tabIndicatorUsesItsColour() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabIndicatorColor":"#FF00FF"},"layoutParams":{"width":"200dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun buttonIconIsDrawnInItsTint() {
        val r = painted("""{"type":"MaterialButton","attributes":{"text":"go","icon":"@drawable/morpho_test_square","iconTint":"#FF00FF","iconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun chipIconIsDrawnInItsTint() {
        val r = painted("""{"type":"Chip","attributes":{"text":"c","chipIcon":"@drawable/morpho_test_square","chipIconTint":"#FF00FF","chipIconSize":"40dp"}}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun filledBoxUsesItsContainerColour() {
        val r = painted("""{"type":"TextInputLayout","attributes":{"boxBackgroundMode":"filled","boxBackgroundColor":"#FF00FF","hint":"Name"},"layoutParams":{"width":"200dp"},"children":[{"type":"TextInputEditText","attributes":{"text":"ab"}}]}""", 0xFFFF00FF.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }

    @Test fun backgroundTintReplacesBackgroundColourAndForegroundDrawsOver() {
        val r = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","backgroundTint":"#00FF00"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFF00FF00.toInt(), 0xFF0000FF.toInt())
        assertTrue(r.toString(), r[0xFF00FF00.toInt()] == true && r[0xFF0000FF.toInt()] == false)
    }

    @Test fun foregroundDrawsOverTheContent() {
        val f = painted("""{"type":"TextView","attributes":{"text":" ","background":"#0000FF","foreground":"#FFFF0000"},"layoutParams":{"width":"50dp","height":"50dp"}}""", 0xFFFF0000.toInt())
        assertTrue(f.toString(), f.values.all { it })
    }

    @Test fun tabBackgroundPaintsTheRow() {
        val r = painted("""{"type":"TabLayout","attributes":{"tabs":"a,b","tabBackground":"#123456"},"layoutParams":{"width":"200dp"}}""", 0xFF123456.toInt())
        assertTrue(r.toString(), r.values.all { it })
    }
}
