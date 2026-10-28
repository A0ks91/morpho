package com.morpho.core.inflation

import android.content.Context
import android.graphics.Color
import android.util.Log
import android.util.LruCache
import android.util.SparseArray
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.TypedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ThreadLocalBuffers
import com.morpho.core.render.Attr
import com.morpho.core.render.ResourceResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.graphics.toColorInt

object AsyncAttributePipeline {
    private val colorCache = LruCache<String, Int>(256)
    private val dimCache = LruCache<Int, Int>(128)

    suspend fun resolveToPacked(blueprint: ViewBlueprint): PackedAttributeArray = withContext(Dispatchers.Default) {
        val size = blueprint.attrs.size()
        val keys = ThreadLocalBuffers.intArray(size).also {
            if (it.size >= size) it else IntArray(size)
        }
        val values = IntArray(size)

        for (i in 0 until size) {
            val key = blueprint.attrs.keyAt(i)
            val value = blueprint.attrs.valueAt(i)
            keys[i] = key
            values[i] = when (key) {
                Attr.TEXT_COLOR, Attr.BACKGROUND -> resolveColorToInt(value)
                Attr.PADDING, Attr.PADDING_LEFT, Attr.PADDING_TOP,
                Attr.PADDING_RIGHT, Attr.PADDING_BOTTOM,
                Attr.TEXT_SIZE -> (value as? Number)?.toInt() ?: 0
                else -> {
                    when (value) {
                        is Int -> value
                        is Float -> value.toRawBits()
                        is Boolean -> if (value) 1 else 0
                        else -> 0
                    }
                }
            }
        }

        PackedAttributeArray.from(keys, values)
    }

    suspend fun resolve(context: Context, blueprint: ViewBlueprint): ViewBlueprint = withContext(Dispatchers.Default) {
        val resolvedAttrs = SparseArray<Any?>(blueprint.attrs.size())
        val metrics = context.resources.displayMetrics
        val density = metrics.density.toInt()

        for (i in 0 until blueprint.attrs.size()) {
            val key = blueprint.attrs.keyAt(i)
            val value = blueprint.attrs.valueAt(i)

            val resolved = when (key) {
                Attr.TEXT_COLOR, Attr.BACKGROUND -> resolveColor(value)
                Attr.PADDING, Attr.PADDING_LEFT, Attr.PADDING_TOP,
                Attr.PADDING_RIGHT, Attr.PADDING_BOTTOM -> resolveDim(value, density)
                Attr.TEXT_SIZE -> resolveTextSize(value, density)
                else -> resolveResourceIfNeeded(context, value)
            }
            resolvedAttrs.put(key, resolved)
        }

        val resolvedChildren = blueprint.children.map { resolve(context, it) }

        blueprint.copy(
            attrs = resolvedAttrs,
            children = resolvedChildren,
            typedAttrs = blueprint.typedAttrs?.copy(),
            packedAttrs = blueprint.packedAttrs?.copy()
        )
    }

    // Manual dimension pattern check - avoids Regex allocation
    private fun isDimension(value: String): Boolean {
        val trimmed = value.trim()
        val len = trimmed.length
        if (len < 3) return false
        var i = len - 1
        while (i >= 0) {
            val c = trimmed[i]
            if (c.isDigit() || c == '.' || c == '-') break
            i--
        }
        if (i < 0 || i == len - 1) return false
        val unit = trimmed.substring(i + 1).lowercase()
        return unit in setOf("dp", "sp", "px", "dip", "mm", "in", "pt")
    }

    private fun resolveResourceIfNeeded(context: Context, value: Any?): Any? {
        if (value is String && (value.startsWith("@") || isDimension(value))) {
            return ResourceResolver.resolve(context, value) ?: value
        }
        return value
    }

    private fun resolveColorToInt(value: Any?): Int {
        if (value is Int) return value
        if (value is String && value.startsWith("#")) {
            var result = colorCache.get(value)
            if (result == null) {
                result = try {
                    value.toColorInt()
                } catch (e: Exception) {
                    Log.w("AsyncAttributePipeline", "Failed to parse color: $value", e)
                    Color.BLACK
                }
                colorCache.put(value, result)
            }
            return result
        }
        return 0
    }

    private fun resolveColor(value: Any?): Any? {
        if (value is String && value.startsWith("#")) {
            var result = colorCache.get(value)
            if (result == null) {
                result = try {
                    value.toColorInt()
                } catch (e: Exception) {
                    Log.w("AsyncAttributePipeline", "Failed to parse color: $value", e)
                    Color.BLACK
                }
                colorCache.put(value, result)
            }
            return result
        }
        if (value is Int) return value
        return value
    }

    private fun resolveDim(value: Any?, density: Int): Any? {
        return (value as? Number)?.let { (it.toFloat() * density).toInt() } ?: value
    }

    private fun resolveTextSize(value: Any?, density: Int): Any? {
        return (value as? Number)?.let { (it.toFloat() * density).toInt() } ?: value
    }

    fun clearCache() {
        colorCache.evictAll()
        dimCache.evictAll()
    }
}
