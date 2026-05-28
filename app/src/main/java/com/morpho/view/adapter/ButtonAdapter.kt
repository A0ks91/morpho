package com.morpho.view.adapter

import android.content.Context
import android.widget.Button
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class ButtonAdapter : ViewAdapter<Button> {
    override fun createView(context: Context): Button {
        return Button(context)
    }

    override fun applyAttributes(view: Button, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        view.text = blueprint.getStringAttr(Attr.TEXT) ?: ""

        val textSize = blueprint.getFloatAttr(Attr.TEXT_SIZE)
        if (textSize != 0f) view.textSize = textSize

        val textColor = blueprint.getIntAttr(Attr.TEXT_COLOR)
        if (textColor != 0) view.setTextColor(textColor)
    }

    override fun reset(view: Button) {
        view.text = ""
        view.textSize = 14f
    }
}
