package com.morpho.bench

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.LayoutNode
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Where the mapper's time goes: the tree is mapped in a loop on one thread while this thread samples its stack, and the
 * deepest mapper frame of each sample is tallied. That is a flat profile of the mapper itself, which is what the total
 * timing in ComposeBenchmark cannot say. Opt-in: MORPHO_BENCH=1. Prints MORPHO_MAPPER_* lines, hottest first.
 */
@RunWith(RobolectricTestRunner::class)
class MapperProfileBenchmark {
    private fun flatten(
        node: LayoutNode,
        into: MutableList<LayoutNode>,
    ) {
        into.add(node)
        node.children?.forEach { flatten(it, into) }
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val nodes = ArrayList<LayoutNode>()
        flatten(sampleTree(100), nodes)
        val sink = AtomicLong()
        val stop = AtomicBoolean(false)
        val counts = ConcurrentHashMap<String, Int>()
        val worker =
            Thread {
                while (!stop.get()) {
                    // Identity, not the spec's own hashCode: hashing the tree would dominate the profile.
                    for (n in nodes) sink.addAndGet(System.identityHashCode(NativeMapper.map(n)).toLong())
                }
            }
        worker.isDaemon = true
        worker.start()
        // Let the JIT settle before sampling.
        Thread.sleep(2_000)
        val samples = 3_000
        repeat(samples) {
            val st = worker.stackTrace
            // The leaf frame, whatever class it is in: the mapper's own frames get inlined, so restricting the
            // tally to NativeMapper would report only the entry point.
            // Index 0 is the innermost frame, like a printed stack trace.
            val frame = st.firstOrNull()
            if (frame != null) counts.merge(frame.className.substringAfterLast('.') + "." + frame.methodName + ":" + frame.lineNumber, 1, Int::plus)
            Thread.sleep(1)
        }
        stop.set(true)
        worker.join(2_000)
        val total = counts.values.sum().coerceAtLeast(1)
        val top = counts.entries.sortedByDescending { it.value }.take(20)
        println("MORPHO_MAPPER samples=$total of $samples nodes=${nodes.size}")
        for (e in top) println("MORPHO_MAPPER %5.1f%% %s".format(100.0 * e.value / total, e.key))
        if (sink.get() == 42L) println("sink")
    }
}
