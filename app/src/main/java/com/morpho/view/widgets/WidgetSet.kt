package com.morpho.view.widgets

/**
 * One group of view types that registers itself with the view registry. Core, AppCompat, Material and extras are
 * separate sets so a host that never uses a group never loads its classes.
 */
internal interface WidgetSet {
    fun register()
}

/** Registers every built-in set, in a fixed order. Later sets win when two register the same type. */
internal object WidgetSets {
    private val all: List<WidgetSet> get() = listOf(CoreWidgets, AppCompatWidgets, MaterialWidgets, ExtrasWidgets)

    fun registerAll() {
        for (set in all) set.register()
    }
}
