package com.morpho.core.parser

import android.content.Context
import android.util.Log
import android.util.LruCache
import android.view.Choreographer
import com.morpho.core.ir.IRCacheManager
import com.morpho.core.ir.IRDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.ArrayDeque

object HotLayoutTracker {
    private const val WINDOW_SIZE = 64
    private const val FREQUENCY_THRESHOLD = 3
    private const val PRELOAD_BUDGET_MS = 4L

    private val recentKeys = ArrayDeque<String>(WINDOW_SIZE)
    private val frequency = mutableMapOf<String, Int>()
    private val relatedCache = LruCache<String, List<String>>(128)
    private var isPreloading = false

    @Volatile
    var enabled = true

    fun recordAccess(key: String) {
        if (!enabled) return
        frequency[key] = (frequency[key] ?: 0) + 1
        synchronized(recentKeys) {
            if (recentKeys.size >= WINDOW_SIZE) recentKeys.removeFirst()
            recentKeys.addLast(key)
        }
    }

    fun getHotKeys(): List<String> {
        return frequency.filter { it.value >= FREQUENCY_THRESHOLD }.keys.toList()
    }

    fun getRecentlyAccessed(): List<String> = synchronized(recentKeys) { recentKeys.toList() }

    fun preloadIdle(context: Context, scope: CoroutineScope) {
        if (!enabled || isPreloading) return
        isPreloading = true
        Choreographer.getInstance().postFrameCallback(object : Choreographer.FrameCallback {
            private var budgetRemaining = PRELOAD_BUDGET_MS
            private var keysToLoad: MutableList<String>? = null
            private var index = 0

            override fun doFrame(frameTimeNanos: Long) {
                if (keysToLoad == null) {
                    keysToLoad = getHotKeys().toMutableList()
                    val recent = getRecentlyAccessed()
                    recent.forEach { if (it !in keysToLoad!!) keysToLoad!!.add(it) }
                }
                val start = System.nanoTime()
                val list = keysToLoad ?: return
                while (index < list.size) {
                    val key = list[index++]
                    if (ViewTemplateCache.getTemplate(key) != null) continue
                    val bytes = IRCacheManager.load(context, key) ?: continue
                    try {
                        val node = IRDecoder.decode(bytes)
                        val blueprint = BlueprintCompiler().compile(node)
                        ViewTemplateCache.registerTemplate(key, blueprint)
                    } catch (e: Exception) {
                        Log.w("HotLayoutTracker", "Failed to preload layout: $key", e)
                    }
                    budgetRemaining -= (System.nanoTime() - start) / 1_000_000
                    if (budgetRemaining <= 0) break
                }
                if (index < list.size) {
                    budgetRemaining = PRELOAD_BUDGET_MS
                    Choreographer.getInstance().postFrameCallback(this)
                } else {
                    isPreloading = false
                }
            }
        })
    }

    fun clear() {
        frequency.clear()
        relatedCache.evictAll()
        synchronized(recentKeys) { recentKeys.clear() }
        isPreloading = false
    }
}
