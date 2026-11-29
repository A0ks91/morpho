package com.morpho.bench

import android.view.ContextThemeWrapper
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Inflate then release views that take attributes a reset used to be unable to undo, against a control with none.
 * Opt-in: MORPHO_BENCH=1. Writes app/build/pool-reuse-benchmark.md (milliseconds per 100 inflate+release cycles, minimum of rounds).
 */
@RunWith(RobolectricTestRunner::class)
class PoolReuseBenchmark {
    @Test fun poolReuse() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        BuiltinAdapters.registerAll(ctx)
        val style = "@style/TextAppearance.Material3.BodyLarge"
        val rows =
            listOf(
                "control TextView" to LayoutNode(type = "TextView", attributes = mapOf("text" to "x")),
                "TabLayout tabPadding" to LayoutNode(type = "TabLayout", attributes = mapOf("tabPadding" to 8)),
                "FAB maxImageSize" to LayoutNode(type = "FloatingActionButton", attributes = mapOf("maxImageSize" to 30)),
                "Toolbar titleTextAppearance" to LayoutNode(type = "MaterialToolbar", attributes = mapOf("titleTextAppearance" to style)),
                "TextInputLayout counterTextAppearance" to LayoutNode(type = "TextInputLayout", attributes = mapOf("counterTextAppearance" to style)),
                "TextInputLayout hintTextAppearance" to LayoutNode(type = "TextInputLayout", attributes = mapOf("hintTextAppearance" to style)),
                "TextInputLayout errorTextAppearance" to LayoutNode(type = "TextInputLayout", attributes = mapOf("errorTextAppearance" to style)),
                "CollapsingToolbarLayout expandedTitleTextAppearance" to LayoutNode(type = "CollapsingToolbarLayout", attributes = mapOf("expandedTitleTextAppearance" to style)),
                "NavigationView itemTextAppearance" to LayoutNode(type = "NavigationView", attributes = mapOf("itemTextAppearance" to style)),
                "BottomNavigationView labelFontScalingEnabled" to LayoutNode(type = "BottomNavigationView", attributes = mapOf("labelFontScalingEnabled" to false)),
                "Spinner prompt" to LayoutNode(type = "Spinner", attributes = mapOf("prompt" to "Pick")),
            )
        val compiled = rows.map { (n, node) -> Triple(n, node.type, BlueprintCompiler().compile(node)) }
        val inflator = ViewInflator(ctx)
        val best = HashMap<String, Double>()
        repeat(9) { round ->
            for ((name, type, bp) in compiled) {
                ViewPool.reset()
                ViewPool.release(type, inflator.inflate(bp))
                val t0 = System.nanoTime()
                repeat(200) { ViewPool.release(type, inflator.inflate(bp)) }
                val ms = (System.nanoTime() - t0) / 1e6
                if (round > 0) best[name] = minOf(best[name] ?: Double.MAX_VALUE, ms)
            }
        }
        val out = StringBuilder("| row | ms per 200 cycles |\n|---|---|\n")
        for ((n, _, _) in compiled) out.append("| $n | ${"%.1f".format(best[n])} |\n")
        java.io.File("build/pool-reuse-benchmark.md").writeText(out.toString())
        println(out)
    }
}
