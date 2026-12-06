package com.morpho.view.adapter

import android.content.Context
import android.widget.Button
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame

@com.morpho.annot.MorphoInternalApi public class ButtonAdapter : ViewAdapter<Button>, TableDrivenAdapter {
    override fun createView(context: Context): Button = Button(context)

    override fun applyAttributes(
        view: Button,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        TextViewAdapter.applyText(view, frame)
    }

    override fun attrTableIds(): IntArray = TextAttributes.ids()

}
