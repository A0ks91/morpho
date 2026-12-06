package com.morpho.core.parser
import androidx.core.util.isEmpty

/**
 * Packed key/value attribute storage with a 2-bit type tag embedded in the
 * key field (review round 1 #3: the old format recorded no type, so int
 * attributes stored as float bits came back as garbage and vice versa).
 *
 * Layout of each pair: upper 32 bits = (key shl 2) or tag, lower 32 = value.
 * Tags: 0 = int, 1 = float bits, 2 = boolean (1/0).
 */
public class PackedAttributeArray private constructor(
    @property:com.morpho.annot.MorphoInternalApi public val pairs: LongArray,
) {
    public val size: Int get() = pairs.size

    // Structural equality (ViewBlueprint.equals relies on it; it used to compare references).
    override fun equals(other: Any?): Boolean = other is PackedAttributeArray && pairs.contentEquals(other.pairs)

    override fun hashCode(): Int = pairs.contentHashCode()

    public fun copy(): PackedAttributeArray = PackedAttributeArray(pairs.copyOf())

    private fun tagAt(i: Int): Int = ((pairs[i] ushr 32).toInt()) and 0x3

    /** Decoded attribute key at index [i] (tag stripped). */
    public fun keyAt(i: Int): Int = (pairs[i] ushr 32).toInt() ushr 2

    /** Raw stored bits at index [i] - no type conversion. Callers that apply
     *  Float.fromBits (alpha, elevation) must use this, not [intValueAt]. */
    public fun rawValueAt(i: Int): Int = pairs[i].toInt()

    /** Value at index [i] as Int: float bits are converted, booleans are 1/0. */
    public fun intValueAt(i: Int): Int {
        val raw = pairs[i].toInt()
        return when (tagAt(i)) {
            TAG_FLOAT -> Float.fromBits(raw).toInt()
            else -> raw
        }
    }

    /** Value at index [i] as Float: ints are widened. */
    public fun floatValueAt(i: Int): Float {
        val raw = pairs[i].toInt()
        return when (tagAt(i)) {
            TAG_FLOAT -> Float.fromBits(raw)
            TAG_BOOL -> if (raw != 0) 1f else 0f
            else -> raw.toFloat()
        }
    }

    public val keys: IntArray get() {
        val k = IntArray(pairs.size)
        for (i in pairs.indices) k[i] = keyAt(i)
        return k
    }

    public val values: IntArray get() {
        // Raw stored bits (historic contract: apply sites Float.fromBits them).
        val v = IntArray(pairs.size)
        for (i in pairs.indices) v[i] = pairs[i].toInt()
        return v
    }

    private fun findIndex(key: Int): Int {
        // Entries for `key` sort in [key shl 2, (key shl 2) + 3]; search the low bound.
        val target = key shl 2
        var low = 0
        var high = pairs.size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val midKey = (pairs[mid] ushr 32).toInt()
            when {
                midKey == target -> return mid
                midKey < target -> low = mid + 1
                else -> high = mid - 1
            }
        }
        // On exit, low is the first index with storedKey > target. Entries for
        // this key carry storedKeys target..target+3, so probe forward.
        for (d in 0..2) {
            val i = low + d
            if (i < pairs.size && ((pairs[i] ushr 32).toInt() ushr 2) == key) return i
        }
        return -1
    }

    public fun getInt(
        key: Int,
        default: Int = 0,
    ): Int {
        val i = findIndex(key)
        return if (i >= 0) intValueAt(i) else default
    }

    public fun getFloat(
        key: Int,
        default: Float = 0f,
    ): Float {
        val i = findIndex(key)
        return if (i >= 0) floatValueAt(i) else default
    }

    public fun getBoolean(
        key: Int,
        default: Boolean = false,
    ): Boolean {
        val i = findIndex(key)
        return if (i >= 0) pairs[i].toInt() != 0 else default
    }

    public fun getString(key: Int): String? = null

    public fun hasKey(key: Int): Boolean = findIndex(key) >= 0

    public fun toSparseArray(): android.util.SparseArray<Any?> {
        val arr = android.util.SparseArray<Any?>(pairs.size)
        for (i in pairs.indices) {
            arr.put(keyAt(i), intValueAt(i))
        }
        return arr
    }

    public companion object {
        private const val TAG_INT = 0
        private const val TAG_FLOAT = 1
        private const val TAG_BOOL = 2

        /**
         * [raw] (one packed pair) as the Float its tag says it is. The row table takes a key and a pair rather than a
         * packed array and an index, so this is how a row that wants a float decodes the pair it was handed.
         */
        @JvmStatic
        public fun floatOf(raw: Long): Float {
            val bits = raw.toInt()
            return when (((raw ushr 32).toInt()) and 0x3) {
                TAG_FLOAT -> Float.fromBits(bits)
                TAG_BOOL -> if (bits != 0) 1f else 0f
                else -> bits.toFloat()
            }
        }

        /** [raw] (one packed pair) as the Int its tag says it is: float bits are converted, booleans are 1/0. */
        @JvmStatic
        public fun intOf(raw: Long): Int {
            val bits = raw.toInt()
            return when (((raw ushr 32).toInt()) and 0x3) {
                TAG_FLOAT -> Float.fromBits(bits).toInt()
                else -> bits
            }
        }

        @com.morpho.annot.MorphoInternalApi public fun packPair(
            key: Int,
            tag: Int,
            value: Int,
        ): Long = (((key shl 2) or tag).toLong() shl 32) or (value.toLong() and 0xFFFFFFFFL)

        public fun from(
            keys: IntArray,
            values: IntArray,
        ): PackedAttributeArray {
            val n = keys.size
            val sorted = LongArray(n) { i -> packPair(keys[i], TAG_INT, values[i]) }
            sortPairsByKey(sorted)
            return PackedAttributeArray(sorted)
        }

        // Factory method for pre-sorted LongArray (already sorted by upper 32 bits)
        @com.morpho.annot.MorphoInternalApi public fun fromSortedPairs(pairs: LongArray): PackedAttributeArray = PackedAttributeArray(pairs)

        public fun fromSparseArray(sparse: android.util.SparseArray<Any?>): PackedAttributeArray? {
            if (sparse.isEmpty()) return null
            val arr = LongArray(sparse.size())
            for (i in 0 until sparse.size()) {
                arr[i] = packTyped(sparse.keyAt(i), sparse.valueAt(i))
            }
            sortPairsByKey(arr)
            return PackedAttributeArray(arr)
        }

        /** The pair for a number or boolean [value] (floats keep their bits), or null for anything else. */
        @com.morpho.annot.MorphoInternalApi public fun packNumber(
            key: Int,
            value: Any?,
        ): Long? =
            when (value) {
                is Int -> packPair(key, TAG_INT, value)
                is Float -> packPair(key, TAG_FLOAT, value.toRawBits())
                is Boolean -> packPair(key, TAG_BOOL, if (value) 1 else 0)
                is Double -> packPair(key, TAG_FLOAT, value.toFloat().toRawBits())
                is Long -> packPair(key, TAG_INT, value.toInt())
                else -> null
            }

        private fun packTyped(
            key: Int,
            value: Any?,
        ): Long = packNumber(key, value) ?: packPair(key, TAG_INT, (value as? String)?.toIntOrNull() ?: 0)

        /** In-place quicksort on packed pairs, ordered by the upper 32 bits (the key). Shared by every packed-array builder. */
        @com.morpho.annot.MorphoInternalApi public fun sortPairsByKey(pairs: LongArray) {
            if (pairs.size <= 1) return
            // Pending ranges are disjoint with two or more pairs, so size + 2 ints always fit.
            val stack = IntArray(maxOf(32, pairs.size + 2))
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
                        val tmp = pairs[i]
                        pairs[i] = pairs[j]
                        pairs[j] = tmp
                        i++
                        j--
                    }
                }
                if (low < j) {
                    stack[top++] = low
                    stack[top++] = j
                }
                if (i < high) {
                    stack[top++] = i
                    stack[top++] = high
                }
            }
        }
    }
}
