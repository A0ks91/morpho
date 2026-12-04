package com.morpho.view.adapter

import android.content.Context
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Adapter for plain TextView; the text handling is shared with every TextView subclass. */
@com.morpho.annot.MorphoInternalApi public open class TextViewAdapter : ViewAdapter<TextView>, TableDrivenAdapter {
    override fun createView(context: Context): TextView = TextView(context)

    override fun applyAttributes(
        view: TextView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        applyText(view, blueprint)
    }

    override fun attrTableIds(): IntArray = TextAttributes.ids()

    override fun reset(view: TextView) {
        view.text = ""
        view.textSize = 14f
        view.setTextColor(0xFF000000.toInt())
    }

    public companion object {
        /** Text, size, color and the extended text attributes. */
        @com.morpho.annot.MorphoInternalApi public fun applyText(
            view: TextView,
            bp: ViewBlueprint,
        ) {
            view.text = bp.string(Attr.TEXT) ?: ""
            val textSize = bp.getFloatAttr(Attr.TEXT_SIZE)
            if (textSize != 0f) view.textSize = textSize
            val textColor = bp.getIntAttr(Attr.TEXT_COLOR)
            if (textColor != 0) view.setTextColor(textColor)
            // Edit fields carry `editable` too; everything else uses the shared text table.
            if (view is android.widget.EditText) TextAttributes.applyToEditText(view, bp) else TextAttributes.apply(view, bp)
        }
    }
}
