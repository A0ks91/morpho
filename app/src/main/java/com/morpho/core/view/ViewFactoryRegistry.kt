package com.morpho.core.view

import android.view.View
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap

object ViewFactoryRegistry {
    private val builtin = arrayOfNulls<ViewAdapter<out View>>(8)
    private val dynamic = ConcurrentHashMap<String, ViewAdapter<out View>>()
    private val classAdapters = ConcurrentHashMap<Class<*>, ViewAdapter<out View>>()

    fun register(type: String, adapter: ViewAdapter<out View>) {
        val idx = builtinIndex(type)
        if (idx >= 0) builtin[idx] = adapter
        else dynamic[type] = adapter
    }

    fun batchRegister(entries: Array<Pair<String, ViewAdapter<out View>>>) {
        for ((type, adapter) in entries) register(type, adapter)
    }

    fun batchRegister(map: Map<String, ViewAdapter<out View>>) {
        for ((type, adapter) in map) register(type, adapter)
    }

    fun getAdapter(type: String): ViewAdapter<out View>? {
        val idx = builtinIndex(type)
        if (idx >= 0) return builtin[idx]
        return dynamic[type]
    }

    fun getAdapterByView(view: View): ViewAdapter<out View>? {
        var cls: Class<*>? = view.javaClass
        while (cls != null) {
            classAdapters[cls]?.let { return it }
            cls = cls.superclass
        }
        val idx = builtinIndex(view.javaClass.simpleName)
        if (idx >= 0) return builtin[idx]
        return dynamic[view.javaClass.simpleName]
    }

    fun isRegistered(type: String): Boolean {
        val idx = builtinIndex(type)
        return if (idx >= 0) builtin[idx] != null else dynamic.containsKey(type)
    }

    fun clear() {
        builtin.fill(null)
        dynamic.clear()
        classAdapters.clear()
    }

    private fun builtinIndex(type: String): Int = when (type) {
        "TextView" -> 0
        "LinearLayout" -> 1
        "ImageView" -> 2
        "Button" -> 3
        "ScrollView" -> 4
        "RecyclerView" -> 5
        "FrameLayout" -> 6
        "MorphoTextureView" -> 7
        else -> -1
    }
}
