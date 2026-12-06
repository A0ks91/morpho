package com.morpho.view.adapter

import android.content.Context
import android.widget.GridLayout
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class GridLayoutAdapter : ViewAdapter<GridLayout>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.GRID_COLUMN_COUNT to AttrRow { v, bp -> (v as GridLayout).columnCount = bp.getIntAttr(Attr.GRID_COLUMN_COUNT) },
                    Attr.GRID_ROW_COUNT to AttrRow { v, bp -> (v as GridLayout).rowCount = bp.getIntAttr(Attr.GRID_ROW_COUNT) },
                    Attr.GRID_ALIGNMENT_MODE to AttrRow { v, bp -> (v as GridLayout).alignmentMode = bp.getIntAttr(Attr.GRID_ALIGNMENT_MODE) },
                    Attr.USE_DEFAULT_MARGINS to AttrRow { v, bp -> bp.flag(Attr.USE_DEFAULT_MARGINS)?.let { (v as GridLayout).useDefaultMargins = it } },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): GridLayout = GridLayout(context)

    override fun applyAttributes(
        view: GridLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, frame)
        AttrTable.apply(table(), view, frame)
    }

    override fun captureDefaults(view: GridLayout) {
        CreatedDefaults.capture(view, CreatedDefaults.Grid(view.columnCount, view.rowCount))
    }

    /** A recycled grid goes back to the counts it was created with, so one layout's columns do not leak into the next. */
    override fun resetForPool(view: GridLayout) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Grid ?: return
        if (view.columnCount != created.columns) view.columnCount = created.columns
        if (view.rowCount != created.rows) view.rowCount = created.rows
    }
}
