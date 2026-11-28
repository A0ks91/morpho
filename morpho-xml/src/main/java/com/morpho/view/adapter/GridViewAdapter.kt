package com.morpho.view.adapter

import android.content.Context
import android.widget.GridView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class GridViewAdapter : ViewAdapter<GridView> {
    override fun createView(context: Context): GridView = GridView(context)

    override fun applyAttributes(
        view: GridView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.intOrNull(Attr.NUM_COLUMNS)?.let { view.numColumns = it }
        blueprint.intOrNull(Attr.HORIZONTAL_SPACING)?.let { view.horizontalSpacing = it }
        blueprint.intOrNull(Attr.VERTICAL_SPACING)?.let { view.verticalSpacing = it }
        blueprint.intOrNull(Attr.STRETCH_MODE)?.let { view.stretchMode = it }
        blueprint.intOrNull(Attr.COLUMN_WIDTH)?.let { view.columnWidth = it }
    }

    override fun reset(view: GridView) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.removeAllViews()
    }
}
