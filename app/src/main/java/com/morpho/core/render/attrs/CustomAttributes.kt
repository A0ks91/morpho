package com.morpho.core.render.attrs

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Custom attribute registry for dynamically registered attributes (1000+).
 * Provides thread-safe registration and lookup.
 */
internal object CustomAttributes {
    const val CUSTOM_ATTR_START = 10000  // was 1000, inside the built-in ID range 1..1444 (review r3 attr-ids)

    private val customAttrMap = ConcurrentHashMap<String, Int>()
    private val idToName = ConcurrentHashMap<Int, String>()
    private val nextCustomId = AtomicInteger(CUSTOM_ATTR_START)

    @JvmStatic
    fun registerCustomAttr(name: String): Int = customAttrMap.getOrPut(name) {
        val id = nextCustomId.getAndIncrement()
        idToName[id] = name
        id
    }

    @JvmStatic
    fun getCustomAttrId(name: String): Int? = customAttrMap[name]

    @JvmStatic
    fun getCustomAttrName(id: Int): String? = idToName[id]

    @JvmStatic
    fun getCustomAttrCount(): Int = customAttrMap.size

    @JvmStatic
    fun clearCustomAttrs() {
        customAttrMap.clear()
        idToName.clear()
        nextCustomId.set(CUSTOM_ATTR_START)
    }
}