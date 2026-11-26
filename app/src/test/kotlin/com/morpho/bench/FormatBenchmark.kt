package com.morpho.bench

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MorphoMlWriter
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * JVM microbenchmark: JSON vs MorphoML vs MRPH binary on the same layout tree.
 *
 * Opt-in so CI stays fast: set the environment variable MORPHO_BENCH=1.
 * Results go to stdout and app/build/benchmark-results.md.
 * Method: WARMUP rounds discarded, then ROUNDS timed rounds; each round runs INNER
 * iterations; the reported value is the median round divided by INNER (microseconds per op).
 * This is a JVM measurement, not a device measurement: absolute numbers on a phone differ.
 */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class FormatBenchmark {
    private val warmup = 80
    private val rounds = 41
    private val inner = 20

    private fun sample(cards: Int): LayoutNode = LayoutNode(
        type = "LinearLayout", id = "root",
        attributes = mapOf("orientation" to "vertical", "padding" to 16),
        layoutParams = mapOf("width" to "match_parent", "height" to "match_parent"),
        children = (0 until cards).map { c ->
            LayoutNode(
                type = "LinearLayout", id = "card$c",
                attributes = mapOf("orientation" to "vertical", "padding" to 12, "background" to "#FFFFFF"),
                layoutParams = mapOf("width" to "match_parent", "height" to "wrap_content", "marginBottom" to 8),
                children = (0 until 4).map { i ->
                    LayoutNode(
                        type = "TextView", id = "t${c}_$i",
                        attributes = mapOf("textSize" to "16sp", "textColor" to "#333333", "maxLines" to 2),
                        layoutParams = mapOf("width" to "match_parent", "height" to "wrap_content"),
                        bindings = mapOf("text" to "@{item$c.field$i}")
                    )
                } + LayoutNode(type = "Button", id = "b$c", attributes = mapOf("text" to "Open"))
            )
        }
    )

    private fun json(n: LayoutNode): String {
        val sb = StringBuilder("{\"version\":1,\"root\":")
        fun v(x: Any): String = if (x is String) "\"" + x.replace("\"", "\\\"") + "\"" else x.toString()
        fun map(m: Map<String, Any>) = m.entries.joinToString(",", "{", "}") { "\"${it.key}\":${v(it.value)}" }
        fun node(n: LayoutNode) {
            sb.append("{\"type\":\"${n.type}\"")
            n.id?.let { sb.append(",\"id\":\"$it\"") }
            n.attributes?.let { sb.append(",\"attributes\":").append(map(it)) }
            n.layoutParams?.let { sb.append(",\"layoutParams\":").append(map(it)) }
            n.bindings?.let { sb.append(",\"bindings\":").append(map(it)) }
            n.children?.let { ch -> sb.append(",\"children\":["); ch.forEachIndexed { i, c -> if (i > 0) sb.append(','); node(c) }; sb.append(']') }
            sb.append('}')
        }
        node(n); sb.append('}')
        return sb.toString()
    }

    private fun xml(n: LayoutNode): String {
        val sb = StringBuilder("<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\" android:layout_width=\"match_parent\" android:layout_height=\"match_parent\">")
        fun node(n: LayoutNode) {
            sb.append('<').append(n.type)
            n.id?.let { sb.append(" android:id=\"@+id/$it\"") }
            n.attributes?.forEach { (k, v) -> sb.append(" android:$k=\"$v\"") }
            n.layoutParams?.forEach { (k, v) -> sb.append(" android:layout_$k=\"$v\"") }
            n.bindings?.forEach { (k, v) -> sb.append(" android:$k=\"$v\"") }
            val ch = n.children
            if (ch == null) sb.append("/>") else { sb.append('>'); ch.forEach { node(it) }; sb.append("</").append(n.type).append('>') }
        }
        node(n)
        return sb.append("</LinearLayout>").toString()
    }

    private fun count(n: LayoutNode): Int = 1 + (n.children?.sumOf { count(it) } ?: 0)

    private inline fun measure(block: () -> Unit): Double {
        repeat(warmup) { repeat(inner) { block() } }
        val times = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            repeat(inner) { block() }
            times[r] = (System.nanoTime() - t0) / 1000.0 / inner
        }
        times.sort()
        return times[rounds / 2]
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val out = StringBuilder()
        out.append("| nodes | format | bytes | parse us | write us |\n|---|---|---|---|---|\n")
        val parser = MoshiStreamingParser()
        val ml = MorphoMlParser()
        sample(100).let { t -> val j0 = json(t).toByteArray(); val b0 = MorphoBinary.encode(t); val m0 = MorphoMlWriter.write(t, pretty = false)
            repeat(300) { parser.parse(j0.inputStream()); ml.parse(m0); MorphoBinary.decode(b0); MorphoBinary.encode(t) } }
        for (cards in intArrayOf(2, 20, 100)) {
            val tree = sample(cards)
            val j = json(tree).toByteArray()
            val m = MorphoMlWriter.write(tree, pretty = false)
            val mb = m.toByteArray()
            val b = MorphoBinary.encode(tree)
            // correctness first: all three must decode to the same tree
            val fromJson = parser.parse(j.inputStream())
            assertEquals(fromJson, parser.parse(mb.inputStream()))
            assertEquals(fromJson, MorphoBinary.decode(b))
            val nodes = count(tree)
            val pj = measure { parser.parse(j.inputStream()) }
            val pm = measure { ml.parse(m) }
            val pb = measure { MorphoBinary.decode(b) }
            val wm = measure { MorphoMlWriter.write(tree, pretty = false) }
            val wb = measure { MorphoBinary.encode(tree) }
            out.append("| $nodes | JSON | ${j.size} | %.1f | n/a |\n".format(pj))
            out.append("| $nodes | MorphoML | ${mb.size} | %.1f | %.1f |\n".format(pm, wm))
            out.append("| $nodes | MRPH binary | ${b.size} | %.1f | %.1f |\n".format(pb, wb))
        }
        val xmlTree = sample(100)
        val x = xml(xmlTree).toByteArray()
        assertEquals(count(xmlTree) + 1, count(com.morpho.tooling.AndroidXmlImporter.import(x.inputStream()).root))
        val px = measure { parser.parse(x.inputStream()) }
        out.append("\nAndroid layout XML import (${count(xmlTree) + 1} nodes, ${x.size} bytes): %.1f us parse to LayoutNode\n".format(px))
        val xmlText = String(x, Charsets.UTF_8)
        val viaNode = measure { com.morpho.tooling.AndroidXmlImporter.toBinary(xmlText) }
        val importOnly = measure { com.morpho.tooling.AndroidXmlImporter.import(xmlText) }
        val node = com.morpho.tooling.AndroidXmlImporter.import(xmlText).root
        val encodeOnly = measure { MorphoBinary.encode(node) }
        out.append("XML to MRPH, route XML to LayoutNode to binary: %.1f us total (import %.1f us, encode %.1f us)\n".format(viaNode, importOnly, encodeOnly))
        val tree = sample(100)
        val compiler = BlueprintCompiler()
        val bp = compiler.compile(tree)
        val bp2 = compiler.compile(sample(100).let { t ->
            t.copy(children = t.children!!.mapIndexed { i, c -> if (i == 50) c.copy(children = c.children!!.map { it.copy(attributes = it.attributes?.plus("maxLines" to 3)) }) else c })
        })
        val compileUs = measure { compiler.compile(tree) }
        val compileOldUs = measure { compiler.compileWithBindings(tree).blueprint }
        fun diffAll(a: com.morpho.core.parser.ViewBlueprint, b: com.morpho.core.parser.ViewBlueprint): Int {
            var changed = if (com.morpho.core.inflate.BlueprintDiffer.diff(a, b).attrsChanged) 1 else 0
            for (i in a.children.indices) changed += diffAll(a.children[i], b.children[i])
            return changed
        }
        assertEquals(5, diffAll(bp, bp2))
        val diffUs = measure { diffAll(bp, bp2) }
        out.append("\nCompile (LayoutNode to ViewBlueprint, ${count(tree)} nodes): %.1f us (binding-aware path, the old compile: %.1f us)\n".format(compileUs, compileOldUs))
        out.append("Full-tree BlueprintDiffer walk (five views in one card changed, 601 nodes): %.1f us\n".format(diffUs))
        val text = out.toString()
        println(text)
        File("build/benchmark-results.md").writeText(text)
    }
}
