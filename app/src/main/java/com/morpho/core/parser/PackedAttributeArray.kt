package com.morpho.core.parser

class PackedAttributeArray private constructor(
    private val pairs: LongArray
) {
    val size: Int get() = pairs.size

    val keys: IntArray get() {
        val k = IntArray(pairs.size)
        for (i in pairs.indices) k[i] = (pairs[i] ushr 32).toInt()
        return k
    }

    val values: IntArray get() {
        val v = IntArray(pairs.size)
        for (i in pairs.indices) v[i] = pairs[i].toInt()
        return v
    }

    fun getInt(key: Int, default: Int = 0): Int {
        for (i in pairs.indices) {
            if ((pairs[i] ushr 32).toInt() == key) return pairs[i].toInt()
        }
        return default
    }

    fun getFloat(key: Int, default: Float = 0f): Float {
        for (i in pairs.indices) {
            if ((pairs[i] ushr 32).toInt() == key) return Float.fromBits(pairs[i].toInt())
        }
        return default
    }

    fun getBoolean(key: Int, default: Boolean = false): Boolean {
        for (i in pairs.indices) {
            if ((pairs[i] ushr 32).toInt() == key) return pairs[i].toInt() != 0
        }
        return default
    }

    fun getString(key: Int): String? = null

    fun hasKey(key: Int): Boolean {
        for (i in pairs.indices) {
            if ((pairs[i] ushr 32).toInt() == key) return true
        }
        return false
    }

    fun toSparseArray(): android.util.SparseArray<Any?> {
        val arr = android.util.SparseArray<Any?>(pairs.size)
        for (i in pairs.indices) {
            arr.put((pairs[i] ushr 32).toInt(), pairs[i].toInt())
        }
        return arr
    }

    companion object {
        fun from(keys: IntArray, values: IntArray): PackedAttributeArray {
            val n = keys.size
            val sorted = Array(n) { i -> (keys[i].toLong() shl 32) or (values[i].toLong() and 0xFFFFFFFFL) }
            sortPairs(sorted)
            return PackedAttributeArray(LongArray(n).also { for (i in 0 until n) it[i] = sorted[i] })
        }

        fun fromSparseArray(sparse: android.util.SparseArray<Any?>): PackedAttributeArray? {
            if (sparse.size() == 0) return null
            val keys = IntArray(sparse.size())
            val values = IntArray(sparse.size())
            for (i in 0 until sparse.size()) {
                keys[i] = sparse.keyAt(i)
                values[i] = packValue(sparse.valueAt(i))
            }
            return from(keys, values)
        }

        private fun packValue(value: Any?): Int = when (value) {
            is Int -> value
            is Float -> value.toRawBits()
            is Boolean -> if (value) 1 else 0
            is Double -> value.toFloat().toRawBits()
            is Long -> value.toInt()
            is String -> try { value.toInt() } catch (_: NumberFormatException) { 0 }
            else -> 0
        }

        private fun sortPairs(pairs: Array<Long>) {
            if (pairs.size <= 1) return
            val stack = IntArray(32)
            var top = 0
            stack[top++] = 0
            stack[top++] = pairs.size - 1
            while (top >= 2) {
                val high = stack[--top]
                val low = stack[--top]
                if (low >= high) continue
                val pivot = pairs[(low + high) ushr 1]
                var i = low
                var j = high
                while (i <= j) {
                    while (pairs[i] ushr 32 < pivot ushr 32) i++
                    while (pairs[j] ushr 32 > pivot ushr 32) j--
                    if (i <= j) {
                        val tmp = pairs[i]; pairs[i] = pairs[j]; pairs[j] = tmp
                        i++; j--
                    }
                }
                if (low < j) { stack[top++] = low; stack[top++] = j }
                if (i < high) { stack[top++] = i; stack[top++] = high }
            }
        }
    }
}
