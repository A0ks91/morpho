package com.morpho.view.adapter

import android.content.Context
import android.widget.ImageView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ImageViewAdapter : ViewAdapter<ImageView>, TableDrivenAdapter {
    private companion object {
        // Static map for O(1) scaleType lookup - avoids iterating enum values
        private val SCALE_TYPE_MAP = ImageView.ScaleType.values().associateBy { it.name.replace("_", "").lowercase() }

        /** Built on first use, cached; a racing build writes the same content, so no lock. */
        @Volatile private var table: Array<AttrRow?>? = null

        /** string(): scaleType is stored as a string, which getStringAttr (sparse store only) never saw. */
        private fun applyScaleType(
            iv: ImageView,
            bp: ViewFrame,
        ) {
            bp.string(Attr.SCALE_TYPE)?.let { name ->
                SCALE_TYPE_MAP[name.replace("_", "").lowercase()]?.let { iv.scaleType = it }
            }
        }

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.SRC to AttrRow { view, bp ->
                        val src = bp.getIntAttr(Attr.SRC)
                        if (src != 0) {
                            (view as ImageView).setImageResource(src)
                            // Remember where the drawable came from, so saved state keeps the id
                            // instead of the drawable (ImageViewSerializer reads this tag).
                            view.setTag(com.morpho.core.state.ViewStateRegistry.IMAGE_SRC_TAG, src)
                        }
                    },
                    // setAdjustViewBounds(true) resets the scale type to FIT_CENTER, so whichever of
                    // these two rows runs last must leave the declared scale type in place.
                    Attr.ADJUST_VIEW_BOUNDS to AttrRow { view, bp ->
                        val iv = view as ImageView
                        bp.flag(Attr.ADJUST_VIEW_BOUNDS)?.let { iv.adjustViewBounds = it }
                        applyScaleType(iv, bp)
                    },
                    Attr.SCALE_TYPE to AttrRow { view, bp ->
                        val iv = view as ImageView
                        bp.flag(Attr.ADJUST_VIEW_BOUNDS)?.let { iv.adjustViewBounds = it }
                        applyScaleType(iv, bp)
                    },
                    Attr.TINT to AttrRow { view, bp ->
                        bp.colorStateList(Attr.TINT)?.let { (view as ImageView).imageTintList = it }
                    },
                    Attr.CROP_TO_PADDING to AttrRow { view, bp ->
                        bp.flag(Attr.CROP_TO_PADDING)?.let { (view as ImageView).cropToPadding = it }
                    },
                    Attr.MAX_WIDTH to AttrRow { view, bp ->
                        bp.intOrNull(Attr.MAX_WIDTH)?.let { (view as ImageView).maxWidth = it }
                    },
                    Attr.MAX_HEIGHT to AttrRow { view, bp ->
                        bp.intOrNull(Attr.MAX_HEIGHT)?.let { (view as ImageView).maxHeight = it }
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())

    override fun createView(context: Context): ImageView = ImageView(context)

    override fun applyAttributes(
        view: ImageView,
        frame: ViewFrame,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, frame)
        AttrTable.apply(table(), view, frame)
    }
}
