package com.morpho.view.adapter

import java.lang.reflect.Field
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads a private int field of a library view that offers no getter, so a reset can put the original back.
 * Fields are looked up once per class and name. A missing field or a blocked read gives null, which the row treats
 * as "cannot be restored" (the view is then not reused).
 */
@com.morpho.annot.MorphoInternalApi public object PrivateField {
    private val missing = Any()
    private val cache = ConcurrentHashMap<Pair<Class<*>, String>, Any>()

    @com.morpho.annot.MorphoInternalApi public fun int(
        owner: Any,
        name: String,
    ): Int? {
        val f = field(owner, name)
        return if (f is Field) runCatching { f.getInt(owner) }.getOrNull() else null
    }

    private fun field(
        owner: Any,
        name: String,
    ): Any =
        cache.getOrPut(owner.javaClass to name) {
            var c: Class<*>? = owner.javaClass
            var found: Field? = null
            while (c != null && found == null) {
                found = runCatching { c!!.getDeclaredField(name).also { it.isAccessible = true } }.getOrNull()
                c = c.superclass
            }
            found ?: missing
        }

    /** Same as [int] for a private boolean field. */
    @com.morpho.annot.MorphoInternalApi public fun boolean(
        owner: Any,
        name: String,
    ): Boolean? {
        val f = field(owner, name)
        return if (f is Field) runCatching { f.getBoolean(owner) }.getOrNull() else null
    }
}
