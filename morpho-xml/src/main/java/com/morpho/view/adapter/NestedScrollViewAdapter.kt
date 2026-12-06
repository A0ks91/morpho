package com.morpho.view.adapter

import android.content.Context
import androidx.core.widget.NestedScrollView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class NestedScrollViewAdapter : ViewAdapter<NestedScrollView>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.FILL_VIEWPORT to AttrRow { v, bp -> (v as NestedScrollView).setFillViewport(bp.getBooleanAttr(Attr.FILL_VIEWPORT)) },
                    // Default must stay true: getBooleanAttr defaults to false, and applying that
                    // unconditionally silently disabled nested scrolling on every NestedScrollView.
                    Attr.NESTED_SCROLLING_ENABLED to AttrRow { v, bp ->
                        (v as NestedScrollView).isNestedScrollingEnabled = bp.getBooleanAttr(Attr.NESTED_SCROLLING_ENABLED, true)
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): NestedScrollView = NestedScrollView(context)

    override fun applyAttributes(
        view: NestedScrollView,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)

        AttrTable.apply(table(), view, frame)
    }
}
