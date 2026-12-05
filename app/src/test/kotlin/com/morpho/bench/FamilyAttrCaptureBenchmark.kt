package com.morpho.bench

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.FamilyAttrs
import com.morpho.view.adapter.int
import com.morpho.view.adapter.row
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * What recording a row's original costs, in the only place it runs: the first time a row is applied to a view.
 * Eight rows on one test view, applied cold (the row records the value it replaces) and warm (the record is already
 * there, so only the set runs). The difference is the capture. Opt-in: MORPHO_BENCH=1.
 */
@RunWith(RobolectricTestRunner::class)
class FamilyAttrCaptureBenchmark {
    private val warmup = 200
    private val rounds = 31

    /** A plain view with eight int properties, one per row. */
    class ProbeView(
        context: Context,
    ) : View(context) {
        var p0 = 0
        var p1 = 0
        var p2 = 0
        var p3 = 0
        var p4 = 0
        var p5 = 0
        var p6 = 0
        var p7 = 0
    }

    private val ctx: Context =
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    private val names = (0 until 8).map { "benchAttr$it" }

    private fun blueprint(count: Int = 8): ViewBlueprint =
        BlueprintCompiler().compile(
            LayoutNode(
                type = "ProbeView",
                id = "probe",
                attributes = names.take(count).withIndex().associate { (i, n) -> n to (i + 1) },
            ),
        )

    private inline fun median(block: () -> Long): Long {
        repeat(warmup) { block() }
        val t = LongArray(rounds) { block() }
        t.sort()
        return t[rounds / 2]
    }

    @Test fun run() {
        assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        // The rows need ids, and an id now comes from the build: seed the names the way generated
        // code does rather than inventing them at runtime.
        names.forEachIndexed { i, n -> com.morpho.core.render.attrs.CustomAttributes.seed(n, 2100 + i) }
        val rows =
            listOf(
                row<ProbeView, Int>(Attr.fromString(names[0]), int, { it.p0 }, { v, x -> v.p0 = x }),
                row<ProbeView, Int>(Attr.fromString(names[1]), int, { it.p1 }, { v, x -> v.p1 = x }),
                row<ProbeView, Int>(Attr.fromString(names[2]), int, { it.p2 }, { v, x -> v.p2 = x }),
                row<ProbeView, Int>(Attr.fromString(names[3]), int, { it.p3 }, { v, x -> v.p3 = x }),
                row<ProbeView, Int>(Attr.fromString(names[4]), int, { it.p4 }, { v, x -> v.p4 = x }),
                row<ProbeView, Int>(Attr.fromString(names[5]), int, { it.p5 }, { v, x -> v.p5 = x }),
                row<ProbeView, Int>(Attr.fromString(names[6]), int, { it.p6 }, { v, x -> v.p6 = x }),
                row<ProbeView, Int>(Attr.fromString(names[7]), int, { it.p7 }, { v, x -> v.p7 = x }),
            )
        FamilyAttrs.register(rows)
        val bp = blueprint()

        val v = ProbeView(ctx)
        val filled = HashMap<Int, Any?>()
        // Warm the rows first, then record what each row replaces once (cold) and set only (warm) into a filled map.
        for (r in rows) r.applyTo(v, bp, filled)
        val cold =
            median {
                val originals = HashMap<Int, Any?>()
                val t0 = System.nanoTime()
                for (r in rows) r.applyTo(v, bp, originals)
                System.nanoTime() - t0
            }
        val warm =
            median {
                val t0 = System.nanoTime()
                for (r in rows) r.applyTo(v, bp, filled)
                System.nanoTime() - t0
            }
        assertEquals(8, filled.size)
        println("MORPHO_CAPTURE_APPLY_COLD_NS=$cold")
        println("MORPHO_CAPTURE_APPLY_WARM_NS=$warm")
        println("MORPHO_CAPTURE_PER_ROW_NS=${(cold - warm) / 8}")
        println("MORPHO_CAPTURE_ROWS=8")
    }
}
