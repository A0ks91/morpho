package com.morpho.view.adapter

import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.module.material.R

/**
 * Picks the theme overlay for Material attrs that are only read in a view's constructor (no setter exists, and a
 * custom AttributeSet is ignored by obtainStyledAttributes). The overlays are plain style resources in this module, so no reflection.
 */
@com.morpho.annot.MorphoInternalApi public object ConstructionOverlays {
    /** BottomAppBar: addElevationShadow and removeEmbeddedFabElevation. 0 when the layout sets neither. */
    public fun bottomAppBar(bp: ViewBlueprint): Int {
        val shadow = bp.flag(Attr.S9_ADD_ELEVATION_SHADOW)
        val fab = bp.flag(Attr.S9_REMOVE_EMBEDDED_FAB_ELEVATION)
        return when {
            shadow == null && fab == null -> 0
            fab == null -> if (shadow == true) R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowtrue else R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowfalse
            shadow == null -> if (fab == true) R.style.ThemeOverlay_Morpho_BottomAppBar_FabElevationtrue else R.style.ThemeOverlay_Morpho_BottomAppBar_FabElevationfalse
            shadow && fab -> R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowtrue_FabElevationtrue
            shadow -> R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowtrue_FabElevationfalse
            fab -> R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowfalse_FabElevationtrue
            else -> R.style.ThemeOverlay_Morpho_BottomAppBar_Shadowfalse_FabElevationfalse
        }
    }

    /** NavigationRailView: scrollingEnabled. */
    public fun rail(bp: ViewBlueprint): Int =
        when (bp.flag(Attr.S9_SCROLLING_ENABLED)) {
            null -> 0
            true -> R.style.ThemeOverlay_Morpho_NavigationRail_Scrollingtrue
            false -> R.style.ThemeOverlay_Morpho_NavigationRail_Scrollingfalse
        }
}
