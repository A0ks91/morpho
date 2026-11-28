package com.morpho.view.adapter

import android.content.Context
import android.widget.ScrollView
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

@com.morpho.annot.MorphoInternalApi public class ScrollViewAdapter : ViewAdapter<ScrollView> {
    override fun createView(context: Context): ScrollView {
        return ScrollView(context)
    }

    override fun applyAttributes(view: ScrollView, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)
    }
}
