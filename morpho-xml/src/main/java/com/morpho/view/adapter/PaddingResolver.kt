package com.morpho.view.adapter

import android.view.View
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.render.Attr

/**
 * Single place that turns padding attributes into the four paddings of a view.
 * Precedence per side: explicit side (left/top/right/bottom/start/end) > horizontal/vertical > padding.
 */
@com.morpho.annot.MorphoInternalApi public class PaddingResolver {
    private var all = 0
    private var horizontal = UNSET
    private var vertical = UNSET
    private var left = UNSET
    private var top = UNSET
    private var right = UNSET
    private var bottom = UNSET
    private var start = UNSET
    private var end = UNSET

    /** True when at least one padding attribute was seen. */
    public var present: Boolean = false
        private set

    /** Records [attrId] if it is a padding attribute. Returns whether it was one. */
    public fun accept(
        attrId: Int,
        value: Int,
    ): Boolean {
        when (attrId) {
            Attr.PADDING -> all = value
            Attr.PADDING_HORIZONTAL -> horizontal = value
            Attr.PADDING_VERTICAL -> vertical = value
            Attr.PADDING_LEFT -> left = value
            Attr.PADDING_START -> start = value
            Attr.PADDING_TOP -> top = value
            Attr.PADDING_RIGHT -> right = value
            Attr.PADDING_END -> end = value
            Attr.PADDING_BOTTOM -> bottom = value
            else -> return false
        }
        present = true
        return true
    }

    /** Left padding as seen in left-to-right layouts (start counts as left there). */
    public val resolvedLeft: Int get() = if (start != UNSET && left == UNSET) start else pick(left, horizontal)
    public val resolvedTop: Int get() = pick(top, vertical)

    /** Right padding as seen in left-to-right layouts (end counts as right there). */
    public val resolvedRight: Int get() = if (end != UNSET && right == UNSET) end else pick(right, horizontal)
    public val resolvedBottom: Int get() = pick(bottom, vertical)

    /** Applies the resolved padding; returns true if the view's padding changed. */
    public fun applyTo(view: View): Boolean {
        if (!present) return false
        val t = resolvedTop
        val b = resolvedBottom
        if (start != UNSET || end != UNSET) {
            // start/end follow the layout direction (right-to-left languages), so they must go
            // through the relative setter instead of being pinned to left/right.
            val s = if (start != UNSET) start else resolvedLeft
            val e = if (end != UNSET) end else resolvedRight
            // With system-inset padding active the view's padding is base + insets; update the base
            // there and let the inset pass rewrite the padding, instead of clobbering the insets.
            if (InsetPadding.rebase(view, s, t, e, b)) return true
            if (s == view.paddingStart && t == view.paddingTop && e == view.paddingEnd && b == view.paddingBottom) return false
            view.setPaddingRelative(s, t, e, b)
            return true
        }
        val l = resolvedLeft
        val r = resolvedRight
        val rtl = view.layoutDirection == View.LAYOUT_DIRECTION_RTL
        if (InsetPadding.rebase(view, if (rtl) r else l, t, if (rtl) l else r, b)) return true
        if (l == view.paddingLeft && t == view.paddingTop && r == view.paddingRight && b == view.paddingBottom) return false
        view.setPadding(l, t, r, b)
        return true
    }

    private fun pick(
        side: Int,
        axis: Int,
    ): Int =
        if (side != UNSET) {
            side
        } else if (axis != UNSET) {
            axis
        } else {
            all
        }

    @com.morpho.annot.MorphoInternalApi public companion object {
        private const val UNSET = Int.MIN_VALUE

        public fun from(packed: PackedAttributeArray?): PaddingResolver {
            val r = PaddingResolver()
            if (packed != null) for (i in 0 until packed.size) r.accept(packed.keyAt(i), packed.rawValueAt(i))
            return r
        }
    }
}
