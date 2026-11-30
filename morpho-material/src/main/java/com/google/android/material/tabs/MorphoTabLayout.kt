package com.google.android.material.tabs

import android.content.Context

/**
 * A TabLayout that can cap the width of each tab. Material recomputes its package-private `tabMaxWidth` on every measure, so
 * writing the field does not stick; the tab views ask `getTabMaxWidth()` while they measure, and that package-private method
 * can be overridden from a class in Material's own package (plain Kotlin, no reflection).
 */
@com.morpho.annot.MorphoInternalApi public class MorphoTabLayout(
    context: Context,
) : TabLayout(context) {
    /** Cap in pixels, or -1 to keep Material's own value. */
    @com.morpho.annot.MorphoInternalApi public var maxTabWidthPx: Int = -1
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    /**
     * Only reached when the Material version in use has this method (built and tested against 1.14.0). On a version without it
     * Material never calls this, so `tabMaxWidth` has no effect there and nothing fails; the NoSuchMethodError guard covers a
     * direct call.
     */
    override fun getTabMaxWidth(): Int =
        if (maxTabWidthPx >= 0) {
            maxTabWidthPx
        } else {
            try {
                super.getTabMaxWidth()
            } catch (e: NoSuchMethodError) {
                0
            }
        }
}
