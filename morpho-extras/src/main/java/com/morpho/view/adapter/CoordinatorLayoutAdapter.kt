package com.morpho.view.adapter

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.ColorDrawable
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class CoordinatorLayoutAdapter : ViewAdapter<CoordinatorLayout> {
    override fun createView(context: Context): CoordinatorLayout {
        return CoordinatorLayout(context)
    }

    override fun applyAttributes(view: CoordinatorLayout, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        // CoordinatorLayout specific attributes
        val statusBarBackground = blueprint.getIntAttr(Attr.STATUS_BAR_BACKGROUND)
        if (statusBarBackground != 0) {
            view.setStatusBarBackground(ColorDrawable(statusBarBackground))
        }
    }
}