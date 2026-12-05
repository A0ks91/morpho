package com.morpho.bench

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * LayoutInflater on an Android XML layout against Morpho on the same file, real views on both sides, construction
 * only. One source of truth: the layout in app/src/debug/res/layout, read by the inflater and imported by Morpho's own
 * XML importer. Opt-in: MORPHO_INFLATE=1. Robolectric on a JVM, not an ART device.
 */
@RunWith(RobolectricTestRunner::class)
class InflateHeadToHeadBenchmark {
    private val warmup = 200
    private val rounds = 41

    private fun flat(v: View, out: MutableList<String>) {
        out.add(v.javaClass.simpleName)
        if (v is ViewGroup) for (i in 0 until v.childCount) flat(v.getChildAt(i), out)
    }

    private fun median(a: DoubleArray): Double = a.sorted()[a.size / 2]

    private fun spread(a: DoubleArray): String {
        val s = a.sorted()
        return "median=%.0fus min=%.0f max=%.0f".format(s[s.size / 2], s.first(), s.last())
    }

    @Test
    fun flat121() {
        assumeTrue(System.getenv("MORPHO_INFLATE") == "1")
        val ctx = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Material_Light)
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        com.morpho.core.view.ViewFactoryRegistry.register("TextView", com.morpho.view.adapter.TextViewAdapter())
        val inflater = LayoutInflater.from(ctx)
        val file = java.io.File("src/debug/res/layout/morpho_bench_flat_121.xml")
        val id = ctx.resources.getIdentifier("morpho_bench_flat_121", "layout", ctx.packageName)
        assertTrue("layout resource missing", id != 0)
        val node = com.morpho.tooling.AndroidXmlImporter.import(file.readText()).root
        val compiler = BlueprintCompiler()
        val blueprint = compiler.compile(node)
        // Route C: the same tree through the wire format and back, then the same build.
        val binary = MorphoBinary.encode(node)
        val fromBinary = compiler.compile(MorphoBinary.decode(binary))
        val fromXml = inflater.inflate(id, null)
        val fromMorpho = ViewInflator(ctx).inflate(blueprint)
        val a = ArrayList<String>()
        val b = ArrayList<String>()
        flat(fromXml, a)
        flat(fromMorpho, b)
        assertEquals("same tree", a, b)
        repeat(warmup) {
            inflater.inflate(id, null)
            ViewInflator(ctx).inflate(blueprint)
            ViewInflator(ctx).inflate(fromBinary)
        }
        val xs = DoubleArray(rounds)
        val bs = DoubleArray(rounds)
        val cs = DoubleArray(rounds)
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
        }
        val fromBinaryTree = ArrayList<String>()
        flat(ViewInflator(ctx).inflate(fromBinary), fromBinaryTree)
        assertEquals("binary route builds the same tree", a, fromBinaryTree)
        println("INFLATE flat_121 nodes=${a.size}")
        println("INFLATE   inflater   [${spread(xs)}]")
        println("INFLATE   morpho-xml [${spread(bs)}]")
        println("INFLATE   morpho-mrph[${spread(cs)}]")
        println("INFLATE   ratio android/mrph=%.2f".format(median(xs) / median(cs)))
    }
}
