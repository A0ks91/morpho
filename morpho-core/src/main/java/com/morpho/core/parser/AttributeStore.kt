package com.morpho.core.parser

/** The type tag a stored value carries, so a reader never has to guess or coerce. */
@com.morpho.annot.MorphoInternalApi
public object AttributeType {
    public const val INT: Byte = 0
    public const val FLOAT: Byte = 1
    public const val BOOLEAN: Byte = 2
    public const val STRING: Byte = 3
    public const val OTHER: Byte = 4

    public fun of(value: Any?): Byte =
        when (value) {
            is Int -> INT
            is Float -> FLOAT
            is Boolean -> BOOLEAN
            is String -> STRING
            else -> OTHER
        }
}

/**
 * One attribute store instead of three. Keys are sorted and values keep a type tag, so a node's attributes cost
 * one array walk and no store is consulted before another: the packed, typed and sparse stores each held part of
 * the same map, and every reader had to know which one to ask.
 *
 * Immutable. [builder] is how a node is assembled; [copy] gives an independent store with the same content.
 */
@com.morpho.annot.MorphoInternalApi
public class AttributeStore private constructor(
    private val keys: IntArray,
    private val values: Array<Any?>,
    private val tags: ByteArray,
) {
    public val size: Int get() = keys.size

    public fun keyAt(index: Int): Int = keys[index]

    public fun valueAt(index: Int): Any? = values[index]

    public fun tagAt(index: Int): Byte = tags[index]

    /** The type tag of [key], or -1 when this store does not hold it. */
    public fun tagOf(key: Int): Byte {
        val i = keys.binarySearch(key)
        return if (i < 0) -1 else tags[i]
    }

    /** The index of [key], or -1 when this store does not hold it (a miss is not an insertion point). */
    public fun indexOfKey(key: Int): Int = keys.binarySearch(key).let { if (it < 0) -1 else it }

    public fun hasKey(key: Int): Boolean = keys.binarySearch(key) >= 0

    public fun get(key: Int): Any? {
        val i = keys.binarySearch(key)
        return if (i < 0) null else values[i]
    }

    /**
     * [key] as an Int, converting the way the packed and typed stores did: a Float truncates, a Boolean is 1 or 0.
     * A caller asking for a float of an attribute the layout wrote as an integer (300, not 300f) must get 300, not
     * the default - that is the difference between a value being applied and being silently dropped.
     */
    public fun getInt(
        key: Int,
        default: Int = 0,
    ): Int =
        when (val v = get(key)) {
            is Int -> v
            is Number -> v.toInt()
            is Boolean -> if (v) 1 else 0
            else -> default
        }

    /** [key] as a Float, widening an Int and reading a Boolean as 1f or 0f, as the old stores did. */
    public fun getFloat(
        key: Int,
        default: Float = 0f,
    ): Float =
        when (val v = get(key)) {
            is Float -> v
            is Number -> v.toFloat()
            is Boolean -> if (v) 1f else 0f
            else -> default
        }

    public fun getBoolean(
        key: Int,
        default: Boolean = false,
    ): Boolean =
        when (val v = get(key)) {
            is Boolean -> v
            is Number -> v.toInt() != 0
            else -> default
        }

    public fun getString(key: Int): String? = get(key) as? String

    /** Writes every key into [out] from [offset] and returns how many were written. Needs [size] room. */
    public fun collectKeys(
        out: IntArray,
        offset: Int,
    ): Int {
        System.arraycopy(keys, 0, out, offset, keys.size)
        return keys.size
    }

    /**
     * Content equality, so two nodes decoded from the same bytes compare equal and a diff of two blueprints does
     * not report a change that is only a different store instance.
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AttributeStore || other.size != size) return false
        for (i in 0 until size) {
            if (keys[i] != other.keys[i] || tags[i] != other.tags[i] || values[i] != other.values[i]) return false
        }
        return true
    }

    override fun hashCode(): Int {
        var h = 1
        for (i in 0 until size) h = 31 * (31 * h + keys[i]) + (values[i]?.hashCode() ?: 0)
        return h
    }

    public fun copy(): AttributeStore = AttributeStore(keys.copyOf(), values.copyOf(), tags.copyOf())

    public class Builder internal constructor(
        private val capacity: Int,
    ) {
        private var keys = IntArray(if (capacity > 0) capacity else 8)
        private var values = arrayOfNulls<Any?>(keys.size)
        private var tags = ByteArray(keys.size)
        private var n = 0

        /** Set once [build] has handed the arrays to a store, so a later [put] cannot write into that store. */
        private var handedOver = false

        public fun put(
            key: Int,
            value: Any?,
        ): Builder {
            if (handedOver) {
                keys = keys.copyOf(n)
                values = values.copyOf(n)
                tags = tags.copyOf(n)
                handedOver = false
            }
            if (n == keys.size) {
                keys = keys.copyOf(n * 2)
                values = values.copyOf(n * 2)
                tags = tags.copyOf(n * 2)
            }
            keys[n] = key
            values[n] = value
            tags[n] = AttributeType.of(value)
            n++
            return this
        }

        public fun build(): AttributeStore {
            if (n == 0) return EMPTY
            // Sorted in place by insertion: a node has a handful of keys, they usually arrive in order, and
            // sorting a boxed index list - what a comparator sort of an IntArray costs - was allocating for
            // every node on the read path.
            var i = 1
            while (i < n) {
                val k = keys[i]
                val v = values[i]
                val t = tags[i]
                var j = i - 1
                while (j >= 0 && keys[j] > k) {
                    keys[j + 1] = keys[j]
                    values[j + 1] = values[j]
                    tags[j + 1] = tags[j]
                    j--
                }
                keys[j + 1] = k
                values[j + 1] = v
                tags[j + 1] = t
                i++
            }
            // The sort is stable, so a repeated key's runs stay in write order and the last write is the one kept.
            var written = 0
            var r = 0
            while (r < n) {
                var last = r
                while (last + 1 < n && keys[last + 1] == keys[r]) last++
                keys[written] = keys[last]
                values[written] = values[last]
                tags[written] = tags[last]
                written++
                r = last + 1
            }
            // A builder sized exactly to what was put hands its arrays straight over: a copy per node is pure waste on
            // the read path, which builds one store per node.
            if (written == keys.size) {
                handedOver = true
                return AttributeStore(keys, values, tags)
            }
            return AttributeStore(keys.copyOf(written), values.copyOf(written), tags.copyOf(written))
        }
    }

    public companion object {
        public val EMPTY: AttributeStore = AttributeStore(IntArray(0), arrayOfNulls(0), ByteArray(0))

        public fun builder(capacity: Int = 0): Builder = Builder(capacity)

        public fun of(vararg pairs: Pair<Int, Any?>): AttributeStore {
            val b = builder(pairs.size)
            for ((k, v) in pairs) b.put(k, v)
            return b.build()
        }
    }
}
