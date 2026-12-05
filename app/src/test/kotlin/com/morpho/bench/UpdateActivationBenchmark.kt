package com.morpho.bench

import com.morpho.runtime.ModuleClassLoaderFactory
import com.morpho.runtime.ModuleManager
import com.morpho.runtime.MorphoUpdate
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.security.MessageDigest

/**
 * Times the three steps of the update path separately, on the JVM.
 *
 * These are not device numbers and they are not a first-frame measurement. The loader factory here
 * returns the parent loader, so the module is never opened from a dex: what this measures is Morpho's
 * own work around it (the state file read and write, the staging file write, the module apply call),
 * and nothing about ART, dexopt or class loading on a phone.
 */
@RunWith(RobolectricTestRunner::class)
class UpdateActivationBenchmark {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun sha(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun median(times: List<Long>): Long = times.sorted()[times.size / 2]

    private fun time(iterations: Int, block: () -> Unit): List<Long> =
        (0 until iterations).map {
            val t0 = System.nanoTime()
            block()
            (System.nanoTime() - t0) / 1000
        }

    @Test fun updatePathSteps() {
        assumeTrue(System.getenv("MORPHO_UPDATE_BENCH") == "1")
        val body = "payload".toByteArray()
        val hash = sha("payload")
        val entry = "com.morpho.runtime.GreeterModuleEn"
        MorphoUpdate.configure(
            MorphoUpdate.Config(
                endpoint = "https://example.invalid/manifest.json",
                allowUnsigned = true,
                allowedEntryPackages = listOf("com.morpho"),
                manager = ModuleManager(ModuleClassLoaderFactory { _, _, parent -> parent }),
                loaderFactory = ModuleClassLoaderFactory { _, _, parent -> parent },
                fetch = { _, _, _ -> throw java.io.IOException("no network in a benchmark") },
            ),
        )
        // Warm up both the state file and the JIT.
        repeat(5) {
            MorphoUpdate.stage(ctx, "bench", body, it + 1, entry, hash)
            MorphoUpdate.activateStaged(ctx)
            MorphoUpdate.resetActivationForTests()
        }
        var version = 100
        val stage = time(20) { MorphoUpdate.stage(ctx, "bench", body, version++, entry, hash) }
        val activate = time(20) {
            MorphoUpdate.activateStaged(ctx)
            MorphoUpdate.resetActivationForTests()
        }
        val out = StringBuilder()
        out.append("# Update path steps (JVM, Robolectric, not device numbers)\n\n")
        out.append("| step | median us | min | max |\n|---|---|---|---|\n")
        out.append("| stage: state read, file write, state write | ${median(stage)} | ${stage.min()} | ${stage.max()} |\n")
        out.append("| activateStaged: state read, module apply, state write | ${median(activate)} | ${activate.min()} | ${activate.max()} |\n")
        println(out)
        File("build/update-benchmark.md").writeText(out.toString())
    }
}
