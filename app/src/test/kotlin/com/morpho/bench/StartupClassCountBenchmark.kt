package com.morpho.bench

import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * How many classes the adapter registry drags in at init, and how long init takes. Class loading is what a lazy
 * supplier lambda costs before any layout asks for a type, and it cannot be seen in an inflate timing. Opt-in:
 * MORPHO_STARTUP_CLASSES=1.
 */
@RunWith(RobolectricTestRunner::class)
class StartupClassCountBenchmark {
    @Test
    fun classesLoadedByInit() {
        assumeTrue(System.getenv("MORPHO_STARTUP_CLASSES") == "1")
        val ctx = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), android.R.style.Theme_Material_Light)
        val mx = java.lang.management.ManagementFactory.getClassLoadingMXBean()
        com.morpho.core.view.ViewFactoryRegistry.clear()
        val before = mx.loadedClassCount
        val t0 = System.nanoTime()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val us = (System.nanoTime() - t0) / 1000.0
        val after = mx.loadedClassCount
        println("STARTUP classes_loaded_by_registerAll=%d init_us=%.0f".format(after - before, us))
    }
}
