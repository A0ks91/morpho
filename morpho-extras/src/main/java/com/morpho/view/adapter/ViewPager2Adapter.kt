package com.morpho.view.adapter

import android.content.Context
import androidx.viewpager2.widget.ViewPager2
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class ViewPager2Adapter : ViewAdapter<ViewPager2> {
    override fun createView(context: Context): ViewPager2 = ViewPager2(context)

    override fun applyAttributes(
        view: ViewPager2,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        val o = blueprint.string(Attr.ORIENTATION)?.trim()?.lowercase()
        view.orientation =
            when {
                o == "vertical" -> ViewPager2.ORIENTATION_VERTICAL
                o == "horizontal" -> ViewPager2.ORIENTATION_HORIZONTAL
                else ->
                    blueprint.getIntAttr(Attr.ORIENTATION, ViewPager2.ORIENTATION_HORIZONTAL).let {
                        if (it ==
                            ViewPager2.ORIENTATION_VERTICAL
                        ) {
                            it
                        } else {
                            ViewPager2.ORIENTATION_HORIZONTAL
                        }
                    }
            }
        view.offscreenPageLimit = blueprint.getIntAttr(Attr.OFFSCREEN_PAGE_LIMIT, 2)
        // false stops swiping; the page can still be changed from code. Absent means swipe works, so a reused pager is restored.
        view.isUserInputEnabled = blueprint.flag(Attr.VP_USER_INPUT_ENABLED) ?: true
    }
}
