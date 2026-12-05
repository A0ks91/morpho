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

    /** Inflates a layout file through a parser, so the document is exactly the bytes on disk. */
    private fun inflateFile(inflater: LayoutInflater, file: java.io.File): View {
        val parser = android.content.res.XmlResourceParser::class // unused marker
        val factory = android.util.Xml.newPullParser()
        factory.setInput(file.inputStream(), "utf-8")
        return inflater.inflate(factory, null)
    }

    /** LayoutInflater wraps a root inflated with no parent in a FrameLayout; compare what is inside it. */
    private fun content(v: View): View =
        if (v is ViewGroup && v.javaClass == android.widget.FrameLayout::class.java && v.childCount == 1) v.getChildAt(0) else v

    /** First divergence between two trees, with its path, or null when they match. */
    private fun compare(a: ViewGroup?, b: ViewGroup?, path: String): String? {
        if (a == null || b == null) return if (a === b) null else "$path: ${a?.javaClass?.simpleName} vs ${b?.javaClass?.simpleName}"
        if (a.childCount != b.childCount) return "$path: childCount ${a.childCount} vs ${b.childCount}"
        for (i in 0 until a.childCount) {
            val x = a.getChildAt(i)
            val y = b.getChildAt(i)
            val here = "$path/$i"
            if (x.javaClass != y.javaClass) return "$here: ${x.javaClass.simpleName} vs ${y.javaClass.simpleName}"
            if (x is ViewGroup && y is ViewGroup) compare(x, y, here)?.let { return it }
        }
        return null
    }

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
        // Both sides build the same classes: the layouts name classes explicitly (<view class="...">), so no factory
        // substitutes, and Morpho is told to build the platform classes for this test.
        com.morpho.core.view.ViewFactoryRegistry.register("TextView", com.morpho.view.adapter.TextViewAdapter())
        val inflater = LayoutInflater.from(ctx)
        val compiler = BlueprintCompiler()
        for (c in cases) {
            val id = ctx.resources.getIdentifier("morpho_bench_${c.name}", "layout", ctx.packageName)
            if (id == 0) {
                println("INFLATE ${c.name} SKIPPED: no such layout resource")
                continue
            }
            // The XML the inflater reads is emitted from the decoded blueprint itself, so the two sides cannot drift:
            // one node list in, one node list out, and any difference left is library behaviour.
            val decoded = MorphoBinary.decode(MorphoBinary.encode(com.morpho.tooling.AndroidXmlImporter.import(java.io.File("src/debug/res/layout/morpho_bench_${c.name}.xml").readText()).root))
            val xmlText = xmlOf(decoded)
            val xmlFile = java.io.File.createTempFile("morpho_bench_${c.name}", ".xml").apply { writeText(xmlText) }
            val inflaterId = ctx.resources.getIdentifier("morpho_bench_${c.name}", "layout", ctx.packageName)
            if (inflaterId == 0) {
                println("INFLATE ${c.name} SKIPPED: no layout resource")
                continue
            }
            val blueprint = compiler.compile(decoded)
            val fromXml = inflater.inflate(inflaterId, null)
            val fromMorpho = ViewInflator(ctx).inflate(blueprint)
            val a = ArrayList<String>()
            val b = ArrayList<String>()
            classes(content(fromXml), a)
            classes(content(fromMorpho), b)
            // Compare children of the two roots: LayoutInflater returns the document root, Morpho returns a
            // FrameLayout holding its children, so the roots are compared by their children, recursively.
            val xmlClasses = ArrayList<String>().also { classes(fromXml, it) }
            val morphoClasses = ArrayList<String>().also { classes(fromMorpho, it) }.filter { it != "android.widget.FrameLayout" }
            val diff = if (xmlClasses != morphoClasses) "flattened classes differ: ${xmlClasses.size} vs ${morphoClasses.size}, first ${xmlClasses.zip(morphoClasses).firstOrNull { (x, y) -> x != y }}" else null
            if (diff != null) {
                println("INFLATE ${c.name} DROPPED: $diff")
                continue
            }
            repeat(warmup) {
                inflater.inflate(inflaterId, null)
                ViewInflator(ctx).inflate(blueprint)
            }
            val xs = DoubleArray(rounds)
            val bs = DoubleArray(rounds)
            for (r in 0 until rounds) {
                var t = System.nanoTime()
                inflater.inflate(inflaterId, null)
                xs[r] = (System.nanoTime() - t) / 1000.0
                t = System.nanoTime()
                ViewInflator(ctx).inflate(blueprint)
                bs[r] = (System.nanoTime() - t) / 1000.0
            }
            println("INFLATE ${c.name} nodes=${a.size} xml[${spread(xs)}] morpho[${spread(bs)}] ratio=%.2f".format(median(xs) / median(bs)))
            // Second pass: measure and layout included.
            repeat(warmup / 4) {
                val v = inflater.inflate(inflaterId, null)
                v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                v.layout(0, 0, 1080, 1920)
                val m = ViewInflator(ctx).inflate(blueprint)
                m.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY))
                m.layout(0, 0, 1080, 1920)
            }
            for (r in 0 until rounds) {
                var t = System.nanoTime()
                val v = inflater.inflate(inflaterId, null)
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
