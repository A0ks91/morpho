package com.morpho.bench

import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.patch.ViewOp
import com.morpho.core.patch.ViewPatchBinary
import com.morpho.core.patch.ViewPatcher
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * JVM microbenchmark for view patches (hot-update `layoutPatches`): applying ops to a parsed
 * 60-card layout tree, next to parsing the layout. Backs the docs claim that patching a tree costs
 * microseconds next to parsing it. Opt-in: MORPHO_BENCH=1. Writes app/build/viewpatch-benchmark.md.
 */
@RunWith(RobolectricTestRunner::class) // org.json needs the android shadows
class ViewPatchBenchmark {
    private val warmup = 50
    private val rounds = 31

    private inline fun measure(block: () -> Unit): Double {
        repeat(warmup) { block() }
        val t = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            block()
            t[r] = (System.nanoTime() - t0) / 1000.0
        }
        t.sort()
        return t[rounds / 2]
    }

    private fun layout(cards: Int) = buildString {
        append("LinearLayout(id=root, orientation=vertical, width=match_parent, height=match_parent) {\n")
        for (c in 0 until cards) {
            append("  LinearLayout(id=card$c, padding=12, width=match_parent, height=wrap_content) {\n")
            for (i in 0 until 4) {
                append("    TextView(id=t${c}_$i, text=\"Item $i\", textSize=16sp, maxLines=2, width=match_parent, height=wrap_content)\n")
            }
            append("    Button(id=b$c, text=Open, onClick=open$c)\n  }\n")
        }
        append("}\n")
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val src = layout(60)
        val tree = MorphoMlParser().parse(src)
        val ops = listOf(
            ViewOp.Set("id:t30_2", attrs = mapOf("text" to "Changed", "textColor" to "#FF5722")),
            ViewOp.Remove("id:b10"),
            ViewOp.Replace("id:t5_1", com.morpho.core.parser.LayoutNode(type = "Button", id = "t5_1", attributes = mapOf("text" to "Swapped"))),
        )
        check(ViewPatcher.apply(tree, ops).reports.all { it.status == com.morpho.core.patch.ViewOpStatus.APPLIED })
        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        out.append("| view patch | layout: 60 cards, 305 views, ${src.length} chars (MorphoML) |\n")
        out.append("| view patch | MorphoMlParser.parse | %.1f |\n".format(measure { MorphoMlParser().parse(src) }))
        out.append("| view patch | ViewPatcher.apply, 3 ops (set+remove+replace) | %.1f |\n".format(measure { ViewPatcher.apply(tree, ops) }))
        out.append("| view patch | parse + apply (a patched layout's render load) | %.1f |\n".format(measure { ViewPatcher.apply(MorphoMlParser().parse(src), ops) }))
        println(out)
        File("build/viewpatch-benchmark.md").writeText(out.toString())
    }

    /**
     * The transport comparison: writing and reading a patch as MVP bytes against the JSON path.
     * The JSON read number is a LOWER bound for that side: it stops at having the canonical ops
     * text hashed, before the per-op JSONObject walk the real JSON path still needs to build ops,
     * while the MVP number ends with the finished ops in hand.
     */
    @Test fun transportComparison() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        // A patch the size of a real screen edit: set text/color/size on 40 views, remove 5, replace 1.
        val ops = ArrayList<ViewOp>()
        for (c in 0 until 40) {
            ops.add(ViewOp.Set("id:t${c}_2", attrs = mapOf("text" to "Changed $c", "textColor" to "#FF5722", "textSize" to 16), layoutParams = mapOf("layout_height" to "wrap_content")))
        }
        for (c in 0 until 5) ops.add(ViewOp.Remove("id:b$c"))
        ops.add(ViewOp.Replace("id:t5_1", com.morpho.core.parser.LayoutNode(type = "Button", id = "t5_1", attributes = mapOf("text" to "Swapped"))))

        // The JSON form, exactly as a manifest carries it.
        val arr = org.json.JSONArray()
        for (op in ops) {
            val o = org.json.JSONObject()
            when (op) {
                is ViewOp.Set -> {
                    o.put("op", "set"); o.put("target", op.target)
                    o.put("attrs", org.json.JSONObject(op.attrs)); o.put("layoutParams", org.json.JSONObject(op.layoutParams))
                }
                is ViewOp.Remove -> { o.put("op", "remove"); o.put("target", op.target) }
                is ViewOp.Replace -> {
                    o.put("op", "replace"); o.put("target", op.target)
                    o.put("view", org.json.JSONObject().put("type", op.view.type).put("id", op.view.id).put("attributes", org.json.JSONObject(op.view.attributes)))
                }
            }
            arr.put(o)
        }
        val jsonText = com.morpho.runtime.MorphoUpdate.canonicalJson(arr)
        val mvpBytes = ViewPatchBinary.encode("home", ops)
        check(ViewPatchBinary.decode(mvpBytes).second.size == ops.size)

        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        out.append("| view patch transport | patch: ${ops.size} ops (40 set, 5 remove, 1 replace) |\n")
        out.append("| view patch transport | bytes on the wire: JSON ${jsonText.toByteArray().size} vs MVP ${mvpBytes.size} |\n")
        out.append("| view patch transport | write JSON: build the canonical ops text | %.1f |\n".format(measure { com.morpho.runtime.MorphoUpdate.canonicalJson(org.json.JSONArray(jsonText)) }))
        out.append("| view patch transport | write MVP: ViewPatchBinary.encode | %.1f |\n".format(measure { ViewPatchBinary.encode("home", ops) }))
        out.append("| view patch transport | read JSON: parse + re-canonicalize + sha256 (lower bound, ops still unbuilt) | %.1f |\n".format(measure {
            val text = com.morpho.runtime.MorphoUpdate.canonicalJson(org.json.JSONArray(jsonText))
            java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        }))
        out.append("| view patch transport | read MVP: ViewPatchBinary.decode + sha256 (finished ops) | %.1f |\n".format(measure {
            val decoded = ViewPatchBinary.decode(mvpBytes)
            java.security.MessageDigest.getInstance("SHA-256").digest(mvpBytes)
            check(decoded.second.size == ops.size)
        }))
        val tree = MorphoMlParser().parse(layout(60))
        out.append("| view patch transport | ViewPatcher.apply (identical for both) | %.1f |\n".format(measure { ViewPatcher.apply(tree, ops.take(3)) }))
        println(out)
        File("build/viewpatch-transport-benchmark.md").writeText(out.toString())
    }

    private var deepCounter = 0

    /** A deep, wide tree: [depth] levels, [branch] children per level (depth 7 x branch 3 = 3,280 views). */
    private fun deepTree(depth: Int, branch: Int): String {
        deepCounter = 0
        val sb = StringBuilder()
        fun node(d: Int, indent: String) {
            val id = deepCounter++
            if (d == 0) {
                sb.append(indent).append("TextView(id=n$id, text=\"x\", width=match_parent, height=wrap_content)\n")
            } else {
                sb.append(indent).append("LinearLayout(id=n$id, orientation=vertical, width=match_parent, height=wrap_content) {\n")
                for (i in 0 until branch) node(d - 1, "$indent  ")
                sb.append(indent).append("}\n")
            }
        }
        node(depth, "")
        return sb.toString()
    }

    /**
     * Phase breakdown of ViewPatcher.apply on a realistic 46-op patch against the 305-view card
     * layout, using ViewPatcherProfile counters: where do the microseconds actually go?
     */
    @Test fun applyProfile() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val src = layout(60)
        val tree = MorphoMlParser().parse(src)
        val ops = ArrayList<ViewOp>()
        for (c in 0 until 40) {
            ops.add(ViewOp.Set("id:t${c}_2", attrs = mapOf("text" to "Changed $c", "textColor" to "#FF5722", "textSize" to 16), layoutParams = mapOf("layout_height" to "wrap_content")))
        }
        for (c in 0 until 5) ops.add(ViewOp.Remove("id:b$c"))
        ops.add(ViewOp.Replace("id:t5_1", com.morpho.core.parser.LayoutNode(type = "Button", id = "t5_1", attributes = mapOf("text" to "Swapped"))))
        check(ViewPatcher.apply(tree, ops).reports.all { it.status == com.morpho.core.patch.ViewOpStatus.APPLIED })

        // Warm up without profiling, then profile full rounds.
        repeat(50) { ViewPatcher.apply(tree, ops) }
        val rounds = 31
        fun phase(block: (LongArray) -> Unit): Double {
            val t = DoubleArray(rounds)
            val acc = LongArray(1)
            for (r in 0 until rounds) {
                acc[0] = 0
                block(acc)
                t[r] = acc[0] / 1000.0
            }
            t.sort()
            return t[rounds / 2]
        }
        fun profiled(field: (com.morpho.core.patch.ViewPatcherProfile) -> Long): Double {
            val t = DoubleArray(rounds)
            for (r in 0 until rounds) {
                com.morpho.core.patch.ViewPatcherProfile.reset()
                com.morpho.core.patch.ViewPatcherProfile.enabled = true
                ViewPatcher.apply(tree, ops)
                com.morpho.core.patch.ViewPatcherProfile.enabled = false
                t[r] = field(com.morpho.core.patch.ViewPatcherProfile) / 1000.0
            }
            t.sort()
            return t[rounds / 2]
        }
        val out = StringBuilder("| phase | median us per apply of 46 ops (305 views) |\n|---|---|\n")
        out.append("| total apply (profiling off) | %.2f |\n".format(measure { ViewPatcher.apply(tree, ops) }))
        out.append("| total apply (profiling on) | %.2f |\n".format(measure {
            com.morpho.core.patch.ViewPatcherProfile.enabled = true
            ViewPatcher.apply(tree, ops)
            com.morpho.core.patch.ViewPatcherProfile.enabled = false
        }))
        out.append("| id-index build | %.2f |\n".format(profiled { it.indexBuildNs }))
        out.append("| target resolve (all ops) | %.2f |\n".format(profiled { it.resolveNs }))
        out.append("| nodeAt walks (all ops) | %.2f |\n".format(profiled { it.nodeAtNs }))
        out.append("| attr/id/params merge (set+replace) | %.2f |\n".format(profiled { it.mergeNs }))
        out.append("| spine rebuild (editAt) | %.2f |\n".format(profiled { it.editNs }))
        out.append("| id-index maintenance (remove+replace) | %.2f |\n".format(profiled { it.indexMaintainNs }))
        println(out)
        File("build/viewpatch-apply-profile.md").writeText(out.toString())
    }

    /**
     * View-by-id target lookup on a deep, wide layout: 12 set ops aimed at the LAST views in
     * depth-first order (the worst case for a per-op tree walk). The indexed applier walks the
     * tree once, then each lookup is a map read.
     */
    @Test fun idLookup() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val src = deepTree(7, 3)
        val tree = MorphoMlParser().parse(src)
        val total = deepCounter
        val ops = (0 until 12).map { k ->
            ViewOp.Set("id:n${total - 1 - k}", attrs = mapOf("text" to "Changed $k"))
        }
        check(ViewPatcher.apply(tree, ops).reports.all { it.status == com.morpho.core.patch.ViewOpStatus.APPLIED })
        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        out.append("| id lookup | layout: depth 7 x branch 3, $total views, ${src.length} chars (MorphoML) |\n")
        out.append("| id lookup | ViewPatcher.apply, 12 set ops on the 12 deepest ids | %.1f |\n".format(measure { ViewPatcher.apply(tree, ops) }))
        println(out)
        File("build/viewpatch-idlookup-benchmark.md").writeText(out.toString())
    }
}
