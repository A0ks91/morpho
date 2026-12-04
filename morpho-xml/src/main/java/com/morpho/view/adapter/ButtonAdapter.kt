package com.morpho.view.adapter

import android.content.Context
import android.widget.Button
import com.morpho.core.parser.ViewBlueprint

@com.morpho.annot.MorphoInternalApi public class ButtonAdapter : ViewAdapter<Button>, TableDrivenAdapter {
    override fun createView(context: Context): Button = Button(context)

    override fun applyAttributes(
        view: Button,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        TextViewAdapter.applyText(view, blueprint)
    }

    override fun attrTableIds(): IntArray = TextAttributes.ids()

    override fun reset(view: Button) {
        view.text = ""
        view.textSize = 14f
    }
}
