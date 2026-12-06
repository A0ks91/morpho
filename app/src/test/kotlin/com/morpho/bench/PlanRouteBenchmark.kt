package com.morpho.bench

import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.PlanDocument
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The old read against the new one, on the same 121-node tree: decode plus compile plus inflate, against plan
 * decode plus inflate. Alternating in one loop, so both see the same machine state.
 *
 * Opt-in: MORPHO_PLANROUTE=1.
 */
@RunWith(RobolectricTestRunner::class)
class PlanRouteBenchmark {
    private val attributes = listOf("text", "textSize", "orientation", "padding", "background", "marginBottom")
    private val types = listOf("LinearLayout", "TextView", "Button")
    private val rounds = 20

    @After
    fun tearDown() {
        MorphoCatalog.clear()
        ViewFactoryRegistry.clear()
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_PLANROUTE") == "1")
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        MorphoCatalog.installAttributes(0x51A7, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(0x51A7, IntArray(types.size) { 1 + it }, types.toTypedArray())

        val tree = sampleTree(20)
        val compiled = BlueprintCompiler().compileWithBindings(tree, mapOf("title" to "Hello"))
        val nodes = count(compiled.blueprint)
        val treeBytes = MorphoBinary.encode(tree)
        val planBytes = PlanDocument.encode(compiled.blueprint, compiled.dataVariables, compiled.bindings)
        val barePlan = PlanDocument.encode(compiled.blueprint)
        val inflator = ViewInflator(ctx)
        val compiler = BlueprintCompiler()

        fun oldRoute() {
            val node = MorphoBinary.decodeWithData(treeBytes).first
            inflator.inflate(compiler.compileWithBindings(node, emptyMap()).blueprint)
        }

        fun newRoute() {
            val content = PlanDocument.decode(planBytes)!!
            inflator.inflate(content.roots.first())
        }

        repeat(5) {
            oldRoute()
            newRoute()
        }
        val oldTimes = DoubleArray(rounds)
        val newTimes = DoubleArray(rounds)
        val oldBytes = LongArray(rounds)
        val newBytes = LongArray(rounds)
        for (r in 0 until rounds) {
            var before = allocated()
            var t0 = System.nanoTime()
            oldRoute()
            oldTimes[r] = (System.nanoTime() - t0) / 1000.0
            oldBytes[r] = allocated() - before
            before = allocated()
            t0 = System.nanoTime()
            newRoute()
            newTimes[r] = (System.nanoTime() - t0) / 1000.0
            newBytes[r] = allocated() - before
        }

        val oldParse = DoubleArray(rounds)
        val newParse = DoubleArray(rounds)
        val bareRead = DoubleArray(rounds)
        for (r in 0 until rounds) {
            var t0 = System.nanoTime()
            compiler.compileWithBindings(MorphoBinary.decodeWithData(treeBytes).first, emptyMap())
            oldParse[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            PlanDocument.decode(planBytes)
            newParse[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            PlanDocument.decode(barePlan)
            bareRead[r] = (System.nanoTime() - t0) / 1000.0
        }

        println("PLANROUTE read old decode+compile ${stats(oldParse)}")
        println("PLANROUTE read new plan decode    ${stats(newParse)}")
        println("PLANROUTE read bare plan (no vars, no bindings) ${stats(bareRead)}")
        println("PLANROUTE nodes=$nodes treeDoc=${treeBytes.size}B planDoc=${planBytes.size}B planOnly=${barePlan.size}B")
        println("PLANROUTE old tree+compile+inflate ${stats(oldTimes)} alloc=${oldBytes.average().toLong()}B")
        println("PLANROUTE new plan+inflate         ${stats(newTimes)} alloc=${newBytes.average().toLong()}B")
    }

    private fun stats(values: DoubleArray): String {
        val sorted = values.sorted()
        val median = sorted[sorted.size / 2]
        return "median=%.1fus mean=%.1fus".format(median, values.average())
    }

    private fun allocated(): Long {
        val rt = Runtime.getRuntime()
        return rt.totalMemory() - rt.freeMemory()
    }

    private fun count(bp: ViewBlueprint): Int = 1 + bp.children.sumOf { count(it) }
}
