package com.morpho.view.adapter

import com.google.android.material.tabs.TabLayout

/**
 * TabLayout keeps tabPadding* and tabMinWidth in private state with no setter, so they are applied to each tab's own view instead
 * (the same result: Material only copies those values onto its tab views). The values are kept on the TabLayout and applied again
 * after tabs are added, so the attr order and the order of the tab children do not matter.
 */
@com.morpho.annot.MorphoInternalApi public object TabSizing {
    private const val TAG_KEY = 0x7A0B1C62
    private const val START = 0
    private const val TOP = 1
    private const val END = 2
    private const val BOTTOM = 3
    private const val MIN_WIDTH = 4

    @com.morpho.annot.MorphoInternalApi public fun setStart(tl: TabLayout, px: Int): Unit = set(tl, START, px)

    @com.morpho.annot.MorphoInternalApi public fun setTop(tl: TabLayout, px: Int): Unit = set(tl, TOP, px)

    @com.morpho.annot.MorphoInternalApi public fun setEnd(tl: TabLayout, px: Int): Unit = set(tl, END, px)

    @com.morpho.annot.MorphoInternalApi public fun setBottom(tl: TabLayout, px: Int): Unit = set(tl, BOTTOM, px)

    @com.morpho.annot.MorphoInternalApi public fun setAll(tl: TabLayout, px: Int) {
        for (i in START..BOTTOM) values(tl)[i] = px
        apply(tl)
    }

    @com.morpho.annot.MorphoInternalApi public fun setMinWidth(tl: TabLayout, px: Int): Unit = set(tl, MIN_WIDTH, px)

    /** Forgets every stored size. The tab views are rebuilt on reset, so they already hold their own defaults. */
    @com.morpho.annot.MorphoInternalApi public fun clear(tl: TabLayout) {
        tl.setTag(TAG_KEY, null)
    }

    private fun values(tl: TabLayout): IntArray {
        var a = tl.getTag(TAG_KEY) as? IntArray
        if (a == null) {
            a = IntArray(5) { -1 }
            tl.setTag(TAG_KEY, a)
        }
        return a
    }

    private fun set(tl: TabLayout, index: Int, px: Int) {
        values(tl)[index] = px
        apply(tl)
    }

    /** Applies the stored values to every tab view; unset ones keep the tab's own value. */
    @com.morpho.annot.MorphoInternalApi public fun apply(tl: TabLayout) {
        val a = tl.getTag(TAG_KEY) as? IntArray ?: return
        for (i in 0 until tl.tabCount) {
            val v = tl.getTabAt(i)?.view ?: continue
            v.setPaddingRelative(
                if (a[START] >= 0) a[START] else v.paddingStart,
                if (a[TOP] >= 0) a[TOP] else v.paddingTop,
                if (a[END] >= 0) a[END] else v.paddingEnd,
                if (a[BOTTOM] >= 0) a[BOTTOM] else v.paddingBottom,
            )
            if (a[MIN_WIDTH] >= 0) v.minimumWidth = a[MIN_WIDTH]
        }
    }
}
