package com.morpho.view.adapter

import android.content.Context
import android.widget.LinearLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class LinearLayoutAdapter : ViewAdapter<LinearLayout> {
    private companion object {
        val ORIENTATION_MAP =
            mapOf(
                "vertical" to LinearLayout.VERTICAL,
                "horizontal" to LinearLayout.HORIZONTAL,
            )
    }

    override fun createView(context: Context): LinearLayout = LinearLayout(context)

    override fun applyAttributes(
        view: LinearLayout,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        val orientation =
            blueprint.getIntAttr(Attr.ORIENTATION, -1).let {
                if (it != -1) {
                    it
                } else {
                    parseOrientation(blueprint.getStringAttr(Attr.ORIENTATION) ?: "")
                }
            }
        // AppBarLayout is always vertical and throws on a horizontal orientation (the default here).
        if (!isVerticalOnly(view)) view.orientation = orientation

        view.gravity =
            blueprint.getIntAttr(Attr.GRAVITY, -1).let {
                if (it != -1) {
                    it
                } else {
                    com.morpho.core.render.GravityParser
                        .parse(blueprint.getStringAttr(Attr.GRAVITY))
                }
            }
    }

    private fun parseOrientation(value: String): Int = ORIENTATION_MAP[value.lowercase()] ?: LinearLayout.HORIZONTAL
}

/** True for a LinearLayout subclass that is always vertical and throws on a horizontal orientation (Material's AppBarLayout). Matched by class name so core needs no Material dependency. */
private fun isVerticalOnly(view: LinearLayout): Boolean {
    var c: Class<*>? = view.javaClass
    while (c != null && c != LinearLayout::class.java) {
        if (c.name == "com.google.android.material.appbar.AppBarLayout") return true
        c = c.superclass
    }
    return false
}
