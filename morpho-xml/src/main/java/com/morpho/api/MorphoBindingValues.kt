package com.morpho.api

import android.os.Bundle

/**
 * Remembers the last value a binding resolved to, per screen, so a restored screen shows real
 * content on its first frame instead of an empty view waiting for data.
 *
 * Why this exists next to MorphoViewState: hierarchy state keeps what a widget holds for itself
 * (an EditText's text, a CheckBox's checked state, a ScrollView's position), but a TextView does not
 * save its text and a binding that sets one leaves no trace to restore. Recording the value the
 * binding applied closes that gap, and the binding still refreshes when fresh data arrives, so a
 * stale value is replaced rather than trusted.
 *
 * Values are kept per screen key, bounded, and never persisted to disk by this class: a caller saves
 * the bundle it gets from [save] wherever that screen's state already goes.
 */
public object MorphoBindingValues {
    /** How many screens keep their last values at once. */
    private const val MAX_SCREENS = 16

    private val screens =
        object : LinkedHashMap<String, MutableMap<Int, Any?>>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MutableMap<Int, Any?>>?) =
                size > MAX_SCREENS
        }

    /** Records the value [value] that a binding applied to attribute [attrId] on screen [cacheKey]. */
    @JvmStatic
    public fun record(
        cacheKey: String,
        attrId: Int,
        value: Any?,
    ) {
        if (value == null) return
        synchronized(screens) {
            screens.getOrPut(cacheKey) { HashMap() }[attrId] = value
        }
    }

    /** The values recorded for [cacheKey], or an empty map. */
    @JvmStatic
    public fun snapshot(cacheKey: String): Map<Int, Any?> = synchronized(screens) { screens[cacheKey]?.toMap() ?: emptyMap() }

    /**
     * Packs the values for [cacheKey] into a bundle, for a caller that persists screen state.
     * Only types a Bundle can carry are kept; anything else is dropped rather than failing.
     */
    @JvmStatic
    public fun save(cacheKey: String): Bundle {
        val out = Bundle()
        for ((attrId, value) in snapshot(cacheKey)) {
            when (value) {
                is Int -> out.putInt(attrId.toString(), value)
                is Long -> out.putLong(attrId.toString(), value)
                is Float -> out.putFloat(attrId.toString(), value)
                is Double -> out.putDouble(attrId.toString(), value)
                is Boolean -> out.putBoolean(attrId.toString(), value)
                is String -> out.putString(attrId.toString(), value)
            }
        }
        return out
    }

    /** Reads back what [save] packed, into the record for [cacheKey]. A null bundle does nothing. */
    @JvmStatic
    public fun restore(
        cacheKey: String,
        state: Bundle?,
    ) {
        state ?: return
        for (key in state.keySet()) {
            val attrId = key.toIntOrNull() ?: continue
            record(cacheKey, attrId, state.get(key))
        }
    }

    /** Forgets one screen's values, or every screen's when [cacheKey] is null. */
    @JvmStatic
    public fun clear(cacheKey: String? = null) {
        synchronized(screens) {
            if (cacheKey == null) screens.clear() else screens.remove(cacheKey)
        }
    }
}
