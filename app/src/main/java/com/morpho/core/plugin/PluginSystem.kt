package com.morpho.core.plugin

import android.content.Context
import android.view.View
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter

class PluginSystem private constructor() {
    private val plugins = mutableMapOf<String, MorphoPlugin>()
    private val initialized = mutableSetOf<String>()

    companion object {
        @Volatile private var instance: PluginSystem? = null
        fun getInstance(): PluginSystem = instance ?: synchronized(this) {
            instance ?: PluginSystem().also { instance = it }
        }
    }

    fun register(plugin: MorphoPlugin) {
        val id = plugin.id
        if (id in plugins) return
        plugins[id] = plugin
    }

    fun initializeAll(context: Context) {
        for ((id, plugin) in plugins) {
            if (id in initialized) continue
            plugin.onInitialize(context)
            plugin.viewAdapters().forEach { (type, adapter) ->
                ViewFactoryRegistry.register(type, adapter)
            }
            initialized.add(id)
        }
    }

    fun getPlugin(id: String): MorphoPlugin? = plugins[id]

    fun initialize(id: String, context: Context) {
        val plugin = plugins[id] ?: return
        if (id in initialized) return
        plugin.onInitialize(context)
        plugin.viewAdapters().forEach { (type, adapter) ->
            ViewFactoryRegistry.register(type, adapter)
        }
        initialized.add(id)
    }

    fun shutdownAll() {
        for ((id, plugin) in plugins) {
            if (id !in initialized) continue
            plugin.onShutdown()
        }
        initialized.clear()
    }

    fun isInitialized(id: String): Boolean = id in initialized
}

interface MorphoPlugin {
    val id: String
    val version: String
    fun onInitialize(context: Context)
    fun onShutdown() {}
    fun viewAdapters(): Map<String, ViewAdapter<out View>> = emptyMap()
}
