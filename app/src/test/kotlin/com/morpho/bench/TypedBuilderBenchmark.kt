package com.morpho.bench

import android.util.SparseArray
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

    @Test
    fun builders() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        // Resolve names once, outside the timed loop: the map builder does it per call by design.
        val fromMap = measure { TypedAttributeArray.fromAttributes(map) }
        val fromSparse = measure { TypedAttributeArray.fromSparseArray(sparse) }
        val fromArrays = measure { TypedAttributeArray.fromIdsAndValues(ids, values, ids.size) }
        println("MORPHO_ATTR_BUILD fromAttributes=${fromMap}ns fromSparseArray=${fromSparse}ns fromIdsAndValues=${fromArrays}ns")
    }
}
