package com.morpho.core.events

import java.util.concurrent.ConcurrentHashMap

/**
 * Registry for whitelisted action handlers.
 * Security: Only actions registered here can be executed from a layout.
 */
public object ActionRegistry {
    private val handlers = ConcurrentHashMap<String, ActionHandler>()

    public fun register(name: String, handler: ActionHandler) {
        handlers[name] = handler
    }

    public fun unregister(name: String) {
        handlers.remove(name)
    }

    public fun getHandler(name: String): ActionHandler? {
        return handlers[name]
    }
}
