package com.morpho.view.adapter
import android.annotation.SuppressLint

import android.content.Context
import com.google.android.material.navigationrail.NavigationRailFrameLayout
import com.google.android.material.navigationrail.NavigationRailView

/**
 * NavigationRailView reads contentMarginTop and scrollingEnabled in its constructor but hands both to its content container,
 * whose setters are public. Setting them there does exactly what the constructor does, so no theme overlay is needed.
 */
// Reads Material's navigation-rail defaults by resource name: there is no public API for them.
@SuppressLint("DiscouragedApi")
@com.morpho.annot.MorphoInternalApi public object RailContent {
    /** The container that holds the menu (and header). */
    public fun container(rail: NavigationRailView): NavigationRailFrameLayout? = (rail.menuView as? android.view.View)?.parent as? NavigationRailFrameLayout

    /** What the rail was built with when the layout does not say: the theme's navigationRailStyle value, else Material's own default (used to restore a reused view). */
    public fun defaultMarginTop(rail: NavigationRailView): Int {
        val c = rail.context
        val fallback = dimen(c, "mtrl_navigation_rail_margin")
        return styleValue(c, "contentMarginTop") { ta, i -> ta.getDimensionPixelSize(i, fallback) } ?: fallback
    }

    public fun defaultScrolling(rail: NavigationRailView): Boolean = styleValue(rail.context, "scrollingEnabled") { ta, i -> ta.getBoolean(i, false) } ?: false

    private fun dimen(
        c: Context,
        name: String,
    ): Int = c.resources.getIdentifier(name, "dimen", c.packageName).let { if (it == 0) 0 else c.resources.getDimensionPixelSize(it) }

    private inline fun <T> styleValue(
        c: Context,
        name: String,
        read: (android.content.res.TypedArray, Int) -> T,
    ): T? {
        val attr = c.resources.getIdentifier(name, "attr", c.packageName)
        val styleAttr = c.resources.getIdentifier("navigationRailStyle", "attr", c.packageName)
        if (attr == 0) return null
        val ta = c.theme.obtainStyledAttributes(null, intArrayOf(attr), styleAttr, 0)
        return try {
            if (ta.hasValue(0)) read(ta, 0) else null
        } finally {
            ta.recycle()
        }
    }
}
