package com.morpho.core.parser

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ScratchBenchTest {

    private val allocBean = ManagementFactory.getThreadMXBean() as ThreadMXBean

    private fun allocPerOp(ops: Int, f: () -> Unit): Long {
        System.gc(); System.gc()
        val bean = allocBean
        var total = 0L
        repeat(5) {
            val before = bean.currentThreadAllocatedBytes
            repeat(ops) { f() }
            total = bean.currentThreadAllocatedBytes - before
        }
        return total / ops
    }

    @Test fun bench() {
        val json = File("../sample/src/main/assets/layouts/sample_login.json").readText()
        repeat(3000) { JsonLayoutScanner(json).parseDocument() }
        val B = 5; val R = 10000
        val parse = LongArray(B); val compile = LongArray(B); val compileWB = LongArray(B)
        val compiler = BlueprintCompiler()
        var root: LayoutNode? = null
        for (b in 0 until B) {
            var t0 = System.nanoTime()
            repeat(R) { root = JsonLayoutScanner(json).parseDocument() }
            parse[b] = (System.nanoTime() - t0) / R
            t0 = System.nanoTime()
            repeat(R) { compiler.compile(root!!) }
            compile[b] = (System.nanoTime() - t0) / R
            t0 = System.nanoTime()
            repeat(R) { compiler.compileWithBindings(root!!) }
            compileWB[b] = (System.nanoTime() - t0) / R
        }
        fun stat(a: LongArray) = "min=${a.min()} med=${a.sorted()[B/2]}"
        println("BENCH parse ${stat(parse)} | compile ${stat(compile)} | compileWithBindings ${stat(compileWB)} (ns)")
        val r = JsonLayoutScanner(json).parseDocument()
        println("ALLOC parse=${allocPerOp(2000) { JsonLayoutScanner(json).parseDocument() }} compile=${allocPerOp(2000) { compiler.compile(r) }} compileWB=${allocPerOp(2000) { compiler.compileWithBindings(r) }} (bytes/op)")
    }
}
