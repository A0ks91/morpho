package com.morpho.view.adapter

import android.view.View

/**
 * What a view was created with, for the attributes whose row only runs when a layout sets them.
 *
 * A pooled view is handed to a different layout, and a layout that leaves `orientation`, `gravity` or a
 * switch's `textOn` out never runs the row that would set them, so the view would keep the previous
 * layout's value. Each adapter records what its views were created with and puts those values back when
 * the view goes to the pool. The record belongs to the view, not to the adapter, so a subclass keeps its
 * own defaults: ButtonBarLayout starts vertical where a plain LinearLayout starts horizontal.
 */
@com.morpho.annot.MorphoInternalApi public object CreatedDefaults {
    private const val TAG = 0x4C41594F

    /** Records [values] from a freshly created view. The first capture wins, so a recycled view keeps its own record. */
    public fun capture(
        view: View,
        values: Any,
    ) {
        if (view.getTag(TAG) == null) view.setTag(TAG, values)
    }

    /** The record captured for this view, or null when nothing captured one. */
    public fun get(view: View): Any? = view.getTag(TAG)

    /** The two layout values a layout view starts with. */
    public class OrientationAndGravity(
        public val orientation: Int,
        public val gravity: Int,
    )

    /** The gravity a view that only takes gravity starts with. */
    public class Gravity(
        public val flags: Int,
    )

    /** The orientation a view that only takes orientation starts with. */
    public class Orientation(
        public val value: Int,
    )

    /** The grid counts a grid layout starts with. */
    public class Grid(
        public val columns: Int,
        public val rows: Int,
    )

    /** Whether a view started out checkable. */
    public class Checkable(
        public val value: Boolean,
    )

    /** Whether a refresh layout started out refreshing. */
    public class Refreshing(
        public val value: Boolean,
    )

    /** The elevation a view starts with. */
    public class Elevation(
        public val value: Float,
    )
}
