package com.morpho.view.adapter

import android.content.Context
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.graphics.drawable.toDrawable
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class CoordinatorLayoutAdapter : ViewAdapter<CoordinatorLayout> {
    override fun createView(context: Context): CoordinatorLayout = CoordinatorLayout(context)

    override fun applyAttributes(
        view: CoordinatorLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)

        // CoordinatorLayout specific attributes
        val statusBarBackground = frame.getIntAttr(Attr.STATUS_BAR_BACKGROUND)
        if (statusBarBackground != 0) {
            view.setStatusBarBackground(statusBarBackground.toDrawable())
            // Marked on the view itself: a synchronized set of every view this adapter touched kept a lock and
            // a weak reference on the apply path for the same answer.
            view.setTag(KEY_STATUS_BAR_BACKGROUND_SET, true)
        }
    }

    /** Only a background this adapter set is cleared, so a theme's own status bar background stays. */
    override fun resetForPool(view: CoordinatorLayout) {
        if (view.getTag(KEY_STATUS_BAR_BACKGROUND_SET) == true) {
            view.setStatusBarBackground(null as android.graphics.drawable.Drawable?)
            view.setTag(KEY_STATUS_BAR_BACKGROUND_SET, null)
        }
    }

    private companion object {
        /** Not a MorphoTags key: the pool clears those before resetForPool runs, and this flag has to survive until then. */
        const val KEY_STATUS_BAR_BACKGROUND_SET = 0x53544247
    }
}
