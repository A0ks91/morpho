package com.morpho.core.benchmark

import android.util.SparseArray
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import java.util.concurrent.TimeUnit

/**
 * Benchmark for measuring ViewBlueprint attribute access performance.
 * This compares Java implementation vs native implementation (when available).
 */
object ViewBlueprintBenchmark {

    private const val ITERATIONS = 1_000_000
    private val testAttributeIds = intArrayOf(
        Attr.TEXT,
        Attr.TEXT_SIZE,
        View.VISIBLE,
        Attr.ALPHA,
        Attr.BACKGROUND,
        Attr.LAYOUT_MARGIN_START,   // ✅ Fixed: was Attr.MARGIN_START
        Attr.PADDING                 // ✅ Fixed: was Attr.PADDING_ALL (use uniform padding)
    )

    /**
     * Creates a test ViewBlueprint with various attribute types.
     */
    private fun createTestBlueprint(): ViewBlueprint {
        val attrs = SparseArray<Any?>().apply {
            put(Attr.TEXT, "Hello World")
            put(Attr.TEXT_SIZE, 16.0f)
            put(View.VISIBLE, true)
            put(Attr.ALPHA, 0.8f)
            put(Attr.BACKGROUND, 0xFF0000FF)
            put(Attr.LAYOUT_MARGIN_START, 8)     // ✅ Fixed: was Attr.MARGIN_START
            put(Attr.PADDING, 16)                // ✅ Fixed: was Attr.PADDING_ALL
        }
        return ViewBlueprint(
            type = "TextView",
            id = "test_view",
            attrs = attrs
        )
    }

    /**
     * Benchmarks the getAttr() method.
     */
    fun benchmarkGetAttr(): Long {
        val blueprint = createTestBlueprint()
        val startTime = System.nanoTime()

        for (i in 0 until ITERATIONS) {
            // Access different attributes to simulate real usage
            blueprint.getAttr(testAttributeIds[i % testAttributeIds.size])
        }

        val endTime = System.nanoTime()
        return TimeUnit.NANOSECONDS.toMillis(endTime - startTime)
    }

    /**
     * Benchmarks the getIntAttr() method.
     */
    fun benchmarkGetIntAttr(): Long {
        val blueprint = createTestBlueprint()
        val startTime = System.nanoTime()

        for (i in 0 until ITERATIONS) {
            // Access different attributes to simulate real usage
            blueprint.getIntAttr(testAttributeIds[i % testAttributeIds.size],
                if (i % 2 == 0) 0 else -1) // Vary default values
        }

        val endTime = System.nanoTime()
        return TimeUnit.NANOSECONDS.toMillis(endTime - startTime)
    }

    /**
     * Benchmarks the getFloatAttr() method.
     */
    fun benchmarkGetFloatAttr(): Long {
        val blueprint = createTestBlueprint()
        val startTime = System.nanoTime()

        for (i in 0 until ITERATIONS) {
            // Access different attributes to simulate real usage
            blueprint.getFloatAttr(testAttributeIds[i % testAttributeIds.size],
                if (i % 2 == 0) 0f else -1f) // Vary default values
        }

        val endTime = System.nanoTime()
        return TimeUnit.NANOSECONDS.toMillis(endTime - startTime)
    }

    /**
     * Benchmarks the getBooleanAttr() method.
     */
    fun benchmarkGetBooleanAttr(): Long {
        val blueprint = createTestBlueprint()
        val startTime = System.nanoTime()

        for (i in 0 until ITERATIONS) {
            // Access different attributes to simulate real usage
            blueprint.getBooleanAttr(testAttributeIds[i % testAttributeIds.size],
                if (i % 2 == 0) false else true) // Vary default values
        }

        val endTime = System.nanoTime()
        return TimeUnit.NANOSECONDS.toMillis(endTime - startTime)
    }

    /**
     * Benchmarks the hasAttr() method.
     */
    fun benchmarkHasAttr(): Long {
        val blueprint = createTestBlueprint()
        val startTime = System.nanoTime()

        for (i in 0 until ITERATIONS) {
            // Check for different attributes (some exist, some don't)
            blueprint.hasAttr(testAttributeIds[i % testAttributeIds.size])
        }

        val endTime = System.nanoTime()
        return TimeUnit.NANOSECONDS.toMillis(endTime - startTime)
    }

    /**
     * Runs all benchmarks and returns results.
     */
    fun runAllBenchmarks(): String {
        MorphoProfiler.start()

        val getAttrTime = benchmarkGetAttr()
        val getIntAttrTime = benchmarkGetIntAttr()
        val getFloatAttrTime = benchmarkGetFloatAttr()
        val getBooleanAttrTime = benchmarkGetBooleanAttr()
        val hasAttrTime = benchmarkHasAttr()

        MorphoProfiler.endFrame()
        val metrics = MorphoProfiler.getMetrics()
        MorphoProfiler.reset()

        return StringBuilder()
            .append("ViewBlueprint Attribute Access Benchmark Results\n")
            .append("========================================\n")
            .append("getAttr(): ${getAttrTime}ms for $ITERATIONS iterations\n")
            .append("getIntAttr(): ${getIntAttrTime}ms for $ITERATIONS iterations\n")
            .append("getFloatAttr(): ${getFloatAttrTime}ms for $ITERATIONS iterations\n")
            .append("getBooleanAttr(): ${getBooleanAttrTime}ms for $ITERATIONS iterations\n")
            .append("hasAttr(): ${hasAttrTime}ms for $ITERATIONS iterations\n")
            .append("\n")
            .append("Average time per operation:\n")
            .append("  getAttr(): ${getAttrTime * 1_000_000.0 / ITERATIONS}ns\n")
            .append("  getIntAttr(): ${getIntAttrTime * 1_000_000.0 / ITERATIONS}ns\n")
            .append("  getFloatAttr(): ${getFloatAttrTime * 1_000_000.0 / ITERATIONS}ns\n")
            .append("  getBooleanAttr(): ${getBooleanAttrTime * 1_000_000.0 / ITERATIONS}ns\n")
            .append("  hasAttr(): ${hasAttrTime * 1_000_000.0 / ITERATIONS}ns\n")
            .append("\n")
            .append("Native parser available: ${com.morpho.core.parser.NativeJsonParser.isAvailable}\n")
            .toString()
    }
}