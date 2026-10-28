package com.morpho.core.parser

import android.content.Context
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder

object BuiltMirLoader {

    private var initialized = false
    private val cache = mutableMapOf<String, ViewBlueprint>()

    fun loadFromAssets(context: Context, layoutName: String): ViewBlueprint? {
        cache[layoutName]?.let { return it }

        val stream = try {
            context.assets.open("mir/$layoutName.mir")
        } catch (e: Exception) {
            Log.d("BuiltMirLoader", "Layout not found in assets: $layoutName", e)
            return null
        }

        val bytes = stream.use { it.readBytes() }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val reader = MrphBlueprintReader(buf)
        val blueprint = reader.readAll()
        cache[layoutName] = blueprint
        return blueprint
    }

    fun hasLayout(context: Context, layoutName: String): Boolean {
        if (layoutName in cache) return true
        return try {
            context.assets.open("mir/$layoutName.mir").use { true }
        } catch (e: Exception) {
            Log.d("BuiltMirLoader", "Layout not found in assets: $layoutName", e)
            false
        }
    }

    fun preload(context: Context, vararg names: String) {
        for (name in names) loadFromAssets(context, name)
    }

    fun clearCache() {
        cache.clear()
    }

    fun init() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
        }
    }
}
