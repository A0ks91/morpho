package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.tabs.TabLayout
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class TabLayoutAdapter : ViewAdapter<TabLayout> {
    override fun createView(context: Context): TabLayout = TabLayout(context)

    override fun applyAttributes(view: TabLayout, blueprint: ViewBlueprint) {
        var tabTextColor = 0; var tabSelectedTextColor = 0; var indicatorHeight = -1
        ViewPropertyApplier.applyAll(view, blueprint, AttrHandler { v, attrId, value, _ ->
            val tl = v as TabLayout
            when (attrId) {
                Attr.TAB_GRAVITY -> tl.tabGravity = value
                Attr.TAB_MODE -> tl.tabMode = value
                Attr.TAB_INDICATOR_COLOR -> tl.setSelectedTabIndicatorColor(value)
                Attr.TAB_INDICATOR_HEIGHT -> indicatorHeight = value
                Attr.TAB_TEXT_COLOR -> { tabTextColor = value; tl.tabTextColors = ColorStateList.valueOf(value) }
                Attr.TAB_SELECTED_TEXT_COLOR -> tabSelectedTextColor = value
                Attr.TAB_RIPPLE_COLOR -> tl.tabRippleColor = ColorStateList.valueOf(value)
                Attr.TAB_INDICATOR_FULL_WIDTH -> tl.isTabIndicatorFullWidth = value == 1
            }
        })
        // setSelectedTabIndicatorHeight is deprecated: the indicator drawable's intrinsic height is
        // what TabLayout uses now. The indicator colour is applied as a tint, so set it after.
        blueprint.intOrNull(Attr.TAB_INDICATOR_HEIGHT)?.let { indicatorHeight = it }
        if (indicatorHeight >= 0) {
            val indicator = android.graphics.drawable.GradientDrawable().apply { setSize(-1, indicatorHeight) }
            view.setSelectedTabIndicator(indicator)
            blueprint.intOrNull(Attr.TAB_INDICATOR_COLOR)?.let { view.setSelectedTabIndicatorColor(it) }
        }
        blueprint.flag(Attr.TAB_INLINE_LABEL)?.let { view.isInlineLabel = it }
        blueprint.flag(Attr.TAB_UNBOUNDED_RIPPLE)?.let { view.setUnboundedRipple(it) }
        blueprint.intOrNull(Attr.TAB_BACKGROUND)?.let { view.setBackgroundColor(it) }
        if (tabSelectedTextColor != 0 && tabTextColor != 0) {
            view.tabTextColors = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
                intArrayOf(tabSelectedTextColor, tabTextColor)
            )
        }
    }
    override fun reset(view: TabLayout) {
        MorphoTags.setBlueprintId(view, null); MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0); view.removeAllTabs()
    }
}
