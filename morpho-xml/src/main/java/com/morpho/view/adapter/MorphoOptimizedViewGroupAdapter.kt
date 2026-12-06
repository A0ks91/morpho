package com.morpho.view.adapter

import android.content.Context
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.view.MorphoOptimizedViewGroup

@com.morpho.annot.MorphoInternalApi public class MorphoOptimizedViewGroupAdapter : ViewAdapter<MorphoOptimizedViewGroup> {
    override fun createView(context: Context): MorphoOptimizedViewGroup = MorphoOptimizedViewGroup(context)

    override fun applyAttributes(
        view: MorphoOptimizedViewGroup,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
    }
}
