package com.morpho.compose.nativeui

import android.content.Context
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Builds the shape of a view from the Material shape attrs: a corner family (`rounded` or `cut`) and a size per corner,
 * read from the node's own attrs or from a `shapeAppearance` style (`@style/...`, read through the Context, no reflection).
 */
internal object ShapeRefs {
    private val CORNERS = arrayOf("cornerSizeTopLeft", "cornerSizeTopRight", "cornerSizeBottomRight", "cornerSizeBottomLeft")

    /** Style values of one shape: family plus the four corner sizes (null = not set). */
    class Parts(
        val cut: Boolean?,
        val sizes: Array<CornerSize?>,
    )

    /** Reads the family and corner sizes a style sets, or null when the style does not exist. */
    fun fromStyle(
        ctx: Context,
        ref: String,
    ): Parts? {
        val name = ref.trim().removePrefix("@style/").removePrefix("@android:style/")
        val styleId = ctx.resources.getIdentifier(name, "style", ctx.packageName)
        if (styleId == 0) return null
        fun attr(n: String) = ctx.resources.getIdentifier(n, "attr", ctx.packageName)
        val names = arrayOf("cornerFamily", "cornerSize") + CORNERS
        val ids = IntArray(names.size) { attr(names[it]) }
        if (ids.all { it == 0 }) return null
        val order = ids.indices.filter { ids[it] != 0 }
        val sorted = order.map { ids[it] }.toIntArray().also { it.sort() }
        val ta = ctx.obtainStyledAttributes(styleId, sorted)
        try {
            fun slot(i: Int): Int = sorted.indexOf(ids[i])
            val famIdx = if (ids[0] != 0) slot(0) else -1
            val family = if (famIdx >= 0) ta.getInt(famIdx, -1) else -1
            val base = if (ids[1] != 0) size(ta, slot(1)) else null
            val sizes = Array(4) { k -> (if (ids[2 + k] != 0) size(ta, slot(2 + k)) else null) ?: base }
            // Material: cornerFamily 0 = rounded, 1 = cut
            return Parts(if (family < 0) null else family == 1, sizes)
        } finally {
            ta.recycle()
        }
    }

    private fun size(
        ta: android.content.res.TypedArray,
        i: Int,
    ): CornerSize? {
        val tv = android.util.TypedValue()
        if (!ta.getValue(i, tv)) return null
        return when (tv.type) {
            android.util.TypedValue.TYPE_DIMENSION -> CornerSize(ta.getDimension(i, 0f).let { it / ctxDensity(ta) }.dp)
            android.util.TypedValue.TYPE_FRACTION -> CornerSize(Math.round(tv.getFraction(1f, 1f) * 100f).coerceIn(0, 100))
            else -> null
        }
    }

    private fun ctxDensity(ta: android.content.res.TypedArray): Float = ta.resources.displayMetrics.density

    /** The shape for the node's own [cut] family, per-corner dp sizes ([corners], -1 = unset) and uniform [cornerDp]. */
    fun build(
        cut: Boolean,
        sizes: Array<CornerSize?>,
        uniformDp: Float,
    ): Shape {
        val fallback = CornerSize(uniformDp.dp)
        val c = Array(4) { sizes[it] ?: fallback }
        return if (cut) CutCornerShape(c[0], c[1], c[2], c[3]) else RoundedCornerShape(c[0], c[1], c[2], c[3])
    }
}
