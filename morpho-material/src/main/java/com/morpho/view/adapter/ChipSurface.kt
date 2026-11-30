package com.morpho.view.adapter

import android.content.res.ColorStateList
import com.google.android.material.chip.Chip
import com.google.android.material.color.MaterialColors

/**
 * chipSurfaceColor is a private field and setter in ChipDrawable, and a ChipDrawable cannot be subclassed (private constructor), so
 * it cannot be set directly. Material draws the chip as its background colour layered over the surface colour, so the same picture
 * comes from setting chipBackgroundColor to that layered result, per state. Material's elevation overlay is applied to the result
 * as it is to any background colour, rather than to the two colours separately.
 */
internal object ChipSurface {
    private val STATES =
        arrayOf(
            intArrayOf(-android.R.attr.state_enabled),
            intArrayOf(android.R.attr.state_pressed),
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(android.R.attr.state_selected),
            intArrayOf(),
        )

    fun apply(
        chip: Chip,
        surface: ColorStateList,
    ) {
        val background = chip.chipBackgroundColor ?: return
        val colors =
            IntArray(STATES.size) { i ->
                val s = STATES[i]
                MaterialColors.layer(
                    surface.getColorForState(s, surface.defaultColor),
                    background.getColorForState(s, background.defaultColor),
                )
            }
        chip.chipBackgroundColor = ColorStateList(STATES, colors)
    }
}
