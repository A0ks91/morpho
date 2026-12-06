package com.morpho.view.adapter

import android.content.Context
import androidx.drawerlayout.widget.DrawerLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/** DrawerLayout: `drawerElevation`, `scrimColor`, `drawerLockMode` (unlocked, locked_closed, locked_open). */
@com.morpho.annot.MorphoInternalApi public class DrawerLayoutAdapter : ViewAdapter<DrawerLayout> {
    override fun createView(context: Context): DrawerLayout = DrawerLayout(context)

    override fun captureDefaults(view: DrawerLayout) {
        CreatedDefaults.capture(view, CreatedDefaults.Elevation(view.drawerElevation))
    }

    override fun resetForPool(view: DrawerLayout) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Elevation ?: return
        if (view.drawerElevation != created.value) view.setDrawerElevation(created.value)
    }

    override fun applyAttributes(
        view: DrawerLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        frame.floatOrNull(Attr.DRAWER_ELEVATION)?.let { view.setDrawerElevation(it) }
        frame.colorStateList(Attr.SCRIM_COLOR)?.let {
            view.setScrimColor(it.defaultColor)
            dropFromPool(view)
        }
        frame.string(Attr.DRAWER_LOCK_MODE)?.trim()?.lowercase()?.let {
            when (it) {
                "locked_closed" -> DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                "locked_open" -> DrawerLayout.LOCK_MODE_LOCKED_OPEN
                "unlocked" -> DrawerLayout.LOCK_MODE_UNLOCKED
                else -> null
            }?.let { mode ->
                view.setDrawerLockMode(mode)
                dropFromPool(view)
            }
        }
    }

    /**
     * A scrim color has no getter on DrawerLayout and the lock mode belongs to one drawer, so neither can be put
     * back when the next layout leaves it out: the view is dropped on release instead of carrying it forward.
     */
    private fun dropFromPool(view: DrawerLayout) {
        PostChildrenAttrs.markUnpoolable(view)
    }
}
