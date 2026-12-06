package com.morpho.bench

import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoCatalog
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.PlanDocument
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import android.view.View
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/**
 * The same numbers as [PlanRouteBenchmark], but on a real Android layout from the sample's debug resources instead of
 * a synthetic tree: file size in both formats, read time, full open, and allocation from the JVM's per-thread counter.
 *
 * Opt-in: MORPHO_REALSCREEN=1.
 */
@RunWith(RobolectricTestRunner::class)
class RealScreenBenchmark {
    private val rounds = 15

    @After
    fun tearDown() {
        MorphoCatalog.clear()
        ViewFactoryRegistry.clear()
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_REALSCREEN") == "1")
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)

        val header =
            listOf(
                File("src/debug/res/layout/morpho_test_nav_header.xml"),
                File("app/src/debug/res/layout/morpho_test_nav_header.xml"),
            ).firstOrNull { it.exists() }
        val headerTree = header?.let { com.morpho.tooling.AndroidXmlImporter.import(it.readBytes().inputStream()).root }
        val sampleJson =
            listOf(
                File("../sample/src/main/assets/layouts/sample.json"),
                File("sample/src/main/assets/layouts/sample.json"),
            ).firstOrNull { it.exists() }
        val sampleLogin =
            listOf(
                File("../sample/src/main/assets/layouts/sample_login.json"),
                File("sample/src/main/assets/layouts/sample_login.json"),
            ).firstOrNull { it.exists() }

        val screens = ArrayList<Triple<String, LayoutNode, Int>>()
        headerTree?.let { screens += Triple(header.name, it, header.readBytes().size) }
        sampleJson?.let { f -> screens += Triple(f.name, MoshiStreamingParser().parse(f.readBytes().inputStream()), f.readBytes().size) }
        sampleLogin?.let { f -> screens += Triple(f.name, MoshiStreamingParser().parse(f.readBytes().inputStream()), f.readBytes().size) }
        assert(screens.isNotEmpty()) { "no screen found to measure" }

        val names = LinkedHashSet<String>()
        val types = LinkedHashSet<String>()
        for ((_, tree, _) in screens) collect(tree, names, types)
        MorphoCatalog.installAttributes(0x7EA1, IntArray(names.size) { 4096 + it }, names.toTypedArray())
        MorphoCatalog.installViewTypes(0x7EA1, IntArray(types.size) { 1 + it }, types.toTypedArray())

        for ((label, tree, sourceBytes) in screens) measure(label, tree, sourceBytes, ctx)
    }

    private fun measure(
        label: String,
        tree: LayoutNode,
        sourceBytes: Int,
        ctx: android.content.Context,
    ) {
        val compiler = BlueprintCompiler()
        val compiled = compiler.compileWithBindings(tree, emptyMap())
        val treeBytes = MorphoBinary.encode(tree)
        val planBytes = PlanDocument.encode(compiled.blueprint)
        val nodes = count(tree)
        val inflator = ViewInflator(ctx)

        fun oldRoute() {
            val node = MorphoBinary.decodeWithData(treeBytes).first
            inflator.inflate(compiler.compileWithBindings(node, emptyMap()).blueprint)
        }

        fun newRoute() {
            inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
        }

        /** The reader stage's route: the plan's own nodes, no blueprint per node. */
        fun nodeRoute() {
            inflator.inflate(PlanDocument.decodeNodes(planBytes)!!.first())
        }

        repeat(3) {
            oldRoute()
            newRoute()
            nodeRoute()
        }

        // The proof, before any timing: the screen built from plan nodes is the same view tree as the one built from
        // blueprints, node for node - same class, id, visibility, focus, click, description, layout params and text.
        run {
            val fromBlueprint = inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            val fromNodes = inflator.inflate(PlanDocument.decodeNodes(planBytes)!!.first())
            val difference = treeDifference(fromBlueprint, fromNodes, "")
            println(
                "REALSCREEN $label identity " +
                    if (difference == null) "identical (${viewCount(fromBlueprint)} views, ${nodes} nodes)" else "DIFFERS at $difference",
            )
            assert(difference == null) { "$label built from plan nodes differs: $difference" }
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
            // The third route is timed in the same loop, between the same neighbours every round, so a difference is
            // the route and not the order it ran in.
            t0 = System.nanoTime()
            nodeRoute()
            nodeTimes[r] = (System.nanoTime() - t0) / 1000.0
        }
        val oldRead = DoubleArray(rounds)
        val newRead = DoubleArray(rounds)
        for (r in 0 until rounds) {
            var t0 = System.nanoTime()
            compiler.compileWithBindings(MorphoBinary.decodeWithData(treeBytes).first, emptyMap())
            oldRead[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            PlanDocument.decode(planBytes)
            newRead[r] = (System.nanoTime() - t0) / 1000.0
        }
        println("REALSCREEN $label nodes=$nodes source=${sourceBytes}B tree=${treeBytes.size}B plan=${planBytes.size}B")
        println("REALSCREEN $label read old ${stats(oldRead)} new ${stats(newRead)}")
        println("REALSCREEN $label open old ${stats(oldTimes)} ${alloc(oldBytes)} new ${stats(newTimes)} ${alloc(newBytes)}")
        println("REALSCREEN $label open plan node ${stats(nodeTimes)}")
        com.morpho.core.inflate.InflateProfile.reset()
        com.morpho.core.inflate.InflateProfile.enabled = true
        repeat(3) { newRoute() }
        com.morpho.core.inflate.InflateProfile.enabled = false
        print(com.morpho.core.inflate.InflateProfile.report(limit = 8).prependIndent("REALSCREEN $label stage "))

        // A screen opened twice, the way an app opens, leaves and comes back: the first view is handed back to the pool,
        // so the second open can reuse it. This is the only measurement that says whether reuse is happening at all.
        val rootType = compiled.blueprint.type
        val pooled = DoubleArray(rounds)
        repeat(2) {
            val warm = inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            ViewPool.release(rootType, warm)
            inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
        }
        for (r in 0 until rounds) {
            val first = inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            ViewPool.release(rootType, first)
            com.morpho.core.inflate.InflateProfile.reset()
            com.morpho.core.inflate.InflateProfile.enabled = true
            val t0 = System.nanoTime()
            val second = inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            pooled[r] = (System.nanoTime() - t0) / 1000.0
            com.morpho.core.inflate.InflateProfile.enabled = false
            if (r == rounds - 1) {
                print(com.morpho.core.inflate.InflateProfile.report(limit = 4).prependIndent("REALSCREEN $label pooled-stage "))
            }
            ViewPool.release(rootType, second)
        }
        println("REALSCREEN $label open with the pool warm ${stats(pooled)} against fresh ${stats(newTimes)}")

        // The pool priced against constructing every view, alternating inside one loop so both sides see the same
        // warm-up and the same machine state. Nothing is released here, so both sides construct every view: this is the
        // pool's own overhead on a cold pool, not its benefit.
        val noPool = DoubleArray(rounds)
        val withPool = DoubleArray(rounds)
        for (r in 0 until rounds) {
            ViewPool.reuseDisabled = true
            var t0 = System.nanoTime()
            inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            noPool[r] = (System.nanoTime() - t0) / 1000.0
            ViewPool.reuseDisabled = false
            t0 = System.nanoTime()
            inflator.inflate(PlanDocument.decode(planBytes)!!.roots.first())
            withPool[r] = (System.nanoTime() - t0) / 1000.0
        }
        // The pool's own bookkeeping, on its own: one acquire plus one release, per node.
        val ops = 200
        val t0 = System.nanoTime()
        repeat(ops) {
            val v = ViewPool.acquire(ctx, rootType)
            ViewPool.release(rootType, v)
        }
        val perOp = (System.nanoTime() - t0) / 1000.0 / ops
        println("REALSCREEN $label cold-pool overhead: off ${stats(noPool)} on ${stats(withPool)} acquire+release=%.2fus".format(perOp))

        // What the blueprint itself costs per screen: the bytes one decode allocates, which is the memory the read path
        // materialises for this document. A reader that keeps the plan's own bytes and builds no per-node objects has to
        // beat this number, so it is measured here rather than assumed.
        var before = allocated()
        repeat(10) { PlanDocument.decode(planBytes) }
        val decodeAlloc = (allocated() - before) / 10
        println("REALSCREEN $label decode allocates ${decodeAlloc}B for $nodes nodes")

        // The same bytes into PlanNodes, which is the reader stage: what one read of the plan's own nodes costs, with no
        // blueprint per node. Paired with the blueprint read on the same document in one loop.
        before = allocated()
        repeat(10) { PlanDocument.decodeNodes(planBytes) }
        val nodeAlloc = (allocated() - before) / 10
        val blueprintRead = DoubleArray(20)
        val nodeRead = DoubleArray(20)
        for (r in blueprintRead.indices) {
            var t0 = System.nanoTime()
            PlanDocument.decode(planBytes)
            blueprintRead[r] = (System.nanoTime() - t0) / 1000.0
            t0 = System.nanoTime()
            PlanDocument.decodeNodes(planBytes)
            nodeRead[r] = (System.nanoTime() - t0) / 1000.0
        }
        println("REALSCREEN $label plan node decode allocates ${nodeAlloc}B for $nodes nodes (blueprint ${decodeAlloc}B) read ${stats(blueprintRead)} / ${stats(nodeRead)}")
    }


    /** Views in a tree, so the identity line says how much was compared. */
    private fun viewCount(view: View): Int {
        var n = 1
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) n += viewCount(view.getChildAt(i))
        return n
    }

    /**
     * The first way two view trees differ, or null when they match on everything a user could see: the class, the id,
     * visibility, focusable, clickable, content description, layout params and a TextView's text, at every node.
     */
    private fun treeDifference(
        a: View,
        b: View,
        path: String,
    ): String? {
        val here = if (path.isEmpty()) "root" else path
        if (a.javaClass != b.javaClass) return "$here class ${a.javaClass.simpleName} vs ${b.javaClass.simpleName}"
        if (a.id != b.id) return "$here id ${a.id} vs ${b.id}"
        if (a.visibility != b.visibility) return "$here visibility ${a.visibility} vs ${b.visibility}"
        if (a.isFocusable != b.isFocusable) return "$here focusable ${a.isFocusable} vs ${b.isFocusable}"
        if (a.isClickable != b.isClickable) return "$here clickable ${a.isClickable} vs ${b.isClickable}"
        if (a.contentDescription != b.contentDescription) return "$here description ${a.contentDescription} vs ${b.contentDescription}"
        val pa: android.view.ViewGroup.LayoutParams? = a.layoutParams
        val pb: android.view.ViewGroup.LayoutParams? = b.layoutParams
        if (pa != null && pb != null) {
            if (pa.width != pb.width) return "$here width ${pa.width} vs ${pb.width}"
            if (pa.height != pb.height) return "$here height ${pa.height} vs ${pb.height}"
            if (pa is android.widget.LinearLayout.LayoutParams && pb is android.widget.LinearLayout.LayoutParams) {
                if (pa.weight != pb.weight) return "$here weight ${pa.weight} vs ${pb.weight}"
                if (pa.gravity != pb.gravity) return "$here gravity ${pa.gravity} vs ${pb.gravity}"
            }
            if (pa is android.view.ViewGroup.MarginLayoutParams && pb is android.view.ViewGroup.MarginLayoutParams) {
                if (pa.leftMargin != pb.leftMargin || pa.topMargin != pb.topMargin ||
                    pa.rightMargin != pb.rightMargin || pa.bottomMargin != pb.bottomMargin
                ) {
                    return "$here margins ${pa.leftMargin},${pa.topMargin},${pa.rightMargin},${pa.bottomMargin}" +
                        " vs ${pb.leftMargin},${pb.topMargin},${pb.rightMargin},${pb.bottomMargin}"
                }
            }
        }
        if (a is android.widget.TextView && b is android.widget.TextView && a.text?.toString() != b.text?.toString()) {
            return "$here text '${a.text}' vs '${b.text}'"
        }
        val ga = a as? android.view.ViewGroup
        val gb = b as? android.view.ViewGroup
        if (ga != null && gb != null) {
            if (ga.childCount != gb.childCount) return "$here children ${ga.childCount} vs ${gb.childCount}"
            for (i in 0 until ga.childCount) {
                treeDifference(ga.getChildAt(i), gb.getChildAt(i), "$here/$i")?.let { return it }
            }
        }
        return null
    }

    private fun collect(
        node: LayoutNode,
        names: MutableSet<String>,
        types: MutableSet<String>,
    ) {
        types += node.type
        node.attributes?.keys?.let { names += it }
        node.layoutParams?.keys?.let { names += it }
        node.children?.forEach { collect(it, names, types) }
    }

    private fun count(n: LayoutNode): Int = 1 + (n.children?.sumOf { count(it) } ?: 0)

    private fun stats(values: DoubleArray): String {
        val sorted = values.sorted()
        return "median=%.1fus".format(sorted[sorted.size / 2])
    }

    private fun alloc(bytes: LongArray): String {
        if (bytes[0] < 0) return "alloc=unavailable"
        val sorted = bytes.sorted()
        return "alloc median=${sorted[sorted.size / 2]}B"
    }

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
}
