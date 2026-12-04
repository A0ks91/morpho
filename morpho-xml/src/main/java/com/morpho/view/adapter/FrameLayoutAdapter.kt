package com.morpho.view.adapter

import android.content.Context
import android.widget.FrameLayout
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Adapter for FrameLayout: common attributes plus measureAllChildren. */
@com.morpho.annot.MorphoInternalApi public class FrameLayoutAdapter : ViewAdapter<FrameLayout>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t = AttrTable.build(Attr.MEASURE_ALL_CHILDREN to AttrRow { v, bp -> bp.flag(Attr.MEASURE_ALL_CHILDREN)?.let { (v as FrameLayout).measureAllChildren = it } })
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): FrameLayout = FrameLayout(context)

    override fun applyAttributes(
        view: FrameLayout,
        blueprint: ViewBlueprint,
    ) {
        // Shared view properties first.
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: FrameLayout) {
        // Clear the previous binding.
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        // No stale children.
        view.removeAllViews()
    }
}
