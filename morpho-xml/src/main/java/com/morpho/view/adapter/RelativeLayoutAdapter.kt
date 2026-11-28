package com.morpho.view.adapter

import android.content.Context

/** RelativeLayout: common attrs plus `gravity`. Child rules (alignParent*, toLeftOf...) live in the layout-params factory. */
@com.morpho.annot.MorphoInternalApi public class RelativeLayoutAdapter : ViewAdapter<android.widget.RelativeLayout> {
    override fun createView(context: Context): android.widget.RelativeLayout = android.widget.RelativeLayout(context)

    override fun applyAttributes(
        view: android.widget.RelativeLayout,
        blueprint: com.morpho.core.parser.ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.string(com.morpho.core.render.Attr.GRAVITY)?.let {
            view.gravity =
                com.morpho.core.render.GravityParser
                    .parse(it)
        }
    }
}
