package com.morpho.view.adapter

import android.content.Context
import android.widget.ImageView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ImageViewAdapter : ViewAdapter<ImageView> {
    private companion object {
        // Static map for O(1) scaleType lookup - avoids iterating enum values
        private val SCALE_TYPE_MAP = ImageView.ScaleType.values().associateBy { it.name.replace("_", "").lowercase() }
    }

    override fun createView(context: Context): ImageView = ImageView(context)

    override fun applyAttributes(
        view: ImageView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)

        val src = blueprint.getIntAttr(Attr.SRC)
        if (src != 0) view.setImageResource(src)

        // adjustViewBounds first: setAdjustViewBounds(true) resets the scale type to FIT_CENTER.
        blueprint.flag(Attr.ADJUST_VIEW_BOUNDS)?.let { view.adjustViewBounds = it }
        // string(): scaleType is stored as a string, which getStringAttr (sparse store only) never saw.
        blueprint.string(Attr.SCALE_TYPE)?.let { name ->
            SCALE_TYPE_MAP[name.replace("_", "").lowercase()]?.let { view.scaleType = it }
        }
        blueprint.colorStateList(Attr.TINT)?.let { view.imageTintList = it }
        blueprint.flag(Attr.CROP_TO_PADDING)?.let { view.cropToPadding = it }
        blueprint.intOrNull(Attr.MAX_WIDTH)?.let { view.maxWidth = it }
        blueprint.intOrNull(Attr.MAX_HEIGHT)?.let { view.maxHeight = it }
    }
}
