package com.morpho.view.adapter

import android.content.Context
import android.widget.ImageView
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

class ImageViewAdapter : ViewAdapter<ImageView> {
    private companion object {
        // Static map for O(1) scaleType lookup - avoids iterating enum values
        private val SCALE_TYPE_MAP = ImageView.ScaleType.values().associateBy { it.name.lowercase() }
    }

    override fun createView(context: Context): ImageView {
        return ImageView(context)
    }

    override fun applyAttributes(view: ImageView, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        val src = blueprint.getIntAttr(Attr.SRC)
        if (src != 0) view.setImageResource(src)

        val scaleTypeName = blueprint.getStringAttr(Attr.SCALE_TYPE)
        scaleTypeName?.let { name ->
            SCALE_TYPE_MAP[name.lowercase()]?.let { view.scaleType = it }
        }
    }
}
