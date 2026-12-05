package com.morpho.bench

import com.morpho.core.parser.MorphoBinary
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The same screen read two ways: an Android XML layout imported to Morpho's tree, and the same layout as an MRPH
 * binary blueprint decoded to that tree. Construction only - no Android views are built on either side, so view
 * construction cancels and is not part of the number. The two are alternated round by round so neither keeps a
 * cached-parse advantage. Opt-in: MORPHO_XMLBIN=1. Prints one XMLBIN line.
 */
@RunWith(RobolectricTestRunner::class)
class XmlVsBinaryBenchmark {
    private val rounds = 41
    private val warmup = 200

    private fun stats(a: DoubleArray): String {
        val sorted = a.sorted()
        return "mean=%.1f median=%.1f min=%.1f max=%.1f".format(a.average(), sorted[a.size / 2], sorted.first(), sorted.last())
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_XMLBIN") == "1")
        val tree = sampleTree(20)
        val xml = xmlOf(tree).toByteArray()
        val bin = MorphoBinary.encode(tree)
        val fromXml = com.morpho.tooling.AndroidXmlImporter.import(xml.inputStream()).root
        val fromBin = MorphoBinary.decode(bin)
        fun count(n: com.morpho.core.parser.LayoutNode): Int = 1 + (n.children?.sumOf { count(it) } ?: 0)
        repeat(warmup) {
            com.morpho.tooling.AndroidXmlImporter.import(xml.inputStream())
            MorphoBinary.decode(bin)
        }
        val xs = DoubleArray(rounds)
        val bs = DoubleArray(rounds)
        for (r in 0 until rounds) {
            val t0 = System.nanoTime()
            com.morpho.tooling.AndroidXmlImporter.import(xml.inputStream())
            xs[r] = (System.nanoTime() - t0) / 1000.0
            val t1 = System.nanoTime()
            MorphoBinary.decode(bin)
            bs[r] = (System.nanoTime() - t1) / 1000.0
        }
        println("XMLBIN nodes xml=${count(fromXml)} binary=${count(fromBin)} xmlbytes=${xml.size} binbytes=${bin.size}")
        println("XMLBIN xml ${stats(xs)}")
        println("XMLBIN binary ${stats(bs)}")
        println("XMLBIN ratio=%.2f (xml mean / binary mean)".format(xs.average() / bs.average()))
    }
}
