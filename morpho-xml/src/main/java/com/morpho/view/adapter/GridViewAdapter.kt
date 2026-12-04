package com.morpho.view.adapter

import android.content.Context
import android.widget.GridView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class GridViewAdapter : ViewAdapter<GridView>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.NUM_COLUMNS to AttrRow { v, bp -> bp.intOrNull(Attr.NUM_COLUMNS)?.let { (v as GridView).numColumns = it } },
                    Attr.HORIZONTAL_SPACING to AttrRow { v, bp -> bp.intOrNull(Attr.HORIZONTAL_SPACING)?.let { (v as GridView).horizontalSpacing = it } },
                    Attr.VERTICAL_SPACING to AttrRow { v, bp -> bp.intOrNull(Attr.VERTICAL_SPACING)?.let { (v as GridView).verticalSpacing = it } },
                    Attr.STRETCH_MODE to AttrRow { v, bp -> bp.intOrNull(Attr.STRETCH_MODE)?.let { (v as GridView).stretchMode = it } },
                    Attr.COLUMN_WIDTH to AttrRow { v, bp -> bp.intOrNull(Attr.COLUMN_WIDTH)?.let { (v as GridView).columnWidth = it } },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): GridView = GridView(context)

    override fun applyAttributes(
        view: GridView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: GridView) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.removeAllViews()
    }
}
