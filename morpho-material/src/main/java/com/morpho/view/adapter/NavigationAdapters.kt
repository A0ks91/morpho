package com.morpho.view.adapter
import androidx.core.view.size

import android.content.Context
import com.google.android.material.navigation.NavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** NavigationView: container attrs plus a `menuItems` list. */
@com.morpho.annot.MorphoInternalApi public class NavigationViewAdapter : ViewAdapter<NavigationView>, com.morpho.view.adapter.TableDrivenAdapter {
    private val base = FrameLayoutAdapter()

    override fun attrTableIds(): IntArray = (base as? com.morpho.view.adapter.TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)

    override fun createView(context: Context): NavigationView = NavigationView(context)

    override fun applyAttributes(
        view: NavigationView,
        blueprint: ViewBlueprint,
    ) {
        base.applyAttributes(view, blueprint)
        MenuItems.populate(view.menu, blueprint, checkable = true)
        blueprint.intOrNull(Attr.SELECTED_ITEM)?.let { i -> if (i >= 0 && i < view.menu.size) view.setCheckedItem(i) }
    }

    /** A recycled drawer must not show the previous screen's items when the next layout names none. */
    override fun resetForPool(view: NavigationView) {
        if (view.menu.size != 0) view.menu.clear()
    }
}

/** NavigationRailView: menu (up to 7 items), selection and the shared bar colors. */
@com.morpho.annot.MorphoInternalApi public class NavigationRailViewAdapter : ViewAdapter<NavigationRailView> {
    override fun createView(context: Context): NavigationRailView = NavigationRailView(context)

    override fun applyAttributes(
        view: NavigationRailView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        MenuItems.populate(view.menu, blueprint, max = view.maxItemCount)
        blueprint.intOrNull(Attr.SELECTED_ITEM)?.let { i -> if (i >= 0 && i < view.menu.size) view.selectedItemId = i }
        blueprint.colorStateList(Attr.ITEM_ICON_TINT)?.let { view.itemIconTintList = it }
        blueprint.colorStateList(Attr.ITEM_TEXT_COLOR)?.let { view.itemTextColor = it }
        blueprint.intOrNull(Attr.LABEL_VISIBILITY_MODE)?.let { view.labelVisibilityMode = it }
    }

    override fun resetForPool(view: NavigationRailView) {
        if (view.menu.size != 0) view.menu.clear()
    }
}
