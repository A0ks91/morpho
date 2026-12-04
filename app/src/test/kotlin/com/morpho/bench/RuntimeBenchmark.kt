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
        run {
            // Attribute application alone: the table's own cost, away from view construction.
            val bp = BlueprintCompiler().compile(tree(20))
            val adapter = ViewFactoryRegistry.getAdapter("TextView")!!
            val nodes = bp.children!!.first().children!!
            @Suppress("UNCHECKED_CAST")
            val a = adapter as com.morpho.view.adapter.ViewAdapter<View>
            // One view, applied repeatedly: isolates attribute application from view construction.
            val view = adapter.createView(ctx)
            val us = measure {
                for (node in nodes) a.applyAttributes(view, node)
            }
            out.append("| attrs | apply 5 text nodes to one view | %.2f |\n".format(us))
        }
        run {
            // 1000 lookups of names: Resources.getIdentifier (before) vs the build-time table (after).
            val names = Array(1000) { "name_$it" }
            val res = ctx.resources
            val sb = StringBuilder()
            for (n in names) sb.append("string ").append(n).append(" 7f0b").append("%04x".format(n.length)).append('\n')
            val table = com.morpho.core.resource.ResourceTable.parse(arrayOf(sb.toString()))
            var sink = 0
            val gi = measure { for (n in names) sink += res.getIdentifier(n, "string", ctx.packageName) }
            val tb = measure { for (n in names) sink += table.id("string", n) }
            check(sink != 1) // keep the loops alive
            out.append("| resources | 1000 lookups, getIdentifier | %.1f |\n".format(gi))
            out.append("| resources | 1000 lookups, ResourceTable | %.1f |\n".format(tb))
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
        // binding expressions
        val scope = object : com.morpho.core.bind.Bindable {
            val values = HashMap<Int, Any?>()
            override fun get(propId: Int): Any? = values[propId]
            override fun set(propId: Int, value: Any?) { values[propId] = value }
        }
        val countId = com.morpho.core.bind.ExpressionParser.idFor("count")
        scope.set(countId, 3)
        val src = "count > 0 ? count + 1 : 0"
        val parseUs = measure { com.morpho.core.bind.ExpressionParser.parse(src) }
        val expr = com.morpho.core.bind.ExpressionParser.getOrParse(src)
        val cachedUs = measure { com.morpho.core.bind.ExpressionParser.getOrParse(src) }
        val evalUs = measure { repeat(100) { com.morpho.core.bind.ExpressionParser.evaluateValue(expr, scope) } }
        out.append("| binding | parse one expression | %.2f |\n".format(parseUs))
        out.append("| binding | cached lookup (getOrParse hit) | %.2f |\n".format(cachedUs))
        out.append("| binding | evaluate x100 | %.1f |\n".format(evalUs))
        // layout text patches
        val oldText = com.morpho.core.parser.MorphoMlWriter.write(tree(100), pretty = true)
        val newTree = tree(100).let { t -> t.copy(children = t.children!!.mapIndexed { i, c -> if (i == 50) c.copy(attributes = (c.attributes ?: emptyMap()) + ("padding" to 24)) else c }) }
        val newText = com.morpho.core.parser.MorphoMlWriter.write(newTree, pretty = true)
        val patch = com.morpho.core.patch.LayoutDiff.diff(oldText, newText)
        val diffUs = measure { com.morpho.core.patch.LayoutDiff.diff(oldText, newText) }
        val applyUs = measure { com.morpho.core.patch.LayoutPatcher.apply(oldText, patch) }
        out.append("| patch | LayoutDiff.diff, %d chars, one card changed | %.1f |\n".format(oldText.length, diffUs))
        out.append("| patch | LayoutPatcher.apply (hash checks included) | %.1f |\n".format(applyUs))
        // disk cache
        val dir = java.nio.file.Files.createTempDirectory("morphobench").toFile()
        val cache = com.morpho.sdui.DiskLayoutCache(dir)
        val json = "{\"version\":1,\"root\":{\"type\":\"TextView\"}}".repeat(1)
        val entry = com.morpho.sdui.SduiEngine.CachedLayout(json, 1)
        val w = measure { cache.write("bench", entry) }
        val r = measure { cache.read("bench") }
        dir.deleteRecursively()
        out.append("| cache | DiskLayoutCache write (tiny entry, includes file IO) | %.1f |\n".format(w))
        out.append("| cache | DiskLayoutCache read | %.1f |\n".format(r))
        println(out)
        File("build").mkdirs()
        File("build/benchmark-results-runtime.md").writeText(out.toString())
    }
}
