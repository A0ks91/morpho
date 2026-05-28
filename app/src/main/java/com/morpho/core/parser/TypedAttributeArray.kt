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
        fun fromAttributes(attrs: Map<String, Any>, cache: AttrIdCache? = null): TypedAttributeArray {
            val intK = mutableListOf<Int>()
            val intV = mutableListOf<Int>()
            val floatK = mutableListOf<Int>()
            val floatV = mutableListOf<Float>()
            val stringK = mutableListOf<Int>()
            val stringV = mutableListOf<String>()
            val boolK = mutableListOf<Int>()
            val boolV = mutableListOf<Boolean>()

            for ((k, v) in attrs) {
                val id = cache?.get(k) ?: Attr.fromString(k)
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
            sparse: android.util.SparseArray<Any?>,
            cache: AttrIdCache? = null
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
            val n = keys.size
            for (i in 1 until n) {
                val k = keys[i]
                val v = values[i]
                var j = i - 1
                while (j >= 0 && keys[j] > k) {
                    keys[j + 1] = keys[j]
                    values[j + 1] = values[j]
                    j--
                }
                keys[j + 1] = k
                values[j + 1] = v
            }
        }
    }
}


