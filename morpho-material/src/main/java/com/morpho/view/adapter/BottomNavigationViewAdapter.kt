package com.morpho.view.adapter
import androidx.core.view.size
import androidx.core.graphics.drawable.toDrawable

import android.content.Context
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class BottomNavigationViewAdapter : ViewAdapter<BottomNavigationView> {
    override fun createView(context: Context): BottomNavigationView = BottomNavigationView(context)

    override fun applyAttributes(
        view: BottomNavigationView,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        MenuItems.populate(view.menu, frame, max = 5)
        frame.intOrNull(Attr.SELECTED_ITEM)?.let { i -> if (i >= 0 && i < view.menu.size) view.selectedItemId = i }
        // Read once, through the typed store. The packed handler used to set these four from ints and the
        // readers below set them again, so a compiled layout applied each one twice.
        frame.colorStateList(Attr.ITEM_ICON_TINT)?.let { view.itemIconTintList = it }
        frame.colorStateList(Attr.ITEM_TEXT_COLOR)?.let { view.itemTextColor = it }
        frame.colorStateList(Attr.ITEM_RIPPLE_COLOR)?.let { view.itemRippleColor = it }
        frame.colorStateList(Attr.ITEM_BACKGROUND)?.let { view.itemBackground = it.defaultColor.toDrawable() }
        frame.intOrNull(Attr.LABEL_VISIBILITY_MODE)?.let { view.labelVisibilityMode = it }
    }

    /** A recycled bar must not show the previous screen's items when the next layout names none. */
    override fun resetForPool(view: BottomNavigationView) {
        if (view.menu.size != 0) view.menu.clear()
    }
}
