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

        /** The reader stage's route: the plan's own nodes, no blueprint per node. */
        fun nodeRoute() {
            inflator.inflate(PlanDocument.decodeNodes(planBytes)!!.first())
        }

        repeat(5) {
            oldRoute()
            newRoute()
            nodeRoute()
        }
        val oldTimes = DoubleArray(rounds)
        val newTimes = DoubleArray(rounds)
        val nodeTimes = DoubleArray(rounds)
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
            t0 = System.nanoTime()
            nodeRoute()
            nodeTimes[r] = (System.nanoTime() - t0) / 1000.0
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

        var beforeAlloc = allocated()
        repeat(5) { PlanDocument.decode(planBytes) }
        val decodeAlloc = (allocated() - beforeAlloc) / 5
        println("PLANROUTE decode allocates ${decodeAlloc}B for $nodes nodes, ${decodeAlloc / nodes}B per node")

        // The same bytes into PlanNodes: the read path's own node, which is what the reader stage is for.
        var beforeNode = allocated()
        repeat(5) { PlanDocument.decodeNodes(planBytes) }
        val nodeAlloc = (allocated() - beforeNode) / 5
        println("PLANNODE decode allocates ${nodeAlloc}B for $nodes nodes, ${nodeAlloc / nodes}B per node (blueprint ${decodeAlloc / nodes}B per node)")

        // Read time needs more rounds than the inflate loop: a decode of this tree is tens of microseconds, so 20
        // samples sit inside the noise and two passes disagreed. 200 alternating rounds with a warm-up of 50.
        repeat(50) {
            PlanDocument.decode(barePlan)
            PlanDocument.decodeNodes(barePlan)
        }
        val blueprintRead = DoubleArray(200)
        val nodeRead = DoubleArray(200)
        for (r in blueprintRead.indices) {
            var t0 = System.nanoTime()
            PlanDocument.decode(barePlan)
            blueprintRead[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            PlanDocument.decodeNodes(barePlan)
            nodeRead[r] = (System.nanoTime() - t0) / 1000.0
        }
        println("PLANNODE read same bare doc, blueprint ${stats(blueprintRead)} / plan node ${stats(nodeRead)}")
        println("PLANROUTE old tree+compile+inflate ${stats(oldTimes)} ${allocStats(oldBytes)}")
        println("PLANROUTE new plan+inflate         ${stats(newTimes)} ${allocStats(newBytes)}")
        println("PLANROUTE plan node+inflate        ${stats(nodeTimes)}")
    }

    /** Median and range, so a noisy counter shows as a range instead of being hidden by an average. */
    private fun allocStats(bytes: LongArray): String {
        if (bytes[0] < 0) return "alloc=unavailable"
        val sorted = bytes.sorted()
        return "alloc median=${sorted[sorted.size / 2]}B min=${sorted.first()}B max=${sorted.last()}B"
    }

    private fun stats(values: DoubleArray): String {
        val sorted = values.sorted()
        val median = sorted[sorted.size / 2]
        return "median=%.1fus mean=%.1fus".format(median, values.average())
    }

    /**
     * Bytes allocated by this thread, from the JVM's own per-thread allocation counter. Not a heap-size delta: a
     * freeMemory difference moves with GC timing and with whatever else the JVM is doing, which is why an unchanged
     * route once measured 556,827B and then 2,043,503B. When the counter is unavailable the bench says so and the
     * byte columns are left out rather than replaced by a guess.
     */
    private fun allocated(): Long {
        val bean = allocBean ?: return -1
        return bean.getThreadAllocatedBytes(Thread.currentThread().id)
    }

    private val allocBean: com.sun.management.ThreadMXBean? by lazy {
        val bean = java.lang.management.ManagementFactory.getThreadMXBean()
        val sun = bean as? com.sun.management.ThreadMXBean
        if (sun != null && sun.isThreadAllocatedMemorySupported) {
            if (!sun.isThreadAllocatedMemoryEnabled) sun.isThreadAllocatedMemoryEnabled = true
            sun
        } else {
            null
        }
    }
    private fun count(bp: ViewBlueprint): Int = 1 + bp.children.sumOf { count(it) }
}
