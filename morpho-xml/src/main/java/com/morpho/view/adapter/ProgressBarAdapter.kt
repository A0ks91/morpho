package com.morpho.view.adapter

import android.content.Context
import android.widget.ProgressBar
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ProgressBarAdapter : ViewAdapter<ProgressBar>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    // Progress clamps to max, so the row applies max first, the same way
                    // SECONDARY_PROGRESS below does; firing order must not matter.
                    Attr.PROGRESS to AttrRow { v, bp ->
                        val pb = v as ProgressBar
                        pb.max = bp.getIntAttr(Attr.PROGRESS_MAX, pb.max)
                        pb.progress = bp.getIntAttr(Attr.PROGRESS)
                    },
                    Attr.PROGRESS_MAX to AttrRow { v, bp -> (v as ProgressBar).max = bp.getIntAttr(Attr.PROGRESS_MAX) },
                    Attr.PROGRESS_TINT to AttrRow { v, bp -> bp.colorStateList(Attr.PROGRESS_TINT)?.let { (v as ProgressBar).progressTintList = it } },
                    Attr.INDETERMINATE_TINT to AttrRow { v, bp -> bp.colorStateList(Attr.INDETERMINATE_TINT)?.let { (v as ProgressBar).indeterminateTintList = it } },
                    Attr.INDETERMINATE to AttrRow { v, bp -> bp.flag(Attr.INDETERMINATE)?.let { (v as ProgressBar).isIndeterminate = it } },
                    // secondaryProgress clamps to max, so the row applies max first (ids put max before it anyway).
                    Attr.SECONDARY_PROGRESS to AttrRow { v, bp ->
                        val pb = v as ProgressBar
                        pb.max = bp.getIntAttr(Attr.PROGRESS_MAX, pb.max)
                        bp.getIntAttr(Attr.SECONDARY_PROGRESS).takeIf { it > 0 }?.let { pb.secondaryProgress = it }
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): ProgressBar = ProgressBar(context)

    override fun applyAttributes(
        view: ProgressBar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: ProgressBar) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.progress = 0
    }
}
