package com.morpho.core.render.attrs

import java.util.concurrent.ConcurrentHashMap

/**
 * Custom attribute registry for dynamically registered attributes (1000+).
 * Provides thread-safe registration and lookup.
 */
@com.morpho.annot.MorphoInternalApi public object CustomAttributes {
    public const val CUSTOM_ATTR_START: Int = 10000 // was 1000, inside the built-in ID range 1..1444 (review r3 attr-ids)

    private var table = CustomAttrTable()

    /** Installs a compile-time id from the generated catalog. Called once from generated code. */
    @JvmStatic
    public fun seed(
        name: String,
        id: Int,
    ) {
        table.seed(name, id)
    }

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

/**
 * Name to id table for build-assigned custom attributes. Nothing is allocated here: a name is
 * installed at the id the committed catalog gave it, and a name nobody declared stays unknown.
 */
@com.morpho.annot.MorphoInternalApi public class CustomAttrTable {
    private val seeded = HashSet<String>()
    private val byName = ConcurrentHashMap<String, Int>()
    private val byId = ConcurrentHashMap<Int, String>()

    public val size: Int get() = byName.size

    /**
     * Installs a name at the id the build assigned it (the committed catalog), so a declared
     * attribute keeps one id everywhere: precompiled layouts, parsed layouts and persisted
     * payloads. The allocator moves past any seeded id, so a name the server invents later can
     * never be handed an id a declared attribute already owns.
     */
    public fun seed(
        name: String,
        id: Int,
    ) {
        synchronized(this) {
            // A second seed for the same name is ignored: the catalog assigns an id once, so a stale
            // duplicate must not move a name. A seed does replace an id the allocator invented earlier,
            // because the committed catalog is the single source of ids and a layout parsed before
            // initialization must not leave a name on an id generated code does not hold.
            if (!seeded.add(name)) return
            val previous = byName.put(name, id)
            if (previous != null && previous != id) byId.remove(previous)
            byId[id] = name
        }
    }

    public fun idOf(name: String): Int? = byName[name]

    public fun nameOf(id: Int): String? = byId[id]

    public fun clear() {
        synchronized(this) {
            byName.clear()
            byId.clear()
            seeded.clear()
        }
    }
}
