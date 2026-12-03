package com.morpho.core.render.attrs

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Custom attribute registry for dynamically registered attributes (1000+).
 * Provides thread-safe registration and lookup.
 */
@com.morpho.annot.MorphoInternalApi public object CustomAttributes {
    public const val CUSTOM_ATTR_START: Int = 10000 // was 1000, inside the built-in ID range 1..1444 (review r3 attr-ids)

    /** Layouts come from a server: names they invent must not grow this table forever. */
    public const val MAX_CUSTOM_ATTRS: Int = 16384

    private var table = CustomAttrTable(CUSTOM_ATTR_START, MAX_CUSTOM_ATTRS)

    @JvmStatic
    public fun registerCustomAttr(name: String): Int = table.register(name)

    @JvmStatic
    public fun getCustomAttrId(name: String): Int? = table.idOf(name)

    @JvmStatic
    public fun getCustomAttrName(id: Int): String? = table.nameOf(id)

    @JvmStatic
    public fun getCustomAttrCount(): Int = table.size

    @JvmStatic
    public fun clearCustomAttrs() {
        table.clear()
    }
}

/** Name to id table with a hard cap; registering an existing name never fails, a new name past the cap does. */
@com.morpho.annot.MorphoInternalApi public class CustomAttrTable(
    private val start: Int,
    private val max: Int,
) {
    private val byName = ConcurrentHashMap<String, Int>()
    private val byId = ConcurrentHashMap<Int, String>()
    private val next = AtomicInteger(start)

    public val size: Int get() = byName.size

    public fun register(name: String): Int {
        byName[name]?.let { return it }
        return synchronized(this) {
            byName[name] ?: run {
                if (byName.size >= max) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.RESOURCE, "Too many distinct custom attribute names (max $max)")
                val id = next.getAndIncrement()
                byId[id] = name
                byName[name] = id
                id
            }
        }
    }

    public fun idOf(name: String): Int? = byName[name]

    public fun nameOf(id: Int): String? = byId[id]

    public fun clear() {
        synchronized(this) {
            byName.clear()
            byId.clear()
            next.set(start)
        }
    }
}
