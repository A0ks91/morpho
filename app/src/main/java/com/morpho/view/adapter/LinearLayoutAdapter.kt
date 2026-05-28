package com.morpho.view.adapter

import android.content.Context
import android.widget.LinearLayout
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class LinearLayoutAdapter : ViewAdapter<LinearLayout> {
    override fun createView(context: Context): LinearLayout {
        return LinearLayout(context)
    }

    override fun applyAttributes(view: LinearLayout, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        view.orientation = blueprint.getIntAttr(Attr.ORIENTATION, -1).let {
            if (it != -1) it
            else {
                val s = blueprint.getStringAttr(Attr.ORIENTATION)
                if (s.equals("vertical", ignoreCase = true)) LinearLayout.VERTICAL
                else LinearLayout.HORIZONTAL
            }
        }

        view.gravity = blueprint.getIntAttr(Attr.GRAVITY, -1).let {
            if (it != -1) it
            else parseGravity(blueprint.getStringAttr(Attr.GRAVITY) ?: "")
        }
    }

    private fun parseGravity(value: String): Int = when {
        value.equals("top", ignoreCase = true) -> android.view.Gravity.TOP
        value.equals("bottom", ignoreCase = true) -> android.view.Gravity.BOTTOM
        value.equals("left", ignoreCase = true) -> android.view.Gravity.LEFT
        value.equals("right", ignoreCase = true) -> android.view.Gravity.RIGHT
        value.equals("center", ignoreCase = true) -> android.view.Gravity.CENTER
        value.equals("center_horizontal", ignoreCase = true) -> android.view.Gravity.CENTER_HORIZONTAL
        value.equals("center_vertical", ignoreCase = true) -> android.view.Gravity.CENTER_VERTICAL
        value.equals("fill", ignoreCase = true) -> android.view.Gravity.FILL
        value.equals("fill_horizontal", ignoreCase = true) -> android.view.Gravity.FILL_HORIZONTAL
        value.equals("fill_vertical", ignoreCase = true) -> android.view.Gravity.FILL_VERTICAL
        value.equals("clip_horizontal", ignoreCase = true) -> android.view.Gravity.CLIP_HORIZONTAL
        value.equals("clip_vertical", ignoreCase = true) -> android.view.Gravity.CLIP_VERTICAL
        value.equals("start", ignoreCase = true) -> android.view.Gravity.START
        value.equals("end", ignoreCase = true) -> android.view.Gravity.END
        else -> android.view.Gravity.NO_GRAVITY
    }
}
