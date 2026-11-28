package com.morpho.view.adapter

import android.content.Context
import android.widget.GridLayout
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class GridLayoutAdapter : ViewAdapter<GridLayout> {
    override fun createView(context: Context): GridLayout = GridLayout(context)

    override fun applyAttributes(
        view: GridLayout,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val gl = v as GridLayout
                when (attrId) {
                    Attr.GRID_COLUMN_COUNT -> gl.columnCount = value
                    Attr.GRID_ROW_COUNT -> gl.rowCount = value
                    Attr.GRID_ALIGNMENT_MODE -> gl.alignmentMode = value
                    Attr.USE_DEFAULT_MARGINS -> gl.useDefaultMargins = value == 1
                }
            },
        )
    }

    override fun reset(view: GridLayout) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.columnCount = 0
        view.rowCount = 0
        view.removeAllViews()
    }
}
