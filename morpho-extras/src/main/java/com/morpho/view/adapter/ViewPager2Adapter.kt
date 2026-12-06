package com.morpho.view.adapter

import android.content.Context
import androidx.viewpager2.widget.ViewPager2
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ViewPager2Adapter : ViewAdapter<ViewPager2> {
    override fun createView(context: Context): ViewPager2 = ViewPager2(context)

    override fun applyAttributes(
        view: ViewPager2,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        // ViewPager2's orientation constants are 0 and 1, the same as a linear layout's, so the shared
        // reader serves here too and a pager no longer has its own copy of the name table.
        view.orientation = LayoutAttrParsing.orientationOrNull(frame) ?: ViewPager2.ORIENTATION_HORIZONTAL
        view.offscreenPageLimit = frame.getIntAttr(Attr.OFFSCREEN_PAGE_LIMIT, 2)
        // false stops swiping; the page can still be changed from code. Absent means swipe works, so a reused pager is restored.
        view.isUserInputEnabled = frame.flag(Attr.VP_USER_INPUT_ENABLED) ?: true
    }
}
