package com.morpho.core.view

import android.view.View
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap

public object ViewFactoryRegistry {
    // Built-in adapter types - all registered adapters get fast O(1) array lookup
    // Add new types here AND register them in Morpho.initialize() for best performance
    private val builtin = arrayOfNulls<ViewAdapter<out View>>(35)
    private val dynamic = ConcurrentHashMap<String, ViewAdapter<out View>>()
    private val classAdapters = ConcurrentHashMap<Class<*>, ViewAdapter<out View>>()

    public fun register(
        type: String,
        adapter: ViewAdapter<out View>,
    ) {
        val idx = builtinIndex(type)
        if (idx >= 0) {
            builtin[idx] = adapter
        } else {
            dynamic[type] = adapter
        }
        // Per-class resolutions cached before this registration are stale now.
        clearLookups()
    }

    public fun batchRegister(entries: Array<Pair<String, ViewAdapter<out View>>>) {
        for ((type, adapter) in entries) register(type, adapter)
    }

    public fun batchRegister(map: Map<String, ViewAdapter<out View>>) {
        for ((type, adapter) in map) register(type, adapter)
    }

    public fun getAdapter(type: String): ViewAdapter<out View>? {
        val idx = builtinIndex(type)
        if (idx >= 0) return builtin[idx]
        return dynamic[type]
    }

    /** Adapter for [type], or the FrameLayout adapter when the type is unknown, so an unknown view never crashes inflation. */
    public fun getAdapterOrFallback(type: String): ViewAdapter<out View>? = getAdapter(type) ?: getAdapter("FrameLayout")

    // Resolved superclass-chain results cached per concrete class (#21).
    private val classLookupCache = java.util.concurrent.ConcurrentHashMap<Class<*>, ViewAdapter<out View>>()

    // A concurrent map cannot hold null, so classes with no adapter are remembered in a set.
    private val noAdapter: MutableSet<Class<*>> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    public fun getAdapterByView(view: View): ViewAdapter<out View>? {
        val concrete = view.javaClass
        classLookupCache[concrete]?.let { return it }
        if (concrete in noAdapter) return null
        var cls: Class<*>? = concrete
        while (cls != null) {
            classAdapters[cls]?.let {
                classLookupCache[concrete] = it
                return it
            }
            cls = cls.superclass
        }
        val idx = builtinIndex(concrete.simpleName)
        val resolved = if (idx >= 0) builtin[idx] else dynamic[concrete.simpleName]
        if (resolved != null) classLookupCache[concrete] = resolved else noAdapter.add(concrete)
        return resolved
    }

    /** Removes the adapter for [type] and drops cached lookups so views resolve again. */
    public fun unregister(type: String) {
        val idx = builtinIndex(type)
        if (idx >= 0) builtin[idx] = null else dynamic.remove(type)
        clearLookups()
    }

    private fun clearLookups() {
        classLookupCache.clear()
        noAdapter.clear()
    }

    public fun isRegistered(type: String): Boolean {
        val idx = builtinIndex(type)
        return if (idx >= 0) builtin[idx] != null else dynamic.containsKey(type)
    }

    public fun clear() {
        builtin.fill(null)
        dynamic.clear()
        classAdapters.clear()
        clearLookups()
    }

    private fun builtinIndex(type: String): Int =
        when (type) {
            // Basic views (0-7)
            "TextView" -> 0
            "LinearLayout" -> 1
            "ImageView" -> 2
            "Button" -> 3
            "ScrollView" -> 4
            "RecyclerView" -> 5
            "FrameLayout" -> 6
            "MorphoTextureView" -> 7

            // Layout containers (8-15)
            "ConstraintLayout" -> 8
            "CoordinatorLayout" -> 9
            "GridLayout" -> 10
            "HorizontalScrollView" -> 11
            "NestedScrollView" -> 12
            "ViewPager2" -> 13
            "Toolbar" -> 14
            "TabLayout" -> 15

            // Material & advanced widgets (16-23)
            "CardView" -> 16
            "Chip" -> 17
            "ChipGroup" -> 18
            "MaterialButton" -> 19
            "ExtendedFloatingActionButton" -> 20
            "BottomNavigationView" -> 21
            "SwitchCompat" -> 22
            "ProgressBar" -> 23

            // Legacy & specialized (24-31)
            "ListView" -> 24
            "GridView" -> 25
            "RatingBar" -> 26
            "WebView" -> 27
            "TextInputLayout" -> 28
            "ComposeView" -> 29
            "MorphoOptimizedViewGroup" -> 30
            // Index 31 reserved for future use

            // Additional widget adapters (32-34)
            "NumberPicker" -> 32
            "TimePicker" -> 33
            "DatePicker" -> 34

            else -> -1
        }
}
