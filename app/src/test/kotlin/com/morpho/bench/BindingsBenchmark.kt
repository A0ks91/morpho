package com.morpho.bench

import android.widget.TextView
import com.morpho.core.bind.ExpressionParser
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.render.Attr
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * JVM microbenchmark for bindings: installing a binding on a view and re-applying every binding.
 * Opt-in: MORPHO_BENCH=1. Writes app/build/bindings-benchmark.md.
 * Robolectric on a JVM, not a device: compare changes with it, do not read it as a phone timing.
 */
@RunWith(RobolectricTestRunner::class)
class BindingsBenchmark {
    private val warmup = 20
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

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val ctx = RuntimeEnvironment.getApplication()
        val text = ExpressionParser.getOrParse("title")
        val enabled = ExpressionParser.getOrParse("enabled")
        val merged = IntArray(4 + text.size + enabled.size)
        merged[0] = 4
        merged[1] = text.size
        text.copyInto(merged, 4)
        merged[2] = 4 + text.size
        merged[3] = enabled.size
        enabled.copyInto(merged, 4 + text.size)
        val attrIds = intArrayOf(Attr.TEXT, Attr.ENABLED)

        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        for (n in intArrayOf(100, 300)) {
            val views = (0 until n).map { TextView(ctx).apply { id = 1000 + it } }
            val binder = ViewDataBinder()
            binder.setVariable("title", "Hello")
            binder.setVariable("enabled", true)
            out.append("| bind | %d views, 2 expressions, first bind | %.1f |\n".format(n, measure { for (v in views) binder.bind(v, merged, attrIds) }))
            out.append("| bind | %d views, 2 expressions, rebindAll | %.1f |\n".format(n, measure { binder.rebindAll() }))
            // what the binder used to do on every bind: one 64-slot stack per view
            var sink: Array<Any?>? = null
            out.append("| bind | %d views, 2 expressions, bind plus one 64-slot array per view | %.1f |\n".format(n, measure { for (v in views) { sink = arrayOfNulls<Any?>(64); binder.bind(v, merged, attrIds) } }))
            if (sink == null) println("sink")
            // control: a cached expression lookup, untouched by any change to the binder
            out.append("| bind | %d control: cached getOrParse | %.1f |\n".format(n, measure { for (i in 0 until n) ExpressionParser.getOrParse("title") }))
        }
        File("build/bindings-benchmark.md").writeText(out.toString())
        println(out)
    }
}
