package com.morpho.bench

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import com.morpho.tooling.AndroidXmlImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * One source of truth: an Android XML layout in app/src/debug/res/layout, read by the framework inflater and imported
 * by Morpho's own XML importer. Four routes from the same file, real views on every side, construction only:
 *
 *   A  LayoutInflater on the compiled resource
 *   B  Morpho importer -> BlueprintCompiler -> ViewInflator
 *   C  Morpho importer -> MRPH encode -> decode -> compile -> ViewInflator
 *   D  Morpho importer -> MRPH encode -> decode -> compile done once, outside the loop -> ViewInflator
 *
 * D is the shipped-app case: the processor does the compile at build time. Opt-in: MORPHO_INFLATE=1. Robolectric on a
 * JVM, not an ART device, so the absolute numbers are dominated by view construction.
 */
@RunWith(RobolectricTestRunner::class)
class InflateHeadToHeadBenchmark {
    // Robolectric view construction costs roughly 0.14ms per node, so the round counts scale down with the tree to
    // keep one invocation inside a single test run.
    private fun warmupFor(nodes: Int) = if (nodes > 1000) 3 else maxOf(6, 2500 / nodes)
    private fun roundsFor(nodes: Int) = if (nodes > 1000) 7 else 13

    private val cases = listOf(
        "flat_121", "flat_621", "flat_2001",
        "deep_121", "deep_621",
        "mixed_121", "mixed_621", "mixed_2001",
    )

    private fun flat(v: View, out: MutableList<String>) {
        out.add(v.javaClass.simpleName)
        if (v is ViewGroup) for (i in 0 until v.childCount) flat(v.getChildAt(i), out)
    }

    private fun median(a: DoubleArray): Double = a.sorted()[a.size / 2]

    private fun spread(a: DoubleArray): String {
        val s = a.sorted()
        return "median=%.0f min=%.0f max=%.0f".format(s[s.size / 2], s.first(), s.last())
    }

    private fun time(block: () -> Unit): Double {
        repeat(5) { block() }
        val t = DoubleArray(7)
        for (i in 0 until 7) {
            val t0 = System.nanoTime()
            block()
            t[i] = (System.nanoTime() - t0) / 1000.0
        }
        return median(t)
    }

    @Test
    fun allShapes() {
        assumeTrue(System.getenv("MORPHO_INFLATE") == "1")
        val ctx = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Material_Light)
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        com.morpho.core.view.ViewFactoryRegistry.register("TextView", com.morpho.view.adapter.TextViewAdapter())
        val inflater = LayoutInflater.from(ctx)
        val compiler = BlueprintCompiler()
        // MORPHO_CASES=flat_121,deep_621 narrows the run; a large tree costs seconds per round, so the shapes are
        // normally measured in two invocations.
        val only = System.getenv("MORPHO_CASES")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
        for (name in cases) if (only == null || name in only) runCase(ctx, inflater, compiler, name)
    }

    private fun runCase(
        ctx: android.content.Context,
        inflater: LayoutInflater,
        compiler: BlueprintCompiler,
        name: String,
    ) {
        val file = java.io.File("src/debug/res/layout/morpho_bench_$name.xml")
        assertTrue("$name: layout file missing", file.exists())
        val id = ctx.resources.getIdentifier("morpho_bench_$name", "layout", ctx.packageName)
        assertTrue("$name: compiled layout resource missing", id != 0)
        val source = file.readText()
        val node = AndroidXmlImporter.import(source).root
        val blueprint = compiler.compile(node)
        val binary = MorphoBinary.encode(node)
        // D: the compile the build does at build time, done once and kept out of the timed loop.
        val precompiled = compiler.compile(MorphoBinary.decode(binary))

        val expected = ArrayList<String>()
        flat(inflater.inflate(id, null), expected)
        val b0 = ArrayList<String>()
        flat(ViewInflator(ctx).inflate(blueprint), b0)
        assertEquals("$name: morpho-xml builds the same tree", expected, b0)
        val c0 = ArrayList<String>()
        flat(ViewInflator(ctx).inflate(precompiled), c0)
        assertEquals("$name: morpho-mrph builds the same tree", expected, c0)

        val nodes = expected.size
        val warmup = warmupFor(nodes)
        val rounds = roundsFor(nodes)
        repeat(warmup) {
            inflater.inflate(id, null)
            ViewInflator(ctx).inflate(blueprint)
            MorphoBinary.decode(binary).let { compiler.compile(it) }.let { ViewInflator(ctx).inflate(it) }
            ViewInflator(ctx).inflate(precompiled)
        }
        val xs = DoubleArray(rounds)
        val bs = DoubleArray(rounds)
        val cs = DoubleArray(rounds)
        val ds = DoubleArray(rounds)
        for (r in 0 until rounds) {
            var t = System.nanoTime()
            inflater.inflate(id, null)
            xs[r] = (System.nanoTime() - t) / 1000.0
            t = System.nanoTime()
            ViewInflator(ctx).inflate(blueprint)
            bs[r] = (System.nanoTime() - t) / 1000.0
            t = System.nanoTime()
            MorphoBinary.decode(binary).let { compiler.compile(it) }.let { ViewInflator(ctx).inflate(it) }
            cs[r] = (System.nanoTime() - t) / 1000.0
            t = System.nanoTime()
            ViewInflator(ctx).inflate(precompiled)
            ds[r] = (System.nanoTime() - t) / 1000.0
        }
        println("INFLATE $name nodes=$nodes warmup=$warmup rounds=$rounds")
        println("INFLATE   A inflater      [${spread(xs)}]")
        println("INFLATE   B morpho-xml    [${spread(bs)}]")
        println("INFLATE   C morpho-mrph   [${spread(cs)}]")
        println("INFLATE   D morpho-pre    [${spread(ds)}]")
        println(
            "INFLATE   ratio A/C=%.2f A/D=%.2f B/D=%.2f".format(
                median(xs) / median(cs), median(xs) / median(ds), median(bs) / median(ds),
            ),
        )
        // Composition of the Morpho side, each step timed on its own.
        // The importer is quadratic in node count (see the per-node figures), so a 2k-node tree is a single shot.
        val importUs = if (nodes > 1000) {
            val t0 = System.nanoTime()
            AndroidXmlImporter.import(source)
            (System.nanoTime() - t0) / 1000.0
        } else {
            time { AndroidXmlImporter.import(source) }
        }
        val decodeUs = time { MorphoBinary.decode(binary) }
        val compileUs = time { compiler.compile(node) }
        val buildUs = time { ViewInflator(ctx).inflate(precompiled) }
        println(
            "INFLATE   split import=%.0fus (%.0fus/node) decode=%.0fus compile=%.0fus build=%.0fus (C=%.0f D=%.0f)".format(
                importUs, importUs / nodes, decodeUs, compileUs, buildUs, median(cs), median(ds),
            ),
        )
    }
}
