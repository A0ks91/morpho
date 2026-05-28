package com.morpho.core.inflation

import android.content.Context
import android.graphics.Color
import android.util.LruCache
import android.util.SparseArray
import com.morpho.core.render.Attr
import com.morpho.core.render.ResourceResolver
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ThreadLocalBuffers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.util.size
import androidx.core.graphics.toColorInt

private val DIMENSION_PATTERN = Regex("""^\d+(\.\d+)?(dp|sp|px|dip|mm|in|pt)$""", RegexOption.IGNORE_CASE)

object AsyncAttributePipeline {
    private val colorCache = LruCache<String, Int>(256)
    private val dimCache = LruCache<Int, Int>(128)

    suspend fun resolveToPacked(blueprint: ViewBlueprint): PackedAttributeArray = withContext(Dispatchers.Default) {
        val size = blueprint.attrs.size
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
        val resolvedAttrs = SparseArray<Any?>(blueprint.attrs.size)
        val metrics = context.resources.displayMetrics
        val density = metrics.density.toInt()

        for (i in 0 until blueprint.attrs.size) {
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
            children = resolvedChildren
        )
    }

    private fun resolveResourceIfNeeded(context: Context, value: Any?): Any? {
        if (value is String && (value.startsWith("@") || DIMENSION_PATTERN.matches(value.trim()))) {
            return ResourceResolver.resolve(context, value) ?: value
        }
        return value
    }

    private fun resolveColorToInt(value: Any?): Int {
        if (value is Int) return value
        if (value is String && value.startsWith("#")) {
            var result = colorCache.get(value)
            if (result == null) {
                result = try { value.toColorInt() } catch (_: Exception) { Color.BLACK }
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
                result = try { value.toColorInt() } catch (_: Exception) { Color.BLACK }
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
