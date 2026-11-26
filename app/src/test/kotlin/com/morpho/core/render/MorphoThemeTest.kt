package com.morpho.core.render

import android.graphics.Color
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class MorphoThemeTest {
    private val theme = MorphoThemeTokens(
        light = mapOf("bg" to "#FFFFFF", "fg" to "#000000", "loop" to "@token/bg"),
        dark = mapOf("bg" to "#101010")
    )

    @After fun reset() { MorphoTheme.set(MorphoThemeTokens(emptyMap())) }

    @Test @Config(qualifiers = "notnight") fun lightValuesInDayMode() {
        MorphoTheme.set(theme)
        assertEquals(Color.WHITE, ResourceResolver.resolve(RuntimeEnvironment.getApplication(), "@token/bg"))
    }

    @Test @Config(qualifiers = "night") fun darkOverridesAndFallsBackToLight() {
        MorphoTheme.set(theme)
        val ctx = RuntimeEnvironment.getApplication()
        assertEquals(Color.parseColor("#101010"), ResourceResolver.resolve(ctx, "@token/bg"))
        assertEquals(Color.BLACK, ResourceResolver.resolve(ctx, "@token/fg"))
    }

    @Test fun unknownTokenAndTokenChainsResolveToNull() {
        MorphoTheme.set(theme)
        val ctx = RuntimeEnvironment.getApplication()
        assertNull(ResourceResolver.resolve(ctx, "@token/missing"))
        assertNull(ResourceResolver.resolve(ctx, "@token/loop"))
    }
}
