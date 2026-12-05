package com.morpho.bench

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Where the parser's time goes: one document is parsed in a loop on a worker thread while this thread samples its
 * stack, and the innermost frame of each sample is tallied. A flat profile, which total parse timing cannot say.
 * Opt-in: MORPHO_BENCH=1. Prints MORPHO_PARSER_* lines, hottest first.
 */
@RunWith(RobolectricTestRunner::class)
class ParserProfileBenchmark {
    private fun profile(label: String, parse: () -> Any) {
        val sink = AtomicLong()
        val stop = AtomicBoolean(false)
        val counts = ConcurrentHashMap<String, Int>()
        val worker =
            Thread {
                while (!stop.get()) sink.addAndGet(System.identityHashCode(parse()).toLong())
            }
        worker.isDaemon = true
        worker.start()
        Thread.sleep(2_000)
        val samples = 3_000
        repeat(samples) {
            val st = worker.stackTrace
            val frame = st.firstOrNull()
            if (frame != null) counts.merge(frame.className.substringAfterLast('.') + "." + frame.methodName + ":" + frame.lineNumber, 1, Int::plus)
            Thread.sleep(1)
        }
        stop.set(true)
        worker.join(2_000)
        val total = counts.values.sum().coerceAtLeast(1)
        println("MORPHO_PARSER $label samples=$total of $samples")
        for (e in counts.entries.sortedByDescending { it.value }.take(24)) {
            println("MORPHO_PARSER %5.1f%% %s".format(100.0 * e.value / total, e.key))
        }
        if (sink.get() == 42L) println("sink")
    }

    @Test
    fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val json = jsonOf(sampleTree(100)).toByteArray()
        val binary = MorphoBinary.encode(sampleTree(100))
        val parser = MoshiStreamingParser()
        profile("json") { parser.parse(json.inputStream()) }
        profile("binary") { MorphoBinary.decode(binary) }
    }
}
