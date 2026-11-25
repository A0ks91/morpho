package com.morpho.core.pool

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import com.morpho.core.parser.ViewTemplateCache

object MemoryPressureManager {
    private var onLowMemory: (() -> Unit)? = null
    private var onTrimMemory: ((Int) -> Unit)? = null

    fun setLowMemoryListener(callback: () -> Unit) {
        onLowMemory = callback
    }

    fun setTrimMemoryListener(callback: (Int) -> Unit) {
        onTrimMemory = callback
    }

    fun onTrim(level: Int) {
        when {
            @Suppress("DEPRECATION") level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                ViewTemplateCache.clear()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> {
                ViewTemplateCache.clear()
            }
        }
        onTrimMemory?.invoke(level)
    }

    fun onLowMemory() {
        ViewTemplateCache.clear()
        onLowMemory?.invoke()
    }

    fun clearAllCaches() {
        ViewTemplateCache.clear()
    }

    fun getAvailableMemory(context: Context): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.availMem
    }

    fun isLowMemory(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.lowMemory
    }
}