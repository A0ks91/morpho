package com.morpho.bench

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Parse cost of one JSON document and one MRPH document, median of timed rounds, per document. Opt-in:
 * MORPHO_PARSER_CUTS=1. Prints PARSECUT lines. A JVM harness, not a device.
 *
 * Always run it with `--rerun --no-build-cache`. Gradle keys up-to-dateness on content hashes, so touching a source
 * file does not force a rerun, and without --no-build-cache a repeat of an identical tree restores the previous run's
 * result XML verbatim, which reads as a perfect measurement. One pair is also not enough to settle a cut: this
 * harness drifts by up to 18% run to run, so alternate before and after and compare the medians.
 */
@RunWith(RobolectricTestRunner::class)
class ParserCutsBenchmark {
    private val warmup = 40
    private val rounds = 21
    private val inner = 10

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

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_PARSER_CUTS") == "1")
        val parser = MoshiStreamingParser()
        for (cards in intArrayOf(20, 100)) {
            val tree = sampleTree(cards)
            val j = jsonOf(tree).toByteArray()
            val b = MorphoBinary.encode(tree)
            assertEquals(parser.parse(j.inputStream()), MorphoBinary.decode(b))
            val nodes = 1 + cards * 6
            val pj = measure { parser.parse(j.inputStream()) }
            val pb = measure { MorphoBinary.decode(b) }
            println("PARSECUT nodes=$nodes json=%.1fus binary=%.1fus".format(pj, pb))
        }
    }
}
