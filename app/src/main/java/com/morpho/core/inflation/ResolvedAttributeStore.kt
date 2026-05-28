package com.morpho.core.inflation

import android.content.Context
import android.content.res.Resources
import android.util.TypedValue
import com.morpho.core.render.Attr
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.pool.ThreadLocalBuffers

class ResolvedAttributeStore(
    val attrKeys: IntArray,
    val attrValuesInt: IntArray,
    val nodeOffsets: IntArray,
    val nodeAttrCounts: IntArray
) {
    companion object {
        fun resolve(context: Context, attrs: PackedAttributeArray): ResolvedAttributeStore {
            val size = attrs.size
            val keys = attrs.keys.copyOf()
            val values = IntArray(size)
            val offsets = IntArray(1)
            val counts = IntArray(1)

            offsets[0] = 0
            counts[0] = size
            val res = context.resources
            val theme = context.theme

            for (i in 0 until size) {
                val key = keys[i]
                val raw = attrs.values[i]
                values[i] = resolveValue(res, theme, key, raw)
            }

            return ResolvedAttributeStore(keys, values, offsets, counts)
        }

        private fun resolveValue(res: Resources, theme: Resources.Theme?, key: Int, rawValue: Int): Int {
            return when (key) {
                Attr.TEXT_SIZE -> {
                    TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_SP,
                        Float.fromBits(rawValue),
                        res.displayMetrics
                    ).toRawBits()
                }
                Attr.PADDING, Attr.PADDING_LEFT, Attr.PADDING_TOP,
                Attr.PADDING_RIGHT, Attr.PADDING_BOTTOM -> {
                    TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        Float.fromBits(rawValue),
                        res.displayMetrics
                    ).toRawBits()
                }
                else -> rawValue
            }
        }
    }
}
