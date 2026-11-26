package com.morpho.core.parser

import com.morpho.core.render.Attr

class TypedAttributeArray(
    val intKeys: IntArray,
    val intValues: IntArray,
    val floatKeys: IntArray,
    val floatValues: FloatArray,
    val stringKeys: IntArray,
    val stringValues: Array<String?>,
    val boolKeys: IntArray,
    val boolValues: BooleanArray
) {
    // Structural equality: BlueprintDiffer relies on it. Without it every comparison of two
    // separately compiled blueprints reported "changed" and incremental reload never skipped work.
    override fun equals(other: Any?): Boolean =
        other is TypedAttributeArray &&
            intKeys.contentEquals(other.intKeys) && intValues.contentEquals(other.intValues) &&
            floatKeys.contentEquals(other.floatKeys) && floatValues.contentEquals(other.floatValues) &&
            stringKeys.contentEquals(other.stringKeys) && stringValues.contentEquals(other.stringValues) &&
            boolKeys.contentEquals(other.boolKeys) && boolValues.contentEquals(other.boolValues)

    override fun hashCode(): Int {
        var h = intKeys.contentHashCode()
        h = 31 * h + intValues.contentHashCode()
        h = 31 * h + floatValues.contentHashCode()
        h = 31 * h + stringValues.contentHashCode()
        h = 31 * h + boolValues.contentHashCode()
        return h
    }

    fun copy(): TypedAttributeArray = TypedAttributeArray(
        intKeys.copyOf(), intValues.copyOf(),
        floatKeys.copyOf(), floatValues.copyOf(),
        stringKeys.copyOf(), stringValues.copyOf(),
        boolKeys.copyOf(), boolValues.copyOf()
    )

    fun getInt(key: Int, default: Int = 0): Int {
        val idx = intKeys.binarySearch(key)
        return if (idx >= 0) intValues[idx] else default
    }

    fun getFloat(key: Int, default: Float = 0f): Float {
        val idx = floatKeys.binarySearch(key)
        return if (idx >= 0) floatValues[idx] else default
    }

    fun getBoolean(key: Int, default: Boolean = false): Boolean {
        val idx = boolKeys.binarySearch(key)
        return if (idx >= 0) boolValues[idx] else default
    }

    fun getString(key: Int): String? {
        val idx = stringKeys.binarySearch(key)
        return if (idx >= 0) stringValues[idx] else null
    }

    companion object {
        fun fromAttributes(attrs: Map<String, Any>): TypedAttributeArray {
            val intK = mutableListOf<Int>()
            val intV = mutableListOf<Int>()
            val floatK = mutableListOf<Int>()
            val floatV = mutableListOf<Float>()
            val stringK = mutableListOf<Int>()
            val stringV = mutableListOf<String>()
            val boolK = mutableListOf<Int>()
            val boolV = mutableListOf<Boolean>()

            for ((k, v) in attrs) {
                val id = Attr.fromString(k)
                classify(v, id, intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
            }

            sortByKey(intK, intV)
            sortByKey(floatK, floatV)
            sortByKey(stringK, stringV)
            sortByKey(boolK, boolV)

            return TypedAttributeArray(
                intK.toIntArray(), intV.toIntArray(),
                floatK.toIntArray(), floatV.toFloatArray(),
                stringK.toIntArray(), stringV.toTypedArray(),
                boolK.toIntArray(), boolV.toBooleanArray()
            )
        }

        fun fromSparseArray(
            sparse: android.util.SparseArray<Any?>
        ): TypedAttributeArray? {
            val n = sparse.size()
            if (n == 0) return null
            val intK = mutableListOf<Int>()
            val intV = mutableListOf<Int>()
            val floatK = mutableListOf<Int>()
            val floatV = mutableListOf<Float>()
            val stringK = mutableListOf<Int>()
            val stringV = mutableListOf<String>()
            val boolK = mutableListOf<Int>()
            val boolV = mutableListOf<Boolean>()

            for (i in 0 until n) {
                val id = sparse.keyAt(i)
                val v = sparse.valueAt(i)
                classify(v, id, intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
            }

            sortByKey(intK, intV)
            sortByKey(floatK, floatV)
            sortByKey(stringK, stringV)
            sortByKey(boolK, boolV)

            return TypedAttributeArray(
                intK.toIntArray(), intV.toIntArray(),
                floatK.toIntArray(), floatV.toFloatArray(),
                stringK.toIntArray(), stringV.toTypedArray(),
                boolK.toIntArray(), boolV.toBooleanArray()
            )
        }

        private fun classify(
            v: Any?, id: Int,
            intK: MutableList<Int>, intV: MutableList<Int>,
            floatK: MutableList<Int>, floatV: MutableList<Float>,
            stringK: MutableList<Int>, stringV: MutableList<String>,
            boolK: MutableList<Int>, boolV: MutableList<Boolean>
        ) {
            when (v) {
                is Int -> { intK.add(id); intV.add(v) }
                is Float -> { floatK.add(id); floatV.add(v) }
                is Boolean -> { boolK.add(id); boolV.add(v) }
                else -> { stringK.add(id); stringV.add(v.toString()) }
            }
        }

        private fun <T> sortByKey(keys: MutableList<Int>, values: MutableList<T>) {
            if (keys.size <= 1) return
            // Use more efficient sort - convert to array, sort, copy back
            val n = keys.size
            val pairs = Array(n) { i -> Pair(keys[i], values[i]) }
            pairs.sortBy { it.first }
            for (i in 0 until n) {
                keys[i] = pairs[i].first
                values[i] = pairs[i].second
            }
        }
    }
}


