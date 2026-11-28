package com.morpho.core.render.attrs

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Custom attribute registry for dynamically registered attributes (1000+).
 * Provides thread-safe registration and lookup.
 */
@com.morpho.annot.MorphoInternalApi public object CustomAttributes {
    const val CUSTOM_ATTR_START = 10000  // was 1000, inside the built-in ID range 1..1444 (review r3 attr-ids)

    /** Layouts come from a server: names they invent must not grow this table forever. */
    const val MAX_CUSTOM_ATTRS = 16384

    private var table = CustomAttrTable(CUSTOM_ATTR_START, MAX_CUSTOM_ATTRS)

    @JvmStatic
    fun registerCustomAttr(name: String): Int = table.register(name)

    @JvmStatic
    fun getCustomAttrId(name: String): Int? = table.idOf(name)

    @JvmStatic
    fun getCustomAttrName(id: Int): String? = table.nameOf(id)

    @JvmStatic
    fun getCustomAttrCount(): Int = table.size

    @JvmStatic
    fun clearCustomAttrs() { table.clear() }
}

/** Name to id table with a hard cap; registering an existing name never fails, a new name past the cap does. */
@com.morpho.annot.MorphoInternalApi public class CustomAttrTable(private val start: Int, private val max: Int) {
    private val byName = ConcurrentHashMap<String, Int>()
    private val byId = ConcurrentHashMap<Int, String>()
    private val next = AtomicInteger(start)

    val size: Int get() = byName.size

    fun register(name: String): Int {
        byName[name]?.let { return it }
        return synchronized(this) {
            byName[name] ?: run {
                check(byName.size < max) { "Too many distinct custom attribute names (max $max)" }
                val id = next.getAndIncrement()
                byId[id] = name
                byName[name] = id
                id
            }
        }
    }

    fun idOf(name: String): Int? = byName[name]
    fun nameOf(id: Int): String? = byId[id]

    fun clear() {
        synchronized(this) { byName.clear(); byId.clear(); next.set(start) }
    }
}
