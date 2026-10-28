package com.morpho.view.adapter

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class LinearLayoutAdapter : ViewAdapter<LinearLayout> {
    private companion object {
        // Static map for O(1) gravity lookup - avoids multiple string comparisons
        val GRAVITY_MAP = mapOf(
            "top" to Gravity.TOP,
            "bottom" to Gravity.BOTTOM,
            "left" to Gravity.LEFT,
            "right" to Gravity.RIGHT,
            "center" to Gravity.CENTER,
            "center_horizontal" to Gravity.CENTER_HORIZONTAL,
            "center_vertical" to Gravity.CENTER_VERTICAL,
            "fill" to Gravity.FILL,
            "fill_horizontal" to Gravity.FILL_HORIZONTAL,
            "fill_vertical" to Gravity.FILL_VERTICAL,
            "clip_horizontal" to Gravity.CLIP_HORIZONTAL,
            "clip_vertical" to Gravity.CLIP_VERTICAL,
            "start" to Gravity.START,
            "end" to Gravity.END
        )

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

        view.orientation = blueprint.getIntAttr(Attr.ORIENTATION, -1).let {
            if (it != -1) it
            else parseOrientation(blueprint.getStringAttr(Attr.ORIENTATION) ?: "")
        }

        view.gravity = blueprint.getIntAttr(Attr.GRAVITY, -1).let {
            if (it != -1) it
            else parseGravity(blueprint.getStringAttr(Attr.GRAVITY) ?: "")
        }
    }

    private fun parseGravity(value: String): Int = GRAVITY_MAP[value.lowercase()] ?: Gravity.NO_GRAVITY

    private fun parseOrientation(value: String): Int =
        ORIENTATION_MAP[value.lowercase()] ?: LinearLayout.HORIZONTAL
}
