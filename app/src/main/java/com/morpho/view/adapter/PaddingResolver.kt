package com.morpho.view.adapter

import android.view.View
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.render.Attr

/**
 * Single place that turns padding attributes into the four paddings of a view.
 * Precedence per side: explicit side (left/top/right/bottom/start/end) > horizontal/vertical > padding.
 */
internal class PaddingResolver {
    private var all = 0
    private var horizontal = UNSET
    private var vertical = UNSET
    private var left = UNSET
    private var top = UNSET
    private var right = UNSET
    private var bottom = UNSET

    /** True when at least one padding attribute was seen. */
    var present: Boolean = false
        private set

    /** Records [attrId] if it is a padding attribute. Returns whether it was one. */
    fun accept(attrId: Int, value: Int): Boolean {
        when (attrId) {
            Attr.PADDING -> all = value
            Attr.PADDING_HORIZONTAL -> horizontal = value
            Attr.PADDING_VERTICAL -> vertical = value
            Attr.PADDING_LEFT, Attr.PADDING_START -> left = value
            Attr.PADDING_TOP -> top = value
            Attr.PADDING_RIGHT, Attr.PADDING_END -> right = value
            Attr.PADDING_BOTTOM -> bottom = value
            else -> return false
        }
        present = true
        return true
    }

    val resolvedLeft: Int get() = pick(left, horizontal)
    val resolvedTop: Int get() = pick(top, vertical)
    val resolvedRight: Int get() = pick(right, horizontal)
    val resolvedBottom: Int get() = pick(bottom, vertical)

    /** Applies the resolved padding; returns true if the view's padding changed. */
    fun applyTo(view: View): Boolean {
        if (!present) return false
        val l = resolvedLeft; val t = resolvedTop; val r = resolvedRight; val b = resolvedBottom
        if (l == view.paddingLeft && t == view.paddingTop && r == view.paddingRight && b == view.paddingBottom) return false
        view.setPadding(l, t, r, b)
        return true
    }

    private fun pick(side: Int, axis: Int): Int = if (side != UNSET) side else if (axis != UNSET) axis else all

    internal companion object {
        private const val UNSET = Int.MIN_VALUE

        fun from(packed: PackedAttributeArray?): PaddingResolver {
            val r = PaddingResolver()
            if (packed != null) for (i in 0 until packed.size) r.accept(packed.keyAt(i), packed.rawValueAt(i))
            return r
        }
    }
}
