package com.morpho.view.adapter

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Attrs that can only be set once a view has its children. `baselineAlignedChildIndex` is the one so far:
 * Android's setter throws for an index with no child behind it and can never be set back to "none", so
 * a view that took it must not go back to the pool (see [shouldSkipPool]) or its stale index would break
 * the next layout. An index outside the children is skipped, never thrown.
 */
@com.morpho.annot.MorphoInternalApi public object PostChildrenAttrs {
    private const val TAG_KEY = 0x7A0B1C32

    public fun apply(
        view: ViewGroup,
        bp: ViewBlueprint,
    ) {
        if (view !is LinearLayout || !bp.hasAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX)) return
        val index = bp.getIntAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX, -1)
        if (index < 0 || index >= view.childCount) return
        try {
            view.baselineAlignedChildIndex = index
            view.setTag(TAG_KEY, true)
        } catch (e: RuntimeException) {
            android.util.Log.w("Morpho", "baselineAlignedChildIndex skipped on ${view.javaClass.simpleName}", e)
        }
    }

    /** True for a view whose baseline index was set: it is dropped on release instead of pooled. */
    public fun shouldSkipPool(view: View): Boolean = view.getTag(TAG_KEY) == true
}
