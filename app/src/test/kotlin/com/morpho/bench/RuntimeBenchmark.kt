package com.morpho.bench

import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.MessageDigest

/**
 * JVM microbenchmark for the runtime side: inflate, pool, id hashing, module hashing.
 * Opt-in: MORPHO_BENCH=1. Appends to app/build/benchmark-results-runtime.md.
 * Robolectric on a JVM, not a device: use the numbers to compare changes, not as phone timings.
 */
@RunWith(RobolectricTestRunner::class)
class RuntimeBenchmark {
    private val warmup = 30
    private val rounds = 31
    private val inner = 5

    private inline fun measure(block: () -> Unit): Double {
        repeat(warmup) { repeat(inner) { block() } }
        val t = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            repeat(inner) { block() }
            t[r] = (System.nanoTime() - t0) / 1000.0 / inner
        }
        t.sort()
        return t[rounds / 2]
    }

    private fun tree(cards: Int) = LayoutNode(
        type = "LinearLayout", id = "root", attributes = mapOf("orientation" to "vertical"),
        children = (0 until cards).map { c ->
            LayoutNode(type = "LinearLayout", id = "card$c", attributes = mapOf("orientation" to "vertical", "padding" to 12),
                children = (0 until 4).map { i -> LayoutNode(type = "TextView", id = "t${c}_$i", attributes = mapOf("text" to "x", "textSize" to "16sp", "maxLines" to 2)) } +
                    LayoutNode(type = "Button", id = "b$c", attributes = mapOf("text" to "Open")))
        }
    )

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx); ViewPool.reset()
        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        for (cards in intArrayOf(2, 20)) {
            val bp = BlueprintCompiler().compile(tree(cards))
            val nodes = 1 + cards * 6
            val us = measure { ViewInflator(ctx).inflate(bp) }
            out.append("| inflate | $nodes views, Robolectric | %.1f |\n".format(us))
        }
        val tv = ViewPool.acquire(ctx, "TextView")
        val acq = measure { val v: View = ViewPool.acquire(ctx, "TextView"); ViewPool.release("TextView", v) }
        out.append("| pool | acquire + release TextView | %.1f |\n".format(acq))
        ViewPool.release("TextView", tv)
        val ids = Array(1000) { "view_id_$it" }
        val h = measure { for (s in ids) ViewInflator.stableViewId(s) }
        out.append("| ids | stableViewId x1000 | %.1f |\n".format(h))
        val bytes = ByteArray(2_000_000) { (it * 31).toByte() }
        val sha = measure { MessageDigest.getInstance("SHA-256").digest(bytes) }
        out.append("| modules | SHA-256 of 2 MB | %.1f |\n".format(sha))
        println(out)
        File("build").mkdirs()
        File("build/benchmark-results-runtime.md").writeText(out.toString())
    }
}
