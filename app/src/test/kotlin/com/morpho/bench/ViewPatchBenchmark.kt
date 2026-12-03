package com.morpho.bench

import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.patch.ViewOp
import com.morpho.core.patch.ViewPatcher
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * JVM microbenchmark for view patches (hot-update `layoutPatches`): applying ops to a parsed
 * 60-card layout tree, next to parsing the layout. Backs the docs claim that patching a tree costs
 * microseconds next to parsing it. Opt-in: MORPHO_BENCH=1. Writes app/build/viewpatch-benchmark.md.
 */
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
}
