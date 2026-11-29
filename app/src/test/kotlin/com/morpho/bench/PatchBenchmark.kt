package com.morpho.bench

import com.morpho.core.patch.LayoutDiff
import com.morpho.core.patch.LayoutPatcher
import com.morpho.core.patch.PatchResult
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * JVM microbenchmark for layout patches: making one and applying it to a 33 KB layout with one card changed.
 * Opt-in: MORPHO_BENCH=1. Writes app/build/patch-benchmark.md.
 */
class PatchBenchmark {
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

    private fun layout(cards: Int, changed: Int = -1) = buildString {
        append("LinearLayout(id=root, orientation=vertical, width=match_parent, height=match_parent) {\n")
        for (c in 0 until cards) {
            append("  LinearLayout(id=card$c, padding=12, width=match_parent, height=wrap_content) {\n")
            for (i in 0 until 4) {
                val text = if (c == changed && i == 2) "Changed" else "Item $i"
                append("    TextView(id=t${c}_$i, text=$text, textSize=16sp, maxLines=2, width=match_parent, height=wrap_content)\n")
            }
            append("    Button(id=b$c, text=Open, onClick=open$c)\n  }\n")
        }
        append("}\n")
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val old = layout(60)
        val new = layout(60, changed = 30)
        val patch = LayoutDiff.diff(old, new)
        check(LayoutPatcher.apply(old, patch) is PatchResult.Applied)
        val out = StringBuilder("| area | case | median us/op |\n|---|---|---|\n")
        val editBytes = patch.edits.sumOf { it.text.length }
        out.append("| patch | text | ${old.length} chars, patch ${patch.edits.size} edit carrying $editBytes chars |\n")
        out.append("| patch | LayoutDiff.diff, one card changed | %.1f |\n".format(measure { LayoutDiff.diff(old, new) }))
        out.append("| patch | LayoutPatcher.apply | %.1f |\n".format(measure { LayoutPatcher.apply(old, patch) }))
        out.append("| patch | sha256 of the text (inside apply) | %.1f |\n".format(measure { LayoutPatcher.sha256(old) }))
        // the same change as two edits, which takes the line-table path a one-edit patch skips
        val e = patch.edits[0]
        val split = com.morpho.core.patch.LayoutPatch(
            patch.baseHash,
            patch.resultHash,
            listOf(
                com.morpho.core.patch.TextEdit(e.startLine, e.startCol, e.endLine, e.endCol, ""),
                com.morpho.core.patch.TextEdit(e.startLine, e.startCol, e.startLine, e.startCol, e.text),
            ),
        )
        check((LayoutPatcher.apply(old, split) as PatchResult.Applied).text == (LayoutPatcher.apply(old, patch) as PatchResult.Applied).text)
        out.append("| patch | apply, same change as two edits (line table path) | %.1f |\n".format(measure { LayoutPatcher.apply(old, split) }))
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val bytes = old.toByteArray(Charsets.UTF_8)
        out.append("| patch | sha256 with a digest reused across calls | %.1f |\n".format(measure { md.reset(); md.digest(bytes) }))
        out.append("| patch | MessageDigest.getInstance alone | %.1f |\n".format(measure { java.security.MessageDigest.getInstance("SHA-256") }))
        out.append("| patch | old.toByteArray(UTF_8) alone | %.1f |\n".format(measure { old.toByteArray(Charsets.UTF_8) }))
        File("build/patch-benchmark.md").writeText(out.toString())
        println(out)
    }
}
