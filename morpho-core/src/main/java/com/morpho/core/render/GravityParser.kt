package com.morpho.core.render

import android.view.Gravity

/**
 * One place that turns a gravity value into Gravity flags. Accepts an Int (already flags),
 * a number string, or names joined by `|` such as `start|center_vertical`.
 */
@com.morpho.annot.MorphoInternalApi public object GravityParser {
    private val NAMES =
        mapOf(
            "top" to Gravity.TOP,
            "bottom" to Gravity.BOTTOM,
            "left" to Gravity.LEFT,
            "right" to Gravity.RIGHT,
            "center" to Gravity.CENTER,
            "center_horizontal" to Gravity.CENTER_HORIZONTAL,
            "center_vertical" to Gravity.CENTER_VERTICAL,
            "fill" to Gravity.FILL,
            "fill_horizontal" to Gravity.FILL_HORIZONTAL,
            "fill_vertical" to Gravity.FILL_VERTICAL,
            "clip_horizontal" to Gravity.CLIP_HORIZONTAL,
            "clip_vertical" to Gravity.CLIP_VERTICAL,
            "start" to Gravity.START,
            "end" to Gravity.END,
        )

    public fun parse(value: Any?): Int =
        when (value) {
            is Number -> value.toInt()
            is String -> value.toIntOrNull() ?: parseNames(value)
            else -> Gravity.NO_GRAVITY
        }

    private fun parseNames(s: String): Int {
        var flags = Gravity.NO_GRAVITY
        for (part in s.split('|')) flags = flags or (NAMES[part.trim().lowercase()] ?: 0)
        return flags
    }
}
