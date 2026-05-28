package com.morpho.view.adapter

import android.content.Context
import android.widget.ImageView
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class ImageViewAdapter : ViewAdapter<ImageView> {
    override fun createView(context: Context): ImageView {
        return ImageView(context)
    }

    override fun applyAttributes(view: ImageView, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        val src = blueprint.getIntAttr(Attr.SRC)
        if (src != 0) view.setImageResource(src)

        val scaleTypeName = blueprint.getStringAttr(Attr.SCALE_TYPE)
        if (scaleTypeName != null) {
            for (st in ImageView.ScaleType.values()) {
                if (st.name.equals(scaleTypeName, ignoreCase = true)) {
                    view.scaleType = st
                    break
                }
            }
        }
    }
}
