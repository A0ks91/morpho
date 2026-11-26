package com.morpho.core.events

import java.util.concurrent.ConcurrentHashMap

/**
 * Registry for whitelisted action handlers.
 * Security: Only actions registered here can be executed from a layout.
 */
internal object ActionRegistry {
    private val handlers = ConcurrentHashMap<String, ActionHandler>()

    fun register(name: String, handler: ActionHandler) {
        handlers[name] = handler
    }

    fun getHandler(name: String): ActionHandler? {
        return handlers[name]
    }
}
