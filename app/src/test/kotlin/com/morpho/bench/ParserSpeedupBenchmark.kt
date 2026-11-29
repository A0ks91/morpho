package com.morpho.bench

import com.morpho.core.inflate.LayoutBinaryCache
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MorphoMlWriter
import com.morpho.core.parser.PreviousMorphoMlParser
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * MorphoML parse, in one JVM: the previous implementation against the current one on the same
 * plain document, and the current one on a plain document against the same tree written in the
 * marked form.
 *
 * Both parsers are warmed up together and rounds alternate, so JIT state and GC are shared and
 * what is left is the difference between the two, not the difference between two runs.
 * Opt-in: set MORPHO_BENCH=1. Results go to stdout and app/build/parser-speedup.md.
 */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class ParserSpeedupBenchmark {
    private val warmup = 80
    private val rounds = 41
    private val inner = 20

    /** Timed once per round, alternating which one goes first. */
    private fun timeBoth(
        a: () -> Unit,
        b: () -> Unit,
    ): Pair<Double, Double> {
        repeat(warmup) {
            a()
            b()
        }
        val ta = DoubleArray(rounds)
        val tb = DoubleArray(rounds)
        for (r in 0 until rounds) {
            if (r % 2 == 0) {
                ta[r] = time(a)
                tb[r] = time(b)
            } else {
                tb[r] = time(b)
                ta[r] = time(a)
            }
        }
        ta.sort()
        tb.sort()
        // The minimum is the least disturbed round: this box has one CPU, so the median carries
        // whatever else the machine was doing. The control row below shows the size of that noise.
        return ta[0] to tb[0]
    }

    private inline fun time(block: () -> Unit): Double {
        val t0 = System.nanoTime()
        repeat(inner) { block() }
        return (System.nanoTime() - t0) / 1000.0 / inner
    }

    private fun row(
        sb: StringBuilder,
        nodes: Int,
        label: String,
        beforeBytes: Int,
        afterBytes: Int,
        beforeUs: Double,
        afterUs: Double,
    ) {
        sb
            .append("| $nodes | $label | $beforeBytes | $afterBytes | %.1f | %.1f | %+.1f%% |\n".format(beforeUs, afterUs, (afterUs - beforeUs) / beforeUs * 100.0))
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val previousParser = PreviousMorphoMlParser()
        val currentParser = MorphoMlParser()
        val sb = StringBuilder()
        sb.append("| nodes | document | bytes before | bytes after | us before | us after | change |\n")
        sb.append("|---|---|---|---|---|---|---|\n")
        for (cards in intArrayOf(2, 20, 100)) {
            val nodes = 1 + cards * 6
            for (withBindings in booleanArrayOf(true, false)) {
                val tree = sampleTree(cards, bindings = withBindings)
                val plain = MorphoMlWriter.write(tree, pretty = false, typed = false)
                val marked = MorphoMlWriter.write(tree, pretty = false)
                // Both documents must build the same tree in the current parser.
                assertEquals(currentParser.parse(plain), currentParser.parse(marked))
                val label = if (withBindings) "plain, bindings" else "plain, no bindings"
                // 1. Same plain document, previous parser against current one: the single-pass change.
                val (p1, c1) = timeBoth({ previousParser.parse(plain) }, { currentParser.parse(plain) })
                row(sb, nodes, label, plain.length, plain.length, p1, c1)
                // 2. Same parser, plain against marked: what stating type and destination buys.
                val (p2, c2) = timeBoth({ currentParser.parse(plain) }, { currentParser.parse(marked) })
                row(sb, nodes, if (withBindings) "plain vs marked" else "plain vs marked, no bindings", plain.length, marked.length, p2, c2)
                // 3. Control: the same parser against itself. Whatever this shows is the noise floor.
                val (p3, c3) = timeBoth({ currentParser.parse(plain) }, { currentParser.parse(plain) })
                row(sb, nodes, "control, same parser twice", plain.length, plain.length, p3, c3)
            }
        }
        // Text seen a second time: parse it again, or read the binary the cache kept for those bytes.
        val big = MorphoMlWriter.write(sampleTree(100), pretty = false).toByteArray()
        val parser = MorphoMlParser()
        LayoutBinaryCache.write(big, parser.parse(String(big, Charsets.UTF_8)))
        val (p4, c4) = timeBoth({ parser.parse(String(big, Charsets.UTF_8)) }, { LayoutBinaryCache.read(big) })
        row(sb, 601, "text parse vs cache hit (memory)", big.size, big.size, p4, c4)

        val text = sb.toString()
        println(text)
        File("build/parser-speedup.md").writeText(text)
    }
}
