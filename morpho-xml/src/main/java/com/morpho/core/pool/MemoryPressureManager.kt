package com.morpho.core.pool

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context

@com.morpho.annot.MorphoInternalApi public object MemoryPressureManager {
    private var onLowMemory: (() -> Unit)? = null
    private var onTrimMemory: ((Int) -> Unit)? = null

    fun setLowMemoryListener(callback: () -> Unit) {
        onLowMemory = callback
    }

    fun setTrimMemoryListener(callback: (Int) -> Unit) {
        onTrimMemory = callback
    }

    fun onTrim(level: Int) {
        // Actually free memory: previously this cleared ViewTemplateCache,
        // which nothing ever populated (deep review D21).
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            ViewPool.clearTransient()
        }
        onTrimMemory?.invoke(level)
    }

    fun onLowMemory() {
        ViewPool.clearTransient()
        onLowMemory?.invoke()
    }

    fun clearAllCaches() {
        ViewPool.clearTransient()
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
