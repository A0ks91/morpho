package com.morpho.view.widgets

/**
 * One group of view types that registers itself with the view registry. Core, AppCompat, Material, extras and Compose
 * are separate sets in separate modules, so a host that never uses a group never loads its classes.
 */
public interface WidgetSet {
    public fun register()
}

/**
 * Registers the core set, then every optional set whose module is on the classpath, in a fixed order. Optional sets are
 * found by name, so core has no compile-time link to them. Later sets win when two register the same type.
 */
public object WidgetSets {
    private val optional =
        listOf(
            "com.morpho.view.widgets.AppCompatWidgets",
            "com.morpho.view.widgets.MaterialWidgets",
            "com.morpho.view.widgets.ExtrasWidgets",
        )

    public fun registerAll() {
        CoreWidgets.register()
        for (name in optional) {
            val set =
                try {
                    Class.forName(name).getField("INSTANCE").get(null) as? WidgetSet
                } catch (e: ClassNotFoundException) {
                    null
                } catch (e: NoSuchFieldException) {
                    null
                } catch (e: LinkageError) {
                    null
                }
            set?.register()
        }
    }
}
