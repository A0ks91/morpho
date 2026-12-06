package com.morpho.view.adapter

import android.content.Context
import android.widget.ScrollView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame

@com.morpho.annot.MorphoInternalApi public class ScrollViewAdapter : ViewAdapter<ScrollView> {
    override fun createView(context: Context): ScrollView = ScrollView(context)

    override fun applyAttributes(
        view: ScrollView,
        frame: ViewFrame,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, frame)
    }
}
