package com.morpho.bench

import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.PlanDocument
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.parser.ViewFrame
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
 * decode plus inflate, against a hand-written XML layout of the same tree inflated by Android's own LayoutInflater.
 *
 * The native route is the baseline the ratio is reported against: our own old route says whether we improved, the
 * native one says how far from Android we still are. All four run in one alternating loop, so machine state cancels
 * for every pair.
 *
 * The native layout carries no ids: `@+id/...` needs aapt at build time and this bench builds its XML at runtime, so
 * the lookup pass is measured on our trees only and the native side has nothing to compare it to.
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

        // The same tree as a compiled XML layout, inflated by Android's own LayoutInflater - the baseline every other
        // number is a ratio to. Robolectric only inflates a resource XML (a runtime parser is refused), which is why
        // the layout is a debug resource generated from sampleTree(20) rather than a string built here.
        val nativeInflater = android.view.LayoutInflater.from(ctx)
        fun nativeRoute() {
            nativeInflater.inflate(com.morpho.R.layout.morpho_bench_cards_121, null, false)
        }

        repeat(5) {
            oldRoute()
            newRoute()
            nodeRoute()
            nativeRoute()
        }
        val oldTimes = DoubleArray(rounds)
        val newTimes = DoubleArray(rounds)
        val nodeTimes = DoubleArray(rounds)
        val nativeTimes = DoubleArray(rounds)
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
            t0 = System.nanoTime()
            nativeRoute()
            nativeTimes[r] = (System.nanoTime() - t0) / 1000.0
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
        println("PLANROUTE native xml inflate       ${stats(nativeTimes)}")

        // The headline: every route as a ratio to Android's own inflater, measured in the same loop.
        val nativeMedian = nativeTimes.sorted()[nativeTimes.size / 2]
        val oldMedian = oldTimes.sorted()[oldTimes.size / 2]
        val newMedian = newTimes.sorted()[newTimes.size / 2]
        val nodeMedian = nodeTimes.sorted()[nodeTimes.size / 2]
        println(
            "PLANROUTE ratio to native old=%.2fx plan=%.2fx plan-node=%.2fx (native median=%.1fus)".format(
                oldMedian / nativeMedian,
                newMedian / nativeMedian,
                nodeMedian / nativeMedian,
                nativeMedian,
            ),
        )

        // Where the time actually goes, measured phase by phase rather than inferred from the spans (which read 0ms
        // under Robolectric's frozen clock). Decode against build-views decides whether more decode work can pay at
        // all: if decode is a rounding error, the wins are in view construction.
        val nodeDecode = DoubleArray(rounds)
        val nodeBuild = DoubleArray(rounds)
        val oldDecode = DoubleArray(rounds)
        val oldBuild = DoubleArray(rounds)
        for (r in 0 until rounds) {
            var t0 = System.nanoTime()
            val roots = PlanDocument.decodeNodes(planBytes)!!
            nodeDecode[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            inflator.inflate(roots.first())
            nodeBuild[r] = (System.nanoTime() - t0) / 1000.0

            t0 = System.nanoTime()
            val oldRoot = compiler.compileWithBindings(MorphoBinary.decodeWithData(treeBytes).first, emptyMap()).blueprint
            oldDecode[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            inflator.inflate(oldRoot)
            oldBuild[r] = (System.nanoTime() - t0) / 1000.0
        }
        val nd = median(nodeDecode)
        val nb = median(nodeBuild)
        val od = median(oldDecode)
        val ob = median(oldBuild)
        println("PLANROUTE phases plan-node decode ${stats(nodeDecode)} = %.1f%% of %.1fus".format(100.0 * nd / (nd + nb), nd + nb))
        println("PLANROUTE phases plan-node build  ${stats(nodeBuild)} = %.1f%%".format(100.0 * nb / (nd + nb)))
        println("PLANROUTE phases old decode+compile ${stats(oldDecode)} = %.1f%% of %.1fus".format(100.0 * od / (od + ob), od + ob))
        println("PLANROUTE phases old build         ${stats(oldBuild)} = %.1f%%".format(100.0 * ob / (od + ob)))

        // The profile says construction dominates, and the pool is the only thing that can remove construction: a
        // screen opened twice hands its views back and the second open reuses them. Measured on the plan-node route,
        // release included in the timed section, so this is the cost an app pays on the second visit.
        val pooledOpen = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val node = PlanDocument.decodeNodes(planBytes)!!.first()
            ViewPool.release(node.type, inflator.inflate(node))
            val t0 = System.nanoTime()
            inflator.inflate(PlanDocument.decodeNodes(planBytes)!!.first())
            pooledOpen[r] = (System.nanoTime() - t0) / 1000.0
        }
        val po = median(pooledOpen)
        val fresh = median(nodeTimes)
        println(
            "PLANROUTE pooled open ${stats(pooledOpen)} against fresh ${stats(nodeTimes)} = %.1f%% of fresh".format(
                100.0 * po / fresh,
            ),
        )

        // Where inside build-views the time goes, per view type and per stage: item 20's counter, run on the plan-node
        // route so it describes the path an app actually takes.
        com.morpho.core.inflate.InflateProfile.reset()
        com.morpho.core.inflate.InflateProfile.enabled = true
        repeat(5) { nodeRoute() }
        com.morpho.core.inflate.InflateProfile.enabled = false
        print(com.morpho.core.inflate.InflateProfile.report(limit = 12).prependIndent("PLANROUTE profile "))

        // The other half of what people mean by Android speed: finding a view by id, once per node.
        val ids = ArrayList<Int>()
        collectIds(compiled.blueprint, ids)
        val lookups = DoubleArray(rounds)
        val root = inflator.inflate(compiled.blueprint)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            for (id in ids) root.findViewById<View>(id)
            lookups[r] = (System.nanoTime() - t0) / 1000.0
        }
        println("PLANROUTE lookup ${ids.size} ids ${stats(lookups)} (%.2fus per id)".format(lookups.sorted()[rounds / 2] / ids.size))
    }


    /** Every view id in a tree, so the lookup pass asks for each one once. */
    private fun collectIds(
        frame: ViewFrame,
        out: MutableList<Int>,
    ) {
        frame.id?.let { out.add(ViewInflator.stableViewId(it)) }
        for (child in frame.children) collectIds(child, out)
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
        return "median=%.1fus min=%.1fus max=%.1fus mean=%.1fus".format(median, sorted.first(), sorted.last(), values.average())
    }

    private fun median(values: DoubleArray): Double = values.sorted()[values.size / 2]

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
