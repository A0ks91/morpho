package com.morpho.view.adapter

import android.content.Context
import android.widget.HorizontalScrollView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint

/**
 * View adapter for [android.widget.HorizontalScrollView] that maps server-driven blueprint attributes
 * to native HorizontalScrollView properties.
 *
 * This adapter handles only common view properties (visibility, alpha, background, padding)
 * via [ViewPropertyApplier.applyCommonAttributes]. Horizontal-scroll-specific attributes
 * (scrollbars, fillViewport, etc.) can be added as the server-driven UI schema evolves.
 *
 * This adapter is registered in the morpho view factory under the "HorizontalScrollView" type key
 * and is used whenever the server-driven UI tree contains a horizontally scrollable container node.
 *
 * @see ViewAdapter
 * @see ViewPropertyApplier
 */
@com.morpho.annot.MorphoInternalApi public class HorizontalScrollViewAdapter : ViewAdapter<HorizontalScrollView> {
    /**
     * Creates a new [HorizontalScrollView] instance with the given context.
     *
     * @param context The Android [Context] used to instantiate the HorizontalScrollView.
     * @return A new, uninitialized [HorizontalScrollView].
     */
    override fun createView(context: Context): HorizontalScrollView = HorizontalScrollView(context)

    /**
     * Applies blueprint attributes to the [HorizontalScrollView].
     *
     * Delegates entirely to [ViewPropertyApplier.applyCommonAttributes] to handle shared view
     * properties (visibility, alpha, background, padding). Horizontal-scroll-specific attributes
     * can be added here as needed.
     *
     * @param view The [HorizontalScrollView] to configure.
     * @param blueprint The blueprint containing attribute values to apply.
     */
    override fun applyAttributes(
        view: HorizontalScrollView,
        blueprint: ViewBlueprint,
    ) {
        /** Apply shared view properties: visibility, alpha, background, padding. */
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }

    /**
     * Resets the [HorizontalScrollView] to its default state for safe reuse from a view pool.
     *
     * Clears morpho tags (blueprint ID, interaction data, state checksum) and removes all
     * child views to prevent stale children from previous bindings.
     *
     * @param view The [HorizontalScrollView] to reset.
     */
    override fun reset(view: HorizontalScrollView) {
        /** Clear morpho tags (blueprint ID, interaction data, state checksum) from the previous binding. */
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        /** Remove all child views to prevent stale children. */
        view.removeAllViews()
    }
}
