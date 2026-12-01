package com.morpho.view.adapter
import androidx.core.view.size
import androidx.core.graphics.drawable.toDrawable

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class BottomNavigationViewAdapter : ViewAdapter<BottomNavigationView> {
    override fun createView(context: Context): BottomNavigationView = BottomNavigationView(context)

    override fun applyAttributes(
        view: BottomNavigationView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val bn = v as BottomNavigationView
                when (attrId) {
                    Attr.ITEM_ICON_TINT -> bn.itemIconTintList = ColorStateList.valueOf(value)
                    Attr.ITEM_TEXT_COLOR -> bn.itemTextColor = ColorStateList.valueOf(value)
                    Attr.ITEM_RIPPLE_COLOR -> bn.itemRippleColor = ColorStateList.valueOf(value)
                    Attr.LABEL_VISIBILITY_MODE -> bn.labelVisibilityMode = value
                }
            },
        )
        MenuItems.populate(view.menu, blueprint, max = 5)
        blueprint.intOrNull(Attr.SELECTED_ITEM)?.let { i -> if (i >= 0 && i < view.menu.size) view.selectedItemId = i }
        // Typed-store aware readers (the handler above only sees the packed and sparse stores).
        blueprint.colorStateList(Attr.ITEM_ICON_TINT)?.let { view.itemIconTintList = it }
        blueprint.colorStateList(Attr.ITEM_TEXT_COLOR)?.let { view.itemTextColor = it }
        blueprint.colorStateList(Attr.ITEM_RIPPLE_COLOR)?.let { view.itemRippleColor = it }
        blueprint.colorStateList(Attr.ITEM_BACKGROUND)?.let {
            view.itemBackground = it.defaultColor.toDrawable()
        }
        blueprint.intOrNull(Attr.LABEL_VISIBILITY_MODE)?.let { view.labelVisibilityMode = it }
    }

    override fun reset(view: BottomNavigationView) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.menu.clear()
    }
}
