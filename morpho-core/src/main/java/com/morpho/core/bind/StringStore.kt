package com.morpho.core.bind

@com.morpho.annot.MorphoInternalApi public class StringStore(
    private val capacity: Int = 128,
) {
    private val keys = IntArray(capacity)
    private val values = arrayOfNulls<String>(capacity)
    private var size = 0

    public fun put(
        key: Int,
        value: String,
    ) {
        val idx = indexOf(key)
        if (idx >= 0) {
            values[idx] = value
            return
        }
        if (size < capacity) {
            keys[size] = key
            values[size] = value
            size++
        }
    }

    public fun get(key: Int): String? {
        val idx = indexOf(key)
        return if (idx >= 0) values[idx] else null
    }

    public fun remove(key: Int) {
        val idx = indexOf(key)
        if (idx >= 0) {
            val shift = size - idx - 1
            if (shift > 0) {
                keys.copyInto(keys, idx, idx + 1, size)
                values.copyInto(values, idx, idx + 1, size)
            }
            size--
        }
    }

    public fun clear() {
        size = 0
    }

    private fun indexOf(key: Int): Int {
        for (i in 0 until size) if (keys[i] == key) return i
        return -1
    }
}
