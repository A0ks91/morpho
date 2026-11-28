package com.morpho.view.adapter

import android.content.Context
import android.widget.ProgressBar
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ProgressBarAdapter : ViewAdapter<ProgressBar> {
    override fun createView(context: Context): ProgressBar = ProgressBar(context)

    override fun applyAttributes(
        view: ProgressBar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val pb = v as ProgressBar
                when (attrId) {
                    Attr.PROGRESS -> pb.progress = value
                    Attr.PROGRESS_MAX -> pb.max = value
                }
            },
        )
        // After max is applied: secondaryProgress clamps to max.
        blueprint.colorStateList(Attr.PROGRESS_TINT)?.let { view.progressTintList = it }
        blueprint.colorStateList(Attr.INDETERMINATE_TINT)?.let { view.indeterminateTintList = it }
        blueprint.flag(Attr.INDETERMINATE)?.let { view.isIndeterminate = it }
        blueprint.getIntAttr(Attr.SECONDARY_PROGRESS).takeIf { it > 0 }?.let { view.secondaryProgress = it }
    }

    override fun reset(view: ProgressBar) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.progress = 0
    }
}
