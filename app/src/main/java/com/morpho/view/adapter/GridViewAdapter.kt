package com.morpho.view.adapter

import android.content.Context
import android.widget.GridView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class GridViewAdapter : ViewAdapter<GridView> {
    override fun createView(context: Context): GridView = GridView(context)
    override fun applyAttributes(view: GridView, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyAll(view, blueprint, AttrHandler { v, attrId, value, _ ->
            val gv = v as GridView
            when (attrId) {
                Attr.NUM_COLUMNS -> gv.numColumns = value
                Attr.HORIZONTAL_SPACING -> gv.horizontalSpacing = value
                Attr.VERTICAL_SPACING -> gv.verticalSpacing = value
                Attr.STRETCH_MODE -> gv.stretchMode = value
                Attr.COLUMN_WIDTH -> gv.columnWidth = value
            }
        })
    }
    override fun reset(view: GridView) {
        MorphoTags.setBlueprintId(view, null); MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0); view.removeAllViews()
    }
}
