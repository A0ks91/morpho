package com.morpho.view.adapter

import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Attrs that can only be set once a view has its children. `baselineAlignedChildIndex` is the one so far:
 * Android's setter throws for an index with no child behind it and can never be set back to "none". A view
 * that took it is pooled apart (see [poolKeySuffix]) and only reused for a layout that sets the index again
 * with children enough for the old one too, so a stale index never reaches a layout that does not expect it.
 * An index outside the children is skipped, never thrown.
 *
 * View sets for other classes with the same setter (LinearLayoutCompat in the AppCompat module) add themselves with
 * [registerBaselineIndex].
 */
@com.morpho.annot.MorphoInternalApi public object PostChildrenAttrs {
    private const val TAG_KEY = 0x7A0B1C32
    private const val POOL_SUFFIX = "#baseline"

    private class Setter(
        val cls: Class<*>,
        val set: (ViewGroup, Int) -> Unit,
    )

    private val setters = java.util.concurrent.CopyOnWriteArrayList<Setter>()

    init {
        registerBaselineIndex(LinearLayout::class.java) { v, i -> (v as LinearLayout).baselineAlignedChildIndex = i }
    }

    /** Adds a view class whose baseline index is set with [set] (called only with an index that has a child behind it). */
    public fun registerBaselineIndex(
        cls: Class<out ViewGroup>,
        set: (ViewGroup, Int) -> Unit,
    ) {
        if (setters.none { it.cls === cls }) setters.add(Setter(cls, set))
    }

    public fun apply(
        view: ViewGroup,
        bp: ViewBlueprint,
    ) {
        if (!bp.hasAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX)) return
        val setter = setters.firstOrNull { it.cls.isInstance(view) } ?: return
        val index = bp.getIntAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX, -1)
        if (index < 0 || index >= view.childCount) return
        try {
            setter.set(view, index)
            view.setTag(TAG_KEY, index)
        } catch (e: RuntimeException) {
            android.util.Log.w("Morpho", "baselineAlignedChildIndex skipped on ${view.javaClass.simpleName}", e)
        }
    }

    /** The index a pooled view still holds, or -1 when it never took one. */
    public fun heldIndex(view: View): Int = view.getTag(TAG_KEY) as? Int ?: -1

    /** The blueprint's index when it is usable with its own children (a view that took one may be reused for it), else -1. */
    public fun wantedIndex(bp: ViewBlueprint): Int {
        if (!bp.hasAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX)) return -1
        val index = bp.getIntAttr(Attr.S9_BASELINE_ALIGNED_CHILD_INDEX, -1)
        return if (index in 0 until bp.children.size) index else -1
    }

    /** Pool key part for a view that holds an index. */
    public val poolKeySuffix: String = POOL_SUFFIX
}
