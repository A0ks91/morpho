package com.morpho.view.adapter

import android.content.Context
import androidx.viewpager2.widget.ViewPager2
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

internal class ViewPager2Adapter : ViewAdapter<ViewPager2> {
    override fun createView(context: Context): ViewPager2 {
        return ViewPager2(context)
    }

    override fun applyAttributes(view: ViewPager2, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        view.orientation = blueprint.getIntAttr(Attr.ORIENTATION, ViewPager2.ORIENTATION_HORIZONTAL)
        view.offscreenPageLimit = blueprint.getIntAttr(Attr.OFFSCREEN_PAGE_LIMIT, 2)
    }
}