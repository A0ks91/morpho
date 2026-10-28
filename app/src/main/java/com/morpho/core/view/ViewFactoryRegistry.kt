package com.morpho.core.view

import android.view.View
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap

object ViewFactoryRegistry {
    // Built-in adapter types - all registered adapters get fast O(1) array lookup
    // Add new types here AND register them in Morpho.initialize() for best performance
    private val builtin = arrayOfNulls<ViewAdapter<out View>>(35)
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
