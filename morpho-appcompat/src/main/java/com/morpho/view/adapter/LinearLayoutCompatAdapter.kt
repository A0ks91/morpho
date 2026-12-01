package com.morpho.view.adapter

import android.content.Context

/** LinearLayoutCompat is not a LinearLayout subclass, so it gets its own orientation and gravity handling. */
@com.morpho.annot.MorphoInternalApi public class LinearLayoutCompatAdapter : ViewAdapter<androidx.appcompat.widget.LinearLayoutCompat> {
    override fun createView(context: Context): androidx.appcompat.widget.LinearLayoutCompat =
        androidx.appcompat.widget.LinearLayoutCompat(context)

    override fun applyAttributes(
        view: androidx.appcompat.widget.LinearLayoutCompat,
        blueprint: com.morpho.core.parser.ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.string(com.morpho.core.render.Attr.ORIENTATION)?.let {
            view.orientation =
                if (it.trim().equals("vertical", true) || it.trim() == "1")
                    androidx.appcompat.widget.LinearLayoutCompat.VERTICAL
                else
                    androidx.appcompat.widget.LinearLayoutCompat.HORIZONTAL
        }
        blueprint.string(com.morpho.core.render.Attr.GRAVITY)?.let {
            view.gravity =
                com.morpho.core.render.GravityParser
                    .parse(it)
        }
    }
}
