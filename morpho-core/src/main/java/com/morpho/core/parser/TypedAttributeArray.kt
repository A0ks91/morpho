package com.morpho.core.parser
import androidx.core.util.size

import com.morpho.core.render.Attr

public class TypedAttributeArray(
    public val intKeys: IntArray,
    public val intValues: IntArray,
    public val floatKeys: IntArray,
    public val floatValues: FloatArray,
    public val stringKeys: IntArray,
    public val stringValues: Array<String?>,
    public val boolKeys: IntArray,
    public val boolValues: BooleanArray,
) {
    // Structural equality: BlueprintDiffer relies on it. Without it every comparison of two
    // separately compiled blueprints reported "changed" and incremental reload never skipped work.
    override fun equals(other: Any?): Boolean =
        other is TypedAttributeArray &&
            intKeys.contentEquals(other.intKeys) &&
            intValues.contentEquals(other.intValues) &&
            floatKeys.contentEquals(other.floatKeys) &&
            floatValues.contentEquals(other.floatValues) &&
            stringKeys.contentEquals(other.stringKeys) &&
            stringValues.contentEquals(other.stringValues) &&
            boolKeys.contentEquals(other.boolKeys) &&
            boolValues.contentEquals(other.boolValues)

    override fun hashCode(): Int {
        var h = intKeys.contentHashCode()
        h = 31 * h + intValues.contentHashCode()
        h = 31 * h + floatValues.contentHashCode()
        h = 31 * h + stringValues.contentHashCode()
        h = 31 * h + boolValues.contentHashCode()
        return h
    }

    public fun copy(): TypedAttributeArray =
        TypedAttributeArray(
            intKeys.copyOf(),
            intValues.copyOf(),
            floatKeys.copyOf(),
            floatValues.copyOf(),
            stringKeys.copyOf(),
            stringValues.copyOf(),
            boolKeys.copyOf(),
            boolValues.copyOf(),
        )

    /** True when any bucket holds [key]. */
    public fun hasKey(key: Int): Boolean =
        intKeys.binarySearch(key) >= 0 ||
            floatKeys.binarySearch(key) >= 0 ||
            boolKeys.binarySearch(key) >= 0 ||
            stringKeys.binarySearch(key) >= 0

    public fun getInt(
        key: Int,
        default: Int = 0,
    ): Int {
        val idx = intKeys.binarySearch(key)
        return if (idx >= 0) intValues[idx] else default
    }

    public fun getFloat(
        key: Int,
        default: Float = 0f,
    ): Float {
        val idx = floatKeys.binarySearch(key)
        return if (idx >= 0) floatValues[idx] else default
    }

    public fun getBoolean(
        key: Int,
        default: Boolean = false,
    ): Boolean {
        val idx = boolKeys.binarySearch(key)
        return if (idx >= 0) boolValues[idx] else default
    }

    public fun getString(key: Int): String? {
        val idx = stringKeys.binarySearch(key)
        return if (idx >= 0) stringValues[idx] else null
    }

    public companion object {
        /**
         * Allocation-light variant used by the compiler: [ids] and [values] are parallel
         * (same order as the source map), so names are resolved once and no boxed lists
         * or Pair objects are created. Result is identical to [fromAttributes].
         */
        public fun fromIdsAndValues(
            ids: IntArray,
            values: Array<Any?>,
            n: Int,
        ): TypedAttributeArray {
            var ni = 0
            var nf = 0
            var ns = 0
            var nb = 0
            for (i in 0 until n) {
                when (values[i]) {
                    is Int -> ni++
                    is Float -> nf++
                    is Boolean -> nb++
                    else -> ns++
                }
            }
            val intK = IntArray(ni)
            val intV = IntArray(ni)
            val floatK = IntArray(nf)
            val floatV = FloatArray(nf)
            val stringK = IntArray(ns)
            val stringV = arrayOfNulls<String>(ns)
            val boolK = IntArray(nb)
            val boolV = BooleanArray(nb)
            var a = 0
            var b = 0
            var c = 0
            var d = 0
            for (i in 0 until n) {
                when (val v = values[i]) {
                    is Int -> {
                        intK[a] = ids[i]
                        intV[a] = v
                        a++
                    }
                    is Float -> {
                        floatK[b] = ids[i]
                        floatV[b] = v
                        b++
                    }
                    is Boolean -> {
                        boolK[d] = ids[i]
                        boolV[d] = v
                        d++
                    }
                    else -> {
                        stringK[c] = ids[i]
                        stringV[c] = v.toString()
                        c++
                    }
                }
            }
            // Stable insertion sort: attribute counts per view are small. A node with many attributes
            // (a hostile layout can have thousands) takes the O(n log n) path below instead.
            if (maxOf(maxOf(ni, nf), maxOf(ns, nb)) > BIG_SORT) {
                sortBig(intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
                return TypedAttributeArray(intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
            }
            for (i in 1 until ni) {
                val k = intK[i]
                val v = intV[i]
                var j = i - 1
                while (j >= 0 && intK[j] > k) {
                    intK[j + 1] = intK[j]
                    intV[j + 1] = intV[j]
                    j--
                }
                intK[j + 1] = k
                intV[j + 1] = v
            }
            for (i in 1 until nf) {
                val k = floatK[i]
                val v = floatV[i]
                var j = i - 1
                while (j >= 0 && floatK[j] > k) {
                    floatK[j + 1] = floatK[j]
                    floatV[j + 1] = floatV[j]
                    j--
                }
                floatK[j + 1] = k
                floatV[j + 1] = v
            }
            for (i in 1 until ns) {
                val k = stringK[i]
                val v = stringV[i]
                var j = i - 1
                while (j >= 0 && stringK[j] > k) {
                    stringK[j + 1] = stringK[j]
                    stringV[j + 1] = stringV[j]
                    j--
                }
                stringK[j + 1] = k
                stringV[j + 1] = v
            }
            for (i in 1 until nb) {
                val k = boolK[i]
                val v = boolV[i]
                var j = i - 1
                while (j >= 0 && boolK[j] > k) {
                    boolK[j + 1] = boolK[j]
                    boolV[j + 1] = boolV[j]
                    j--
                }
                boolK[j + 1] = k
                boolV[j + 1] = v
            }
            return TypedAttributeArray(intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
        }

        private const val BIG_SORT = 48

        /** Stable sort of each parallel key and value pair by key, for large attribute counts. */
        private fun sortBig(
            intK: IntArray,
            intV: IntArray,
            floatK: IntArray,
            floatV: FloatArray,
            stringK: IntArray,
            stringV: Array<String?>,
            boolK: IntArray,
            boolV: BooleanArray,
        ) {
            val pi = order(intK)
            val iv = IntArray(intV.size) { intV[pi[it]] }
            val ik = IntArray(intK.size) { intK[pi[it]] }
            iv.copyInto(intV)
            ik.copyInto(intK)
            val pf = order(floatK)
            val fv = FloatArray(floatV.size) { floatV[pf[it]] }
            val fk = IntArray(floatK.size) { floatK[pf[it]] }
            fv.copyInto(floatV)
            fk.copyInto(floatK)
            val ps = order(stringK)
            val sv = Array(stringV.size) { stringV[ps[it]] }
            val sk = IntArray(stringK.size) { stringK[ps[it]] }
            sv.copyInto(stringV)
            sk.copyInto(stringK)
            val pb = order(boolK)
            val bv = BooleanArray(boolV.size) { boolV[pb[it]] }
            val bk = IntArray(boolK.size) { boolK[pb[it]] }
            bv.copyInto(boolV)
            bk.copyInto(boolK)
        }

        private fun order(keys: IntArray): IntArray {
            val idx = arrayOfNulls<Int>(keys.size)
            for (i in keys.indices) idx[i] = i
            java.util.Arrays.sort(idx) { x, y -> Integer.compare(keys[x!!], keys[y!!]) } // stable merge sort
            return IntArray(keys.size) { idx[it]!! }
        }

        /**
         * Builds from a name to value map: the names are resolved to ids, then the work is
         * [fromIdsAndValues]'s, so there is one classify pass and one sort per type, with no boxing.
         */
        public fun fromAttributes(attrs: Map<String, Any>): TypedAttributeArray {
            val n = attrs.size
            val ids = IntArray(n)
            val values = arrayOfNulls<Any?>(n)
            var i = 0
            for ((k, v) in attrs) {
                ids[i] = Attr.fromString(k)
                values[i] = v
                i++
            }
            return fromIdsAndValues(ids, values, n)
        }

        /** Builds from a sparse store. Same path as [fromAttributes]: its keys are already ids. */
        public fun fromSparseArray(sparse: android.util.SparseArray<Any?>): TypedAttributeArray? {
            val n = sparse.size
            if (n == 0) return null
            val ids = IntArray(n)
            val values = arrayOfNulls<Any?>(n)
            for (i in 0 until n) {
                ids[i] = sparse.keyAt(i)
                values[i] = sparse.valueAt(i)
            }
            return fromIdsAndValues(ids, values, n)
        }
    }
}
