package com.morpho.bench

import android.view.View
import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import com.morpho.tooling.AndroidXmlImporter
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Bytes allocated per inflate, measured on the calling thread. Wall time on a Robolectric JVM is dominated by view
 * construction and drifts with the machine, so a change that only removes allocations per node hides inside that
 * noise. This counts the allocations instead. Opt-in: MORPHO_ALLOC=1.
 */
@RunWith(RobolectricTestRunner::class)
class InflateAllocationBenchmark {
    private val cases = listOf("flat_121", "deep_121")

    private fun allocatedBytes(): Long {
        val mx = java.lang.management.ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        return mx.getThreadAllocatedBytes(Thread.currentThread().id)
    }

    private fun nodes(v: View, out: MutableList<String> = ArrayList()): Int {
        out.add(v.javaClass.simpleName)
        if (v is ViewGroup) for (i in 0 until v.childCount) nodes(v.getChildAt(i), out)
        return out.size
    }

    @Test
    fun allocationsPerInflate() {
        assumeTrue(System.getenv("MORPHO_ALLOC") == "1")
        val ctx = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Material_Light)
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        com.morpho.core.view.ViewFactoryRegistry.register("TextView", com.morpho.view.adapter.TextViewAdapter())
        val compiler = BlueprintCompiler()
        for (name in cases) {
            val file = java.io.File("src/debug/res/layout/morpho_bench_$name.xml")
            assertTrue("$name: layout file missing", file.exists())
            val node = AndroidXmlImporter.import(file.readText()).root
            val blueprint = compiler.compile(node)
            val precompiled = compiler.compile(MorphoBinary.decode(MorphoBinary.encode(node)))
            val nodeCount = nodes(ViewInflator(ctx).inflate(precompiled))
            val rounds = 60
            repeat(20) {
                ViewInflator(ctx).inflate(blueprint)
                ViewInflator(ctx).inflate(precompiled)
            }
            var before = allocatedBytes()
            repeat(rounds) { ViewInflator(ctx).inflate(blueprint) }
            val b = (allocatedBytes() - before) / rounds.toDouble()
            before = allocatedBytes()
            repeat(rounds) { ViewInflator(ctx).inflate(precompiled) }
            val d = (allocatedBytes() - before) / rounds.toDouble()
            println("ALLOC $name nodes=$nodeCount rounds=$rounds B=%.0f D=%.0f bytes/inflate perNodeB=%.0f perNodeD=%.0f".format(b, d, b / nodeCount, d / nodeCount))
        }
    }
}
