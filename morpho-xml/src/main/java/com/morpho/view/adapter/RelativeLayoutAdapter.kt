package com.morpho.view.adapter

import android.content.Context

/** RelativeLayout: common attrs plus `gravity`. Child rules (alignParent*, toLeftOf...) live in the layout-params factory. */
@com.morpho.annot.MorphoInternalApi public class RelativeLayoutAdapter : ViewAdapter<android.widget.RelativeLayout>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    com.morpho.core.render.Attr.GRAVITY to AttrRow { v, bp ->
                        bp.string(com.morpho.core.render.Attr.GRAVITY)?.let {
                            (v as android.widget.RelativeLayout).gravity = com.morpho.core.render.GravityParser.parse(it)
                        }
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): android.widget.RelativeLayout = android.widget.RelativeLayout(context)

    override fun applyAttributes(
        view: android.widget.RelativeLayout,
        blueprint: com.morpho.core.parser.ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }
}
