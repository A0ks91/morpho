package com.morpho.view.adapter

import android.content.Context
import android.widget.LinearLayout
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class LinearLayoutAdapter : ViewAdapter<LinearLayout> {
    private companion object {
        val ORIENTATION_MAP = mapOf(
            "vertical" to LinearLayout.VERTICAL,
            "horizontal" to LinearLayout.HORIZONTAL
        )
    }

    override fun createView(context: Context): LinearLayout {
        return LinearLayout(context)
    }

    override fun applyAttributes(view: LinearLayout, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        val orientation = blueprint.getIntAttr(Attr.ORIENTATION, -1).let {
            if (it != -1) it
            else parseOrientation(blueprint.getStringAttr(Attr.ORIENTATION) ?: "")
        }
        // AppBarLayout is always vertical and throws on a horizontal orientation (the default here).
        if (view !is com.google.android.material.appbar.AppBarLayout) view.orientation = orientation

        view.gravity = blueprint.getIntAttr(Attr.GRAVITY, -1).let {
            if (it != -1) it
            else com.morpho.core.render.GravityParser.parse(blueprint.getStringAttr(Attr.GRAVITY))
        }
    }

    private fun parseOrientation(value: String): Int =
        ORIENTATION_MAP[value.lowercase()] ?: LinearLayout.HORIZONTAL
}
