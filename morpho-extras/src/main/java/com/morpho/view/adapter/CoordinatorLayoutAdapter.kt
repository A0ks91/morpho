package com.morpho.view.adapter
import androidx.core.graphics.drawable.toDrawable

import android.content.Context
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class CoordinatorLayoutAdapter : ViewAdapter<CoordinatorLayout> {
    override fun createView(context: Context): CoordinatorLayout = CoordinatorLayout(context)

    override fun applyAttributes(
        view: CoordinatorLayout,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        // CoordinatorLayout specific attributes
        val statusBarBackground = blueprint.getIntAttr(Attr.STATUS_BAR_BACKGROUND)
        if (statusBarBackground != 0) {
            view.setStatusBarBackground(statusBarBackground.toDrawable())
            synchronized(applied) { applied.add(view) }
        }
    }

    /** Only a background this adapter set is cleared, so a theme's own status bar background stays. */
    override fun resetForPool(view: CoordinatorLayout) {
        val ours = synchronized(applied) { applied.remove(view) }
        if (ours) view.setStatusBarBackground(null as android.graphics.drawable.Drawable?)
    }

    private val applied: MutableSet<CoordinatorLayout> = java.util.Collections.newSetFromMap(java.util.WeakHashMap())
}
