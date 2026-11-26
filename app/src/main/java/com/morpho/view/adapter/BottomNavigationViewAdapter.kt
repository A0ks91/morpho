package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class BottomNavigationViewAdapter : ViewAdapter<BottomNavigationView> {
    override fun createView(context: Context): BottomNavigationView = BottomNavigationView(context)
    override fun applyAttributes(view: BottomNavigationView, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyAll(view, blueprint, AttrHandler { v, attrId, value, _ ->
            val bn = v as BottomNavigationView
            when (attrId) {
                Attr.ITEM_ICON_TINT -> bn.itemIconTintList = ColorStateList.valueOf(value)
                Attr.ITEM_TEXT_COLOR -> bn.itemTextColor = ColorStateList.valueOf(value)
                Attr.ITEM_RIPPLE_COLOR -> bn.itemRippleColor = ColorStateList.valueOf(value)
                Attr.LABEL_VISIBILITY_MODE -> bn.labelVisibilityMode = value
            }
        })
    }
    override fun reset(view: BottomNavigationView) {
        MorphoTags.setBlueprintId(view, null); MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0); view.menu.clear()
    }
}
