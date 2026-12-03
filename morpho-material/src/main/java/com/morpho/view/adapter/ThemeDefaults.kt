package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.R

/**
 * The value a Material view's constructor took from its default style, for attrs the view keeps but cannot give back
 * (hint, prefix, suffix, error and helper text appearances, collapsing toolbar appearances and colors, the navigation
 * item appearance). Morpho creates these views with no XML attributes, so what the constructor read is exactly what the
 * theme and default style say; reading it the same way gives the original for a reset to put back.
 */
@com.morpho.annot.MorphoInternalApi public object ThemeDefaults {
    /** The style resource id the default style gives for [index] of [styleable], or null when there is none. */
    @com.morpho.annot.MorphoInternalApi public fun style(
        context: Context,
        defStyleAttr: Int,
        defStyleRes: Int,
        styleable: IntArray,
        index: Int,
    ): Int? {
        val ta = context.obtainStyledAttributes(null, styleable, defStyleAttr, defStyleRes)
        return try {
            ta.getResourceId(index, 0).takeIf { it != 0 }
        } finally {
            ta.recycle()
        }
    }

    @com.morpho.annot.MorphoInternalApi public fun til(
        context: Context,
        index: Int,
    ): Int? = style(context, R.attr.textInputStyle, R.style.Widget_Design_TextInputLayout, R.styleable.TextInputLayout, index)

    @com.morpho.annot.MorphoInternalApi public fun ctl(
        context: Context,
        index: Int,
    ): Int? = style(context, R.attr.collapsingToolbarLayoutStyle, R.style.Widget_Design_CollapsingToolbar, R.styleable.CollapsingToolbarLayout, index)

    /** A collapsing toolbar title color: the explicit color of the default style, else the color of the default appearance. */
    @com.morpho.annot.MorphoInternalApi public fun ctlColor(
        context: Context,
        colorIndex: Int,
        appearanceIndex: Int,
    ): ColorStateList? {
        val ta = context.obtainStyledAttributes(null, R.styleable.CollapsingToolbarLayout, R.attr.collapsingToolbarLayoutStyle, R.style.Widget_Design_CollapsingToolbar)
        try {
            if (ta.hasValue(colorIndex)) return ta.getColorStateList(colorIndex)
        } finally {
            ta.recycle()
        }
        val appearance = ctl(context, appearanceIndex) ?: return null
        return com.google.android.material.resources.TextAppearance(context, appearance).textColor
    }

    @com.morpho.annot.MorphoInternalApi public fun navigationItem(context: Context): Int? =
        style(context, R.attr.navigationViewStyle, R.style.Widget_Design_NavigationView, R.styleable.NavigationView, R.styleable.NavigationView_itemTextAppearance)

    /** An appcompat toolbar appearance: the toolbar style's value for [index], or null when the theme sets none. */
    @com.morpho.annot.MorphoInternalApi public fun toolbar(
        context: Context,
        index: Int,
    ): Int? = style(context, androidx.appcompat.R.attr.toolbarStyle, 0, androidx.appcompat.R.styleable.Toolbar, index)

    /**
     * The FAB's original max image size: the default style's value, else 0, which is the constructor's own default
     * (0 means the size derives from the FAB size, so 0 restores it).
     */
    @com.morpho.annot.MorphoInternalApi public fun fabMaxImageSize(context: Context): Int {
        val ta =
            context.obtainStyledAttributes(
                null,
                R.styleable.FloatingActionButton,
                R.attr.floatingActionButtonStyle,
                R.style.Widget_MaterialComponents_FloatingActionButton,
            )
        return try {
            ta.getDimensionPixelSize(R.styleable.FloatingActionButton_maxImageSize, 0)
        } finally {
            ta.recycle()
        }
    }

    /**
     * Whether the bar's active label is bold, read the way the constructor reads it (default style, then true).
     * Null for a bar kind with no known default style, which the row treats as "cannot be restored".
     */
    @com.morpho.annot.MorphoInternalApi public fun navbarActiveBold(v: com.google.android.material.navigation.NavigationBarView): Boolean? {
        val style: Pair<Int, Int> =
            when (v) {
                is com.google.android.material.bottomnavigation.BottomNavigationView ->
                    R.attr.bottomNavigationStyle to R.style.Widget_Design_BottomNavigationView
                is com.google.android.material.navigationrail.NavigationRailView ->
                    R.attr.navigationRailStyle to R.style.Widget_MaterialComponents_NavigationRailView
                else -> return null
            }
        val ta = v.context.obtainStyledAttributes(null, R.styleable.NavigationBarView, style.first, style.second)
        return try {
            ta.getBoolean(R.styleable.NavigationBarView_itemTextAppearanceActiveBoldEnabled, true)
        } finally {
            ta.recycle()
        }
    }
}
