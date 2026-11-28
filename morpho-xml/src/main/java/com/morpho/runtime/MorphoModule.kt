package com.morpho.runtime

import android.content.Context
import android.view.View
import com.morpho.core.events.ActionHandler
import com.morpho.view.adapter.ViewAdapter

/**
 * Entry point of code that is loaded into the running app (see [MorphoModules]).
 *
 * Implementations need a public no-argument constructor. [install] is called once per load and
 * everything it registers is removed again when the module is replaced or unloaded.
 */
public interface MorphoModule {
    public fun install(scope: ModuleScope)
}

/** What a [MorphoModule] can do to the host app. Registrations are undone automatically. */
public interface ModuleScope {
    public val context: Context

    /** Class loader that holds the module's own classes. */
    public val classLoader: ClassLoader

    /** Adds or replaces the adapter for [type] (a view tag such as "MyChart"). */
    public fun registerAdapter(
        type: String,
        adapter: ViewAdapter<out View>,
    )

    /** Adds or replaces a layout action handler named [name]. */
    public fun registerAction(
        name: String,
        handler: ActionHandler,
    )

    /**
     * Adds or replaces the service registered under [key]. This is how a module changes
     * arbitrary app behavior, not just views: the host defines an interface (a pricing
     * engine, a validator, a formatter), reads the current implementation with
     * [MorphoModules.service] at each use site, and a module swaps it at runtime.
     * The previous implementation (often a default the host registered with
     * [MorphoModules.registerService]) is restored when the module is replaced or unloaded.
     */
    public fun registerService(
        key: String,
        service: Any,
    )

    /** Runs [block] when the module is replaced or unloaded. */
    public fun onDispose(block: () -> Unit)
}
