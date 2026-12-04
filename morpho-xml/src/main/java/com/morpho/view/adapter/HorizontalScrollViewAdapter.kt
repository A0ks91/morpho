package com.morpho.view.adapter

import android.content.Context
import android.widget.HorizontalScrollView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint

/** Adapter for HorizontalScrollView: common attributes only. */
@com.morpho.annot.MorphoInternalApi public class HorizontalScrollViewAdapter : ViewAdapter<HorizontalScrollView> {
    override fun createView(context: Context): HorizontalScrollView = HorizontalScrollView(context)

    override fun applyAttributes(
        view: HorizontalScrollView,
        blueprint: ViewBlueprint,
    ) {
        // Shared view properties first.
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }

    override fun reset(view: HorizontalScrollView) {
        // Clear the previous binding.
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        // No stale children.
        view.removeAllViews()
    }
}
