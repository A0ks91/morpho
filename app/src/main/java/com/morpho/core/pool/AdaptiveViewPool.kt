package com.morpho.core.pool

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class AdaptiveViewPool {
    private data class AdaptivePoolEntry(
        val maxSize: Int,
        val views: ArrayDeque<View> = ArrayDeque(),
        var hitCount: Long = 0,
        var missCount: Long = 0,
        var optimalSize: Int = 4
    )

    private val pools = ConcurrentHashMap<String, AdaptivePoolEntry>()
    private var globalMaxSize = 20

    private var underPressure = false

    fun setMaxSize(size: Int) { globalMaxSize = size.coerceAtLeast(1) }

    fun setMemoryPressure(pressure: Boolean) { underPressure = pressure }

    fun acquire(context: Context, type: String): View {
        val entry = pools[type]
        val view = entry?.views?.removeFirstOrNull()

        if (view != null) {
            entry.hitCount++
            return view
        }

        if (entry != null) entry.missCount++
        return (ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<*>)?.createView(context)
            ?: throw IllegalArgumentException("No adapter registered for type: $type")
    }

    fun release(type: String, view: View) {
        ViewPool.reset(view)
        val entry = pools.getOrPut(type) { AdaptivePoolEntry(maxSize = globalMaxSize) }
        if (entry.views.size < entry.optimalSize) {
            entry.views.addLast(view)
        }
    }

    fun warmup(context: Context, type: String, count: Int = 3) {
        val adapter = ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<*> ?: return
        val entry = pools.getOrPut(type) { AdaptivePoolEntry(maxSize = globalMaxSize) }
        entry.optimalSize = count.coerceAtMost(entry.maxSize)
        repeat(count.coerceAtMost(entry.maxSize) - entry.views.size) {
            entry.views.addLast(adapter.createView(context))
        }
    }

    fun rebalance() {
        for ((_, entry) in pools) {
            val total = entry.hitCount + entry.missCount
            if (total == 0L) continue
            val hitRate = entry.hitCount.toDouble() / total
            entry.optimalSize = when {
                underPressure -> (entry.optimalSize * 0.5).toInt().coerceAtLeast(1)
                hitRate > 0.8 && entry.missCount > 2 -> (entry.optimalSize * 1.5).toInt()
                hitRate < 0.3 -> (entry.optimalSize * 0.75).toInt().coerceAtLeast(1)
                else -> entry.optimalSize
            }.coerceAtMost(entry.maxSize)
            while (entry.views.size > entry.optimalSize) {
                entry.views.removeFirstOrNull()
            }
        }
    }

    fun getStats(): Map<String, Triple<Int, Long, Long>> {
        return pools.mapValues { (_, entry) ->
            Triple(entry.views.size, entry.hitCount, entry.missCount)
        }
    }

    fun clear() {
        pools.clear()
    }
}
