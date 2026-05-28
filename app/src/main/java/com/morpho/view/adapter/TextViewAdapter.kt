package com.morpho.view.adapter

import android.content.Context
import android.widget.TextView
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class TextViewAdapter : ViewAdapter<TextView> {
    override fun createView(context: Context): TextView {
        return TextView(context)
    }

    override fun applyAttributes(view: TextView, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        view.text = blueprint.getStringAttr(Attr.TEXT) ?: ""

        val textSize = blueprint.getFloatAttr(Attr.TEXT_SIZE)
        if (textSize != 0f) view.textSize = textSize

        val textColor = blueprint.getIntAttr(Attr.TEXT_COLOR)
        if (textColor != 0) view.setTextColor(textColor)
    }

    override fun reset(view: TextView) {
        view.text = ""
        view.textSize = 14f
        view.setTextColor(0xFF000000.toInt())
    }
}
