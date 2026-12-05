package com.morpho.bench

import com.morpho.compose.nativeui.NativeSpec
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * Bytes allocated per call for the expressions the render path used to run on every recomposition.
 *
 * Plain JVM, no Robolectric: the allocation counter lives on the JVM's own thread bean, and Robolectric's sandbox does
 * not expose it. Opt-in: MORPHO_BENCH=1. Prints MORPHO_ALLOC_* lines; a before/after comparison is a diff of them.
 */
class AllocationBenchmark {
    private val rounds = 200_000

    private fun allocatedBytes(): Long {
        // Through the exported interface: the bean's own class is not accessible.
        val bean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        return bean.getThreadAllocatedBytes(Thread.currentThread().threadId())
    }

    private inline fun bytesPerOp(block: () -> Unit): Double {
        repeat(20_000) { block() }
        val before = allocatedBytes()
        repeat(rounds) { block() }
        val after = allocatedBytes()
        return (after - before).toDouble() / rounds
    }

    private val sharedSet = setOf("outward", "inward", "escape")
    private val sharedInsets = NativeSpec.Insets()

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        assertTrue("the JVM must report per-thread allocation", allocatedBytes() > 0)
        var sink = 0

        val freshInsets = bytesPerOp { if (NativeSpec.Insets() == sharedInsets) sink++ }
        val sharedInsetsOp = bytesPerOp { if (sharedInsets == sharedInsets) sink++ }
        val freshSet = bytesPerOp { if ("outward" in setOf("outward", "inward", "escape")) sink++ }
        val sharedSetOp = bytesPerOp { if ("outward" in sharedSet) sink++ }
        val freshBuild = bytesPerOp { if (buildSet { add("selected"); add("enabled") }.size == 2) sink++ }

        println("MORPHO_ALLOC fresh_insets_bytes_per_call=%.1f".format(freshInsets))
        println("MORPHO_ALLOC shared_insets_bytes_per_call=%.1f".format(sharedInsetsOp))
        println("MORPHO_ALLOC fresh_set_bytes_per_call=%.1f".format(freshSet))
        println("MORPHO_ALLOC shared_set_bytes_per_call=%.1f".format(sharedSetOp))
        println("MORPHO_ALLOC fresh_buildset_bytes_per_call=%.1f".format(freshBuild))
        if (sink == 42) println("sink")
    }
}
