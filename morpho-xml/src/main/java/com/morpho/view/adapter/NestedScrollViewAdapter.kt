package com.morpho.view.adapter

import android.content.Context
import androidx.core.widget.NestedScrollView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class NestedScrollViewAdapter : ViewAdapter<NestedScrollView> {
    override fun createView(context: Context): NestedScrollView = NestedScrollView(context)

    override fun applyAttributes(
        view: NestedScrollView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        view.setFillViewport(blueprint.getBooleanAttr(Attr.FILL_VIEWPORT))
        // Default must stay true: getBooleanAttr defaults to false, and
        // unconditionally applying it silently disabled nested scrolling on
        // every NestedScrollView (deep review D20).
        view.isNestedScrollingEnabled = blueprint.getBooleanAttr(Attr.NESTED_SCROLLING_ENABLED, true)
    }
}
