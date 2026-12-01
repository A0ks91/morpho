package com.morpho.compose

import android.view.ContextThemeWrapper
import androidx.compose.ui.graphics.BlendMode
import androidx.test.core.app.ApplicationProvider
import com.morpho.compose.nativeui.ColorRefsForTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Context-dependent color forms and tintMode names used by the native Compose path. */
@RunWith(RobolectricTestRunner::class)
class ColorRefsTest {
    private val ctx = ContextThemeWrapper(ApplicationProvider.getApplicationContext(), com.google.android.material.R.style.Theme_Material3_DayNight)

    @Test fun colorResourceResolves() = assertEquals(0xFFFF0000.toInt(), ColorRefsForTest.resolve(ctx, "@color/morpho_test_red"))

    @Test fun themeAttributeResolvesInBothForms() {
        assertNotNull(ColorRefsForTest.resolve(ctx, "?attr/colorPrimary"))
        assertEquals(ColorRefsForTest.resolve(ctx, "?attr/colorPrimary"), ColorRefsForTest.resolve(ctx, "?colorPrimary"))
    }

    @Test fun unknownNamesGiveNullNotACrash() {
        assertNull(ColorRefsForTest.resolve(ctx, "@color/does_not_exist"))
        assertNull(ColorRefsForTest.resolve(ctx, "?attr/doesNotExist"))
    }

    @Test fun tintModeNamesMap() {
        assertEquals(BlendMode.SrcAtop, ColorRefsForTest.blendMode("src_atop"))
        assertEquals(BlendMode.Modulate, ColorRefsForTest.blendMode("MULTIPLY"))
        assertEquals(BlendMode.Screen, ColorRefsForTest.blendMode("screen"))
        assertEquals(BlendMode.Plus, ColorRefsForTest.blendMode("add"))
        assertNull(ColorRefsForTest.blendMode("nope"))
    }

    @Test fun solidTintModesCompositeOverTheBaseColour() {
        val base = androidx.compose.ui.graphics.Color(0.5f, 0.5f, 0.5f, 1f)
        val red = androidx.compose.ui.graphics.Color(1f, 0f, 0f, 1f)
        assertEquals(red, ColorRefsForTest.composite(base, red, null))
        assertEquals(red, ColorRefsForTest.composite(base, red, "src_in"))
        assertEquals(androidx.compose.ui.graphics.Color(0.5f, 0f, 0f, 1f), ColorRefsForTest.composite(base, red, "multiply"))
        assertEquals(androidx.compose.ui.graphics.Color(1f, 0.5f, 0.5f, 1f), ColorRefsForTest.composite(base, red, "screen"))
        assertEquals(androidx.compose.ui.graphics.Color(1f, 0.5f, 0.5f, 1f), ColorRefsForTest.composite(base, red, "add"))
        val half = red.copy(alpha = 0.5f)
        val o = ColorRefsForTest.composite(base, half, "src_over")
        assertEquals(0.75f, o.red, 0.01f)
        assertEquals(0.25f, o.green, 0.01f)
        assertEquals(1f, o.alpha, 0.01f)
    }
}
