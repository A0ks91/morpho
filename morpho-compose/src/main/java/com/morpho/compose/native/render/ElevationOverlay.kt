package com.morpho.compose.nativeui

import android.content.Context
import kotlin.math.ln1p
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Material elevation overlay (ElevationOverlayProvider in material-components-android): when the theme turns
 * "elevationOverlayEnabled" on (Material dark themes do), an elevated view whose background equals the theme's
 * "?attr/colorSurface" has "?attr/elevationOverlayColor" blended over it. The blend fraction follows Material's
 * formula (4.5 * ln1p(elevationDp) + 2) / 100, capped at 1; a set "?attr/elevationOverlayAccentColor" is layered on
 * top at 2% alpha. Views on elevated parents read the parent sum too, like ViewUtils.getParentAbsoluteElevation.
 * All channel maths replicate ColorUtils.compositeColors integer rounding so the result matches Material to the pixel.
 */
internal object ElevationOverlay {
    // ElevationOverlayProvider.FORMULA_MULTIPLIER / FORMULA_OFFSET / OVERLAY_ACCENT_COLOR_ALPHA.
    private const val FORMULA_MULTIPLIER = 4.5f
    private const val FORMULA_OFFSET = 2f
    private const val OVERLAY_ACCENT_COLOR_ALPHA = 5 // Math.round(0.02f * 255)

    /** The ancestor elevation accumulated down the render tree (the XML side's ViewUtils.getParentAbsoluteElevation). */
    val LocalAbsoluteElevation: androidx.compose.runtime.ProvidableCompositionLocal<Float> =
        androidx.compose.runtime.compositionLocalOf { 0f }

    /** Returns [backgroundArgb] with the theme elevation overlay applied, or unchanged when no overlay applies. */
    fun apply(
        ctx: Context,
        backgroundArgb: Int,
        absoluteElevationDp: Float,
    ): Int {
        if (absoluteElevationDp <= 0f) return backgroundArgb
        if (com.morpho.core.render.ResourceResolver.resolve(ctx, "?attr/elevationOverlayEnabled") != true) return backgroundArgb
        val surface = ColorRefs.resolve(ctx, "?attr/colorSurface") ?: return backgroundArgb
        // Vendor: ColorUtils.setAlphaComponent(color, 255) == colorSurface.
        if ((backgroundArgb and 0x00FFFFFF) or (0xFF shl 24) != surface) return backgroundArgb
        val overlay = ColorRefs.resolve(ctx, "?attr/elevationOverlayColor") ?: return backgroundArgb
        val fraction = min((FORMULA_MULTIPLIER * ln1p(absoluteElevationDp) + FORMULA_OFFSET) / 100f, 1f)
        var result = composite(withAlpha(overlay, (fraction * 255).roundToInt()), withAlpha(backgroundArgb, 255))
        val accent = ColorRefs.resolve(ctx, "?attr/elevationOverlayAccentColor")
        if (fraction > 0f && accent != null && accent and (0xFF shl 24) != 0) {
            result = composite(withAlpha(accent, OVERLAY_ACCENT_COLOR_ALPHA), result)
        }
        // The overlay keeps the background's own alpha (ColorUtils.setAlphaComponent at the end of compositeOverlay).
        return (result and 0x00FFFFFF) or (backgroundArgb and (0xFF shl 24))
    }

    private fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    /** ColorUtils.compositeColors: [fg] over [bg], integer channels, Java truncation rounding. */
    private fun composite(
        fg: Int,
        bg: Int,
    ): Int {
        val fgA = fg ushr 24
        val bgA = bg ushr 24
        val a = 255 - (255 - fgA) * (255 - bgA) / 255
        if (a == 0) return 0
        fun ch(
            f: Int,
            b: Int,
        ): Int = (255 * f * fgA + b * bgA * (255 - fgA)) / (a * 255)
        return (a shl 24) or
            (ch(fg shr 16 and 0xFF, bg shr 16 and 0xFF) shl 16) or
            (ch(fg shr 8 and 0xFF, bg shr 8 and 0xFF) shl 8) or
            ch(fg and 0xFF, bg and 0xFF)
    }
}
