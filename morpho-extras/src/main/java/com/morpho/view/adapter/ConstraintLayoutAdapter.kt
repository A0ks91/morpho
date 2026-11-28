package com.morpho.view.adapter

import android.content.Context
import androidx.constraintlayout.widget.ConstraintLayout

/** ConstraintLayout: every common attribute (alpha, visibility, padding sides, background, ...) goes through the shared applier. */
@com.morpho.annot.MorphoInternalApi public class ConstraintLayoutAdapter : ViewAdapter<ConstraintLayout> {
    override fun createView(context: Context): ConstraintLayout = ConstraintLayout(context)

    override fun reset(view: ConstraintLayout) {
        view.removeAllViews()
        view.setBackgroundColor(0)
    }
}
