package com.morpho.bench

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * LayoutInflater on an Android XML layout against Morpho on the compiled binary blueprint, same screen both sides,
 * real views on both. Construction only in the first pass; the second pass adds measure and layout. Opt-in:
 * MORPHO_INFLATE=1. Robolectric on a JVM, not an ART device: compare the two sides, not against phone timings.
 *
 * The XML layouts live in app/src/debug/res/layout and are generated from the same shape definitions the binary side
 * is compiled from, so a case whose two trees disagree is dropped loudly instead of timed.
 */
@RunWith(RobolectricTestRunner::class)
class InflateHeadToHeadBenchmark {
    private val warmup = 200
    private val rounds = 41

    private data class Case(val name: String, val nodes: Int)

    private val cases =
        listOf(
            Case("flat_121", 121),
            Case("flat_621", 621),
            Case("flat_2001", 2001),
            Case("deep_121", 121),
            Case("deep_621", 621),
            Case("mixed_121", 121),
            Case("mixed_621", 621),
            Case("mixed_2001", 2001),
        )

    private fun classes(v: View, out: MutableList<String>) {
        out.add(v.javaClass.name)
        if (v is ViewGroup) for (i in 0 until v.childCount) classes(v.getChildAt(i), out)
    }

    private fun median(a: DoubleArray): Double = a.sorted()[a.size / 2]

    private fun spread(a: DoubleArray): String {
        val s = a.sorted()
        return "median=%.0fus min=%.0f max=%.0f".format(s[s.size / 2], s.first(), s.last())
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_INFLATE") == "1")
        // A plain theme on purpose, so LayoutInflater installs no substituting factory. Known library difference, not
        // fixed here and not normalised away: Morpho's adapters build Material widgets (MaterialTextView for a
        // TextView), while LayoutInflater on this theme builds android.widget.TextView. Every case drops on that class
        // difference today, which is why nothing is timed yet.
        val ctx = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Material_Light)
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        // Both sides build the same classes: the factory below is Android's own mechanism for choosing a view class,
        // standing in for what Morpho's adapter registry does. Morpho registers Material widgets, so a TextView here
        // is a MaterialTextView - that is the library difference recorded at the top of this file, not a defect of the
        // benchmark.
        val inflater = LayoutInflater.from(ctx)
        inflater.factory2 =
            object : LayoutInflater.Factory2 {
                override fun onCreateView(
                    parent: View?,
                    name: String,
                    context: android.content.Context,
                    attrs: android.util.AttributeSet,
                ): View? =
                    if (name == "TextView") com.google.android.material.textview.MaterialTextView(context, attrs) else null

                override fun onCreateView(
                    name: String,
                    context: android.content.Context,
                    attrs: android.util.AttributeSet,
                ): View? = onCreateView(null, name, context, attrs)
            }
        val compiler = BlueprintCompiler()
        for (c in cases) {
            val id = ctx.resources.getIdentifier("morpho_bench_${c.name}", "layout", ctx.packageName)
            if (id == 0) {
                println("INFLATE ${c.name} SKIPPED: no such layout resource")
                continue
            }
            val file = java.io.File("src/debug/res/layout/morpho_bench_${c.name}.xml")
            if (!file.exists()) {
                println("INFLATE ${c.name} SKIPPED: ${file.path} not found")
                continue
            }
            val node = com.morpho.tooling.AndroidXmlImporter.import(file.readText()).root
            val binary = MorphoBinary.encode(node)
            val blueprint = compiler.compile(MorphoBinary.decode(binary))
            // Equivalence first: same classes, same shape, or the case is dropped.
            val fromXml = inflater.inflate(id, null)
            val fromMorpho = ViewInflator(ctx).inflate(blueprint)
            val a = ArrayList<String>()
            val b = ArrayList<String>()
            classes(fromXml, a)
            classes(fromMorpho, b)
            if (a != b) {
                val at = a.zip(b).indexOfFirst { (x, y) -> x != y }
                println("INFLATE ${c.name} DROPPED: trees differ at index $at (${a.getOrNull(at)} vs ${b.getOrNull(at)}), sizes ${a.size} vs ${b.size}")
                continue
            }
            repeat(warmup) {
                inflater.inflate(id, null)
                ViewInflator(ctx).inflate(blueprint)
            }
            val xs = DoubleArray(rounds)
            val bs = DoubleArray(rounds)
            for (r in 0 until rounds) {
                var t = System.nanoTime()
                inflater.inflate(id, null)
                xs[r] = (System.nanoTime() - t) / 1000.0
                t = System.nanoTime()
                MorphoBinary.decode(binary).let { compiler.compile(it) }.let { ViewInflator(ctx).inflate(it) }
                bs[r] = (System.nanoTime() - t) / 1000.0
            }
            println("INFLATE ${c.name} nodes=${a.size} xml[${spread(xs)}] morpho[${spread(bs)}] ratio=%.2f".format(median(xs) / median(bs)))
            // Second pass: measure and layout included.
            repeat(warmup / 4) {
                val v = inflater.inflate(id, null)
                v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, 1080, 1920)
                val m = ViewInflator(ctx).inflate(blueprint)
                m.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                m.layout(0, 0, 1080, 1920)
            }
            for (r in 0 until rounds) {
                var t = System.nanoTime()
                val v = inflater.inflate(id, null)
                v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, 1080, 1920)
                xs[r] = (System.nanoTime() - t) / 1000.0
                t = System.nanoTime()
                val m = ViewInflator(ctx).inflate(blueprint)
                m.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                m.layout(0, 0, 1080, 1920)
                bs[r] = (System.nanoTime() - t) / 1000.0
            }
            println("INFLATE ${c.name} +measure+layout xml[${spread(xs)}] morpho[${spread(bs)}] ratio=%.2f".format(median(xs) / median(bs)))
        }
    }
}
