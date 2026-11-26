package com.morpho.view.adapter

import android.content.Context
import android.util.SparseArray
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import androidx.core.util.size

internal class RecyclerViewAdapter : ViewAdapter<RecyclerView> {
    private val viewHolderCache = ConcurrentHashMap<Int, RecyclerView.ViewHolder>()
    private val holderPool = RecyclerView.RecycledViewPool()
    private var cacheSize = 10
    private val attrCache = SimpleCache<String>(cacheSize * 10)
    private val viewIdCounter = AtomicInteger(0)

    override fun createView(context: Context): RecyclerView {
        return RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            setRecycledViewPool(holderPool)
        }
    }

    override fun applyAttributes(view: RecyclerView, blueprint: ViewBlueprint) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)
        
        for (i in 0 until blueprint.attrs.size) {
            val key = blueprint.attrs.keyAt(i)
            when (key) {
                Attr.ORIENTATION -> {}
                Attr.SRC -> {}
            }
        }
    }
    
    override fun reset(view: RecyclerView) {
        view.removeAllViews()
        viewHolderCache.clear()
    }

    fun cacheAttr(viewId: String, attrs: SparseArray<Any?>) {
        attrCache.put(viewId, attrs)
    }

    fun getCachedAttr(viewId: String): SparseArray<Any?>? {
        return attrCache.remove(viewId)
    }

    fun cacheHolder(position: Int, holder: RecyclerView.ViewHolder) {
        viewHolderCache[position] = holder
    }

    fun getCachedHolder(position: Int): RecyclerView.ViewHolder? {
        return viewHolderCache.remove(position)
    }

    fun clearCache() {
        viewHolderCache.clear()
        attrCache.clear()
    }

    fun setCacheSize(size: Int) {
        cacheSize = size
    }

    fun preloadCache(recyclerView: RecyclerView, count: Int) {
        repeat(count) { position ->
            getCachedHolder(position)
        }
    }
    
    fun generateViewId(): Int = viewIdCounter.incrementAndGet()
}

internal class SimpleCache<K>(private val maxSize: Int) {
    private val cache = ConcurrentHashMap<K, SparseArray<Any?>?>()
    
    fun put(key: K, value: SparseArray<Any?>) {
        if (cache.size >= maxSize) {
            cache.keys().nextElement()?.let { cache.remove(it) }
        }
        cache[key] = value
    }
    
    fun remove(key: K): SparseArray<Any?>? = cache.remove(key)
    
    fun clear() = cache.clear()
}