package com.morpho.core.pool

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object ViewPool {
    private val typePool = ConcurrentHashMap<String, TypePoolEntry>()
    private val persistentPool = ConcurrentHashMap<String, View>()

    private var defaultPoolSize = 5
    private var maxPoolSize = 20
    private var enableWarmup = true
    private var evictionPolicy = EvictionPolicy.LRU
    private var enableMetrics = false

    private val metrics = PoolMetrics()

    private class TypePoolEntry(
        val maxSize: Int,
        val queue: ViewQueue
    )

    private class ViewQueue(private val maxSize: Int) {
        private val views = arrayOfNulls<View>(maxSize)
        private var head = 0
        private var count = 0
        private val lock = Any()

        fun offer(view: View): Boolean {
            synchronized(lock) {
                if (count >= maxSize) return false
                views[(head + count) % maxSize] = view
                count++
                return true
            }
        }

        fun poll(): View? {
            synchronized(lock) {
                if (count == 0) return null
                val view = views[head]
                views[head] = null
                head = (head + 1) % maxSize
                count--
                return view
            }
        }

        fun size(): Int = count
    }

    enum class EvictionPolicy {
        LRU, FIFO, PRIORITY
    }

    data class PoolMetrics(
        val hits: AtomicInteger = AtomicInteger(0),
        val misses: AtomicInteger = AtomicInteger(0),
        val evictions: AtomicInteger = AtomicInteger(0),
        val reuseRate: AtomicInteger = AtomicInteger(0)
    )

    var poolSize: Int
        get() = defaultPoolSize
        set(value) { defaultPoolSize = value.coerceIn(1, maxPoolSize) }

    var maxSize: Int
        get() = maxPoolSize
        set(value) { maxPoolSize = value.coerceAtLeast(1) }

    var warmupEnabled: Boolean
        get() = enableWarmup
        set(value) { enableWarmup = value }

    var evictionPolicyConfig: EvictionPolicy
        get() = evictionPolicy
        set(value) { evictionPolicy = value }

    var metricsEnabled: Boolean
        get() = enableMetrics
        set(value) { enableMetrics = value }

    fun configure(config: PoolConfig) {
        defaultPoolSize = config.defaultSize.coerceIn(1, config.maxSize)
        maxPoolSize = config.maxSize
        enableWarmup = config.enableWarmup
    }

    fun getConfig(): PoolConfig = PoolConfig(defaultPoolSize, maxPoolSize, enableWarmup)

    fun warmup(context: Context, types: List<String>, size: Int = defaultPoolSize) {
        if (!enableWarmup) return
        types.forEach { type ->
            val entry = typePool.getOrPut(type) { TypePoolEntry(size, ViewQueue(maxPoolSize.coerceAtMost(size))) }
            val adapter = ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<*>
            adapter?.let { a ->
                val count = size.coerceAtMost(entry.maxSize) - entry.queue.size()
                if (count > 0) {
                    repeat(count) { entry.queue.offer(a.createView(context)) }
                }
            }
        }
    }

    fun warmupFromBlueprints(context: Context, blueprints: Map<String, ViewBlueprint>, countPerType: Int = 2) {
        if (!enableWarmup) return
        val typeCounts = mutableMapOf<String, Int>()
        for (bp in blueprints.values) {
            typeCounts.merge(bp.type, 1) { a, b -> a + b }
            val flat = flattenChildren(bp)
            for (i in flat.indices) {
                typeCounts.merge(flat[i].type, 1) { a, b -> a + b }
            }
        }
        for ((type, freq) in typeCounts) {
            val needed = (countPerType * freq).coerceIn(1, maxPoolSize)
            val entry = typePool.getOrPut(type) { TypePoolEntry(needed, ViewQueue(maxPoolSize.coerceAtMost(needed))) }
            val adapter = ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<*>
            adapter?.let { a ->
                val existing = entry.queue.size()
                val toCreate = (needed - existing).coerceAtLeast(0)
                if (toCreate > 0) {
                    repeat(toCreate) { entry.queue.offer(a.createView(context)) }
                }
            }
        }
    }

    private fun flattenChildren(bp: ViewBlueprint): List<ViewBlueprint> {
        val result = mutableListOf<ViewBlueprint>()
        val children = bp.children
        for (i in children.indices) {
            val child = children[i]
            result.add(child)
            result.addAll(flattenChildren(child))
        }
        return result
    }

    fun acquire(context: Context, type: String, id: String? = null, isPersistent: Boolean = false): View {
        if (isPersistent && id != null) {
            persistentPool[id]?.let {
                (it.parent as? ViewGroup)?.removeView(it)
                metrics.hits.incrementAndGet()
                return it
            }
        }

        val entry = typePool[type]
        val view = entry?.queue?.poll()

        if (view != null) {
            metrics.hits.incrementAndGet()
            return view
        }

        metrics.misses.incrementAndGet()
        return (ViewFactoryRegistry.getAdapter(type) as? ViewAdapter<*>)?.createView(context)
            ?: throw IllegalArgumentException("No adapter registered for type: $type")
    }

    fun release(type: String, view: View) {
        if (persistentPool.values.contains(view)) return

        // Reset view state before returning to pool
        reset(view)

        val entry = typePool.getOrPut(type) { TypePoolEntry(defaultPoolSize, ViewQueue(maxPoolSize)) }
        if (!entry.queue.offer(view)) {
            if (enableMetrics) metrics.evictions.incrementAndGet()
        }
    }

    fun getMetrics(): PoolMetricsSnapshot {
        val totalViews = typePool.values.sumOf { it.queue.size() }
        val hits = metrics.hits.get()
        val misses = metrics.misses.get()
        val hitRate = if (hits + misses > 0) {
            hits.toFloat() / (hits + misses)
        } else 0f
        return PoolMetricsSnapshot(
            hits = hits,
            misses = misses,
            evictions = metrics.evictions.get(),
            totalPooledViews = totalViews,
            poolTypes = typePool.size,
            hitRate = hitRate
        )
    }

    fun resetMetrics() {
        metrics.hits.set(0)
        metrics.misses.set(0)
        metrics.evictions.set(0)
    }

    fun reset(view: View) {
        view.tag = null
        view.visibility = View.VISIBLE
        view.alpha = 1f
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationX = 0f
        view.translationY = 0f
        view.rotation = 0f
        view.rotationX = 0f
        view.rotationY = 0f

        if (view is ViewGroup) {
            view.removeAllViews()
        }
    }

    fun getStats(): PoolStats {
        var totalViews = 0
        typePool.values.forEach { totalViews += it.queue.size() }
        return PoolStats(totalViews, persistentPool.size, typePool.size)
    }

    fun clearTransient() {
        typePool.keys.forEach { typePool.remove(it) }
    }

    fun clearPersistent(id: String) {
        persistentPool.remove(id)
    }

    fun reset() {
        clearTransient()
        persistentPool.clear()
    }
}

data class PoolConfig(
    val defaultSize: Int = 5,
    val maxSize: Int = 20,
    val enableWarmup: Boolean = true
)

data class PoolStats(
    val totalViews: Int,
    val persistentViews: Int,
    val totalPoolTypes: Int
)

data class PoolMetricsSnapshot(
    val hits: Int,
    val misses: Int,
    val evictions: Int,
    val totalPooledViews: Int,
    val poolTypes: Int,
    val hitRate: Float
)
