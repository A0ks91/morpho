package com.morpho.core.util

import android.view.View
import android.graphics.Color
import android.graphics.drawable.ColorDrawable

/**
 * Extension to check if a view is truly opaque and covers its entire bounds.
 */
@com.morpho.annot.MorphoInternalApi public val View.isTrulyOpaque: Boolean
    get() {
        if (visibility != View.VISIBLE || alpha < 1.0f) return false
        val bg = background
        if (bg is ColorDrawable) {
            return Color.alpha(bg.color) == 255
        }
        return isOpaque
    }
