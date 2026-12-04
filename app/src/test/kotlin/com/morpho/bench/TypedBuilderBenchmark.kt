package com.morpho.bench

import android.util.SparseArray
import androidx.core.util.size
import com.morpho.core.bind.ExpressionStrings
import com.morpho.core.parser.TypedAttributeArray
import com.morpho.core.render.Attr
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * JVM microbenchmark for the three TypedAttributeArray builders, on the attribute mix a real node has
 * (a few ints, one float, one boolean, two strings). Opt-in: MORPHO_BENCH=1.
 * Decides whether the boxed builders (fromAttributes, fromSparseArray) are worth rewriting on top of
 * fromIdsAndValues.
 */
@RunWith(RobolectricTestRunner::class) // SparseArray needs the android shadows
class TypedBuilderBenchmark {
    private val warmup = 200
    private val rounds = 31

    private inline fun measure(block: () -> Unit): Double {
        repeat(warmup) { block() }
        val t = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            block()
            t[r] = (System.nanoTime() - t0) / 1000.0
        }
        t.sort()
        return t[rounds / 2]
    }

    private val map: Map<String, Any> =
        mapOf(
            "visibility" to 0,
            "alpha" to 1.0f,
            "textSize" to "16sp",
            "text" to "hello",
            "maxLines" to 2,
            "enabled" to true,
            "padding" to 8,
        )

    private val sparse = SparseArray<Any?>(map.size).apply {
        put(Attr.VISIBILITY, 0)
        put(Attr.ALPHA, 1.0f)
        put(Attr.TEXT_SIZE, "16sp")
        put(Attr.TEXT, "hello")
        put(Attr.MAX_LINES, 2)
        put(Attr.ENABLED, true)
        put(Attr.PADDING, 8)
    }

    private val ids = intArrayOf(Attr.VISIBILITY, Attr.ALPHA, Attr.TEXT_SIZE, Attr.TEXT, Attr.MAX_LINES, Attr.ENABLED, Attr.PADDING)
    private val values: Array<Any?> = arrayOf(0, 1.0f, "16sp", "hello", 2, true, 8)

    // The builders as they were before the merge, kept here so the comparison runs in one JVM.
    private fun legacyFromAttributes(attrs: Map<String, Any>): TypedAttributeArray {
        val intK = mutableListOf<Int>(); val intV = mutableListOf<Int>()
        val floatK = mutableListOf<Int>(); val floatV = mutableListOf<Float>()
        val stringK = mutableListOf<Int>(); val stringV = mutableListOf<String>()
        val boolK = mutableListOf<Int>(); val boolV = mutableListOf<Boolean>()
        for ((k, v) in attrs) classify(v, Attr.fromString(k), intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
        return finish(intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
    }

    private fun legacyFromSparseArray(sparse: SparseArray<Any?>): TypedAttributeArray? {
        val n = sparse.size
        if (n == 0) return null
        val intK = mutableListOf<Int>(); val intV = mutableListOf<Int>()
        val floatK = mutableListOf<Int>(); val floatV = mutableListOf<Float>()
        val stringK = mutableListOf<Int>(); val stringV = mutableListOf<String>()
        val boolK = mutableListOf<Int>(); val boolV = mutableListOf<Boolean>()
        for (i in 0 until n) classify(sparse.valueAt(i), sparse.keyAt(i), intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
        return finish(intK, intV, floatK, floatV, stringK, stringV, boolK, boolV)
    }

    private fun classify(
        v: Any?, id: Int,
        intK: MutableList<Int>, intV: MutableList<Int>,
        floatK: MutableList<Int>, floatV: MutableList<Float>,
        stringK: MutableList<Int>, stringV: MutableList<String>,
        boolK: MutableList<Int>, boolV: MutableList<Boolean>,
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
        val pairs = Array(n) { i -> Pair(keys[i], values[i]) }
        pairs.sortBy { it.first }
        for (i in 0 until n) { keys[i] = pairs[i].first; values[i] = pairs[i].second }
    }

    private fun finish(
        intK: MutableList<Int>, intV: MutableList<Int>,
        floatK: MutableList<Int>, floatV: MutableList<Float>,
        stringK: MutableList<Int>, stringV: MutableList<String>,
        boolK: MutableList<Int>, boolV: MutableList<Boolean>,
    ): TypedAttributeArray {
        sortByKey(intK, intV); sortByKey(floatK, floatV); sortByKey(stringK, stringV); sortByKey(boolK, boolV)
        return TypedAttributeArray(
            intK.toIntArray(), intV.toIntArray(), floatK.toIntArray(), floatV.toFloatArray(),
            stringK.toIntArray(), stringV.toTypedArray(), boolK.toIntArray(), boolV.toBooleanArray(),
        )
    }

    @Test
    fun stringLiteralRead() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val id = ExpressionStrings.intern("hello")
        val lock = Any()
        val unlocked = measure { repeat(1000) { ExpressionStrings.get(id) } }
        val locked = measure { repeat(1000) { synchronized(lock) { ExpressionStrings.get(id) } } }
        println("MORPHO_STR_GET us per 1000 reads: unlocked=$unlocked withLock=$locked")
    }

    @Test
    fun builders() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        // Resolve names once, outside the timed loop: the map builder does it per call by design.
        val legacyMap = measure { legacyFromAttributes(map) }
        val legacySparse = measure { legacyFromSparseArray(sparse) }
        println("MORPHO_ATTR_BUILD_LEGACY us per call: fromAttributes=$legacyMap fromSparseArray=$legacySparse")
        val fromMap = measure { TypedAttributeArray.fromAttributes(map) }
        val fromSparse = measure { TypedAttributeArray.fromSparseArray(sparse) }
        val fromArrays = measure { TypedAttributeArray.fromIdsAndValues(ids, values, ids.size) }
        println("MORPHO_ATTR_BUILD us per call: fromAttributes=$fromMap fromSparseArray=$fromSparse fromIdsAndValues=$fromArrays")
    }
}
