package com.morpho.view.adapter

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Adds the system bar insets to a view's padding (the `padding*SystemWindowInsets` attrs). The view's own padding is
 * captured once, so a repeated inset pass never stacks. Turning every side off removes the listener and restores the padding.
 */
@com.morpho.annot.MorphoInternalApi public object InsetPadding {
    public const val TOP: Int = 1
    public const val BOTTOM: Int = 2
    public const val START: Int = 4
    public const val END: Int = 8
    private const val TAG = 0x7A0B1C41

    private class State(
        var start: Int,
        var top: Int,
        var end: Int,
        var bottom: Int,
        var flags: Int,
    )

    /**
     * Records new layout padding as the base the insets are added on top of, and reapplies the
     * insets. Returns true when insets are active on [view], in which case the caller must not
     * write padding itself: the inset pass sets base + insets.
     */
    public fun rebase(
        view: View,
        start: Int,
        top: Int,
        end: Int,
        bottom: Int,
    ): Boolean {
        val st = view.getTag(TAG) as? State ?: return false
        if (st.start == start && st.top == top && st.end == end && st.bottom == bottom) return true
        st.start = start
        st.top = top
        st.end = end
        st.bottom = bottom
        ViewCompat.requestApplyInsets(view)
        return true
    }

    public fun set(
        view: View,
        side: Int,
        on: Boolean,
    ) {
        val old = view.getTag(TAG) as? State
        val flags = if (on) (old?.flags ?: 0) or side else (old?.flags ?: 0) and side.inv()
        if (old == null && flags == 0) return
        val st = old ?: State(view.paddingStart, view.paddingTop, view.paddingEnd, view.paddingBottom, 0)
        st.flags = flags
        if (flags == 0) {
            ViewCompat.setOnApplyWindowInsetsListener(view, null)
            view.setPaddingRelative(st.start, st.top, st.end, st.bottom)
            view.setTag(TAG, null)
            return
        }
        view.setTag(TAG, st)
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            if (st.flags == 0) return@setOnApplyWindowInsetsListener insets
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val rtl = v.layoutDirection == View.LAYOUT_DIRECTION_RTL
            val f = st.flags
            val startInset = if (rtl) bars.right else bars.left
            val endInset = if (rtl) bars.left else bars.right
            v.setPaddingRelative(
                st.start + if (f and START != 0) startInset else 0,
                st.top + if (f and TOP != 0) bars.top else 0,
                st.end + if (f and END != 0) endInset else 0,
                st.bottom + if (f and BOTTOM != 0) bars.bottom else 0,
            )
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }
}
