package com.morpho.view.adapter

import com.morpho.core.parser.ViewFrame

import android.content.Context
import android.widget.RelativeLayout

/** RelativeLayout: common attrs plus `gravity`. Child rules (alignParent*, toLeftOf...) live in the layout-params factory. */
@com.morpho.annot.MorphoInternalApi public class RelativeLayoutAdapter : ViewAdapter<RelativeLayout>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    com.morpho.core.render.Attr.GRAVITY to AttrRow { v, bp ->
                        LayoutAttrParsing.gravityOrNull(bp)?.let { (v as RelativeLayout).gravity = it }
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): RelativeLayout = RelativeLayout(context)

    override fun captureDefaults(view: RelativeLayout) {
        CreatedDefaults.capture(view, CreatedDefaults.Gravity(view.gravity))
    }

    override fun resetForPool(view: RelativeLayout) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Gravity ?: return
        if (view.gravity != created.flags) view.gravity = created.flags
    }

    override fun applyAttributes(
        view: RelativeLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        AttrTable.apply(table(), view, frame)
    }
}
