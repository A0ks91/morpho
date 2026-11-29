package com.morpho.bench

import com.morpho.compose.nativeui.NativeMapper
import com.morpho.core.parser.LayoutNode
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * JVM microbenchmark for the Compose side: mapping a layout tree to native specs.
 * Opt-in: MORPHO_BENCH=1. Writes app/build/compose-benchmark.md.
 */
@RunWith(RobolectricTestRunner::class)
class ComposeBenchmark {
    private val warmup = 30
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

    private fun flatten(node: LayoutNode, into: MutableList<LayoutNode>) {
        into.add(node)
        node.children?.forEach { flatten(it, into) }
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        for (cards in intArrayOf(20, 100)) {
            val nodes = ArrayList<LayoutNode>()
            flatten(sampleTree(cards), nodes)
            var sink = 0
            out.append(
                "| compose | map %d nodes to native specs | %.1f |\n".format(
                    nodes.size,
                    measure { for (n in nodes) { NativeMapper.map(n); sink++ } },
                ),
            )
            // control: the same walk without mapping
            out.append("| compose | %d control: walk the tree | %.1f |\n".format(nodes.size, measure { for (n in nodes) sink += n.type.length }))
            if (sink == 0) println("sink")
        }
        File("build/compose-benchmark.md").writeText(out.toString())
        println(out)
    }
}
