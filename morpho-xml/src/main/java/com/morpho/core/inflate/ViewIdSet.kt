package com.morpho.core.inflate

/**
 * The view ids of one tree being inflated, so two blueprint ids that land on the same View id fail loudly.
 *
 * A `HashMap<Int, String>` boxes every key and every value on a path that runs once per node. This is a flat
 * int array with linear probing and the blueprint id kept beside its slot, so the common case is one hash and
 * one comparison. Slot 0 is empty; [ViewInflator.stableViewId] never returns 0.
 */
internal class ViewIdSet {
    private var keys = IntArray(64)
    private var names = arrayOfNulls<String>(64)
    private var size = 0

    /** Null when [name] takes [viewId]; otherwise the different id that already holds it. */
    fun add(
        viewId: Int,
        name: String,
    ): String? {
        if (viewId == 0) return null
        if ((size + 1) * 2 > keys.size) grow()
        var i = mix(viewId) and (keys.size - 1)
        while (true) {
            val k = keys[i]
            if (k == 0) {
                keys[i] = viewId
                names[i] = name
                size++
                return null
            }
            if (k == viewId) {
                val held = names[i]
                return if (held == name) null else held ?: name
            }
            i = (i + 1) and (keys.size - 1)
        }
    }

    private fun grow() {
        val oldKeys = keys
        val oldNames = names
        keys = IntArray(oldKeys.size * 2)
        names = arrayOfNulls(oldKeys.size * 2)
        size = 0
        for (i in oldKeys.indices) {
            val k = oldKeys[i]
            if (k != 0) add(k, oldNames[i] ?: "")
        }
    }

    private fun mix(x: Int): Int {
        var h = x * -0x61c88647
        h = h xor (h ushr 16)
        return h
    }
}
