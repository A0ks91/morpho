package com.morpho.view.adapter

import android.content.Context
import androidx.drawerlayout.widget.DrawerLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** DrawerLayout: `drawerElevation`, `scrimColor`, `drawerLockMode` (unlocked, locked_closed, locked_open). */
@com.morpho.annot.MorphoInternalApi public class DrawerLayoutAdapter : ViewAdapter<DrawerLayout> {
    override fun createView(context: Context): DrawerLayout = DrawerLayout(context)

    override fun applyAttributes(
        view: DrawerLayout,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.floatOrNull(Attr.DRAWER_ELEVATION)?.let { view.setDrawerElevation(it) }
        blueprint.colorStateList(Attr.SCRIM_COLOR)?.let { view.setScrimColor(it.defaultColor) }
        blueprint.string(Attr.DRAWER_LOCK_MODE)?.trim()?.lowercase()?.let {
            when (it) {
                "locked_closed" -> DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                "locked_open" -> DrawerLayout.LOCK_MODE_LOCKED_OPEN
                "unlocked" -> DrawerLayout.LOCK_MODE_UNLOCKED
                else -> null
            }?.let { mode -> view.setDrawerLockMode(mode) }
        }
    }
}
