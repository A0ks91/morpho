package com.morpho.core.view

import android.view.View
import android.view.ViewGroup
import android.view.View.MeasureSpec
import java.util.HashMap
import java.util.concurrent.atomic.AtomicInteger

object ViewPreMeasurementCache {
    private val cache = HashMap<Int, MeasureResult>()
    private val evictionCounter = AtomicInteger(0)
    private const val MAX_CACHE_SIZE = 100
    
    data class MeasureResult(
        val width: Int,
        val height: Int,
        val timestamp: Long
    )

    fun cache(viewId: Int, width: Int, height: Int) {
        if (cache.size > MAX_CACHE_SIZE) {
            evictStale()
        }
        cache[viewId] = MeasureResult(width, height, System.currentTimeMillis())
    }

    fun get(viewId: Int): MeasureResult? {
        val result = cache[viewId] ?: return null
        
        if (System.currentTimeMillis() - result.timestamp > 5000) {
            cache.remove(viewId)
            return null
        }
        
        return result
    }

    fun hasCached(viewId: Int): Boolean = cache.containsKey(viewId)

    private fun evictStale() {
        val staleKeys = cache.filter { System.currentTimeMillis() - it.value.timestamp > 5000 }.keys
        staleKeys.forEach { cache.remove(it) }
        
        if (cache.size > MAX_CACHE_SIZE / 2) {
            val oldestKeys = cache.entries.sortedBy { it.value.timestamp }.take(MAX_CACHE_SIZE / 4).map { it.key }
            oldestKeys.forEach { cache.remove(it) }
        }
    }

    fun invalidate(viewId: Int) {
        cache.remove(viewId)
    }

    fun clear() {
        cache.clear()
    }

    fun getCacheSize(): Int = cache.size
}

object ViewMeasurer {
    fun preMeasure(view: View, widthSpec: Int, heightSpec: Int): Pair<Int, Int> {
        val viewId = view.id
        
        if (ViewPreMeasurementCache.hasCached(viewId)) {
            val cached = ViewPreMeasurementCache.get(viewId)
            if (cached != null) {
                return Pair(cached.width, cached.height)
            }
        }

        view.measure(widthSpec, heightSpec)
        val width = view.measuredWidth
        val height = view.measuredHeight

        ViewPreMeasurementCache.cache(viewId, width, height)
        
        return Pair(width, height)
    }

    fun invalidateAll() {
        ViewPreMeasurementCache.clear()
    }
}