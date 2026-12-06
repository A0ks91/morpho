package com.morpho.view.adapter

import android.content.Context
import android.widget.HorizontalScrollView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame

/** Adapter for HorizontalScrollView: common attributes only. */
@com.morpho.annot.MorphoInternalApi public class HorizontalScrollViewAdapter : ViewAdapter<HorizontalScrollView> {
    override fun createView(context: Context): HorizontalScrollView = HorizontalScrollView(context)

    override fun applyAttributes(
        view: HorizontalScrollView,
        frame: ViewFrame,
    ) {
        // Shared view properties first.
        ViewPropertyApplier.applyCommonAttributes(view, frame)
    }

}
