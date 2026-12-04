package com.morpho.view.adapter

import android.view.View
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The table applies each attribute once: the compiler fills the typed and sparse stores with the
 * same keys, and the packed store with a subset, so iterating all three fired rows two to three
 * times each. The apply path now reads the typed store, then only the sparse keys the typed store
 * does not hold, and never the packed store.
 */
@RunWith(RobolectricTestRunner::class)
class AttrTableApplyTest {
    private val ctx = RuntimeEnvironment.getApplication()

    private fun node(): ViewBlueprint =
        BlueprintCompiler().compile(
            LayoutNode(
                type = "TextView",
                id = "t",
                attributes = mapOf("text" to "x", "textSize" to "16sp", "maxLines" to 2),
            ),
        )

    @Test
    fun `each attribute fires its row exactly once`() {
        val bp = node()
        assertTrue(bp.typedAttrs != null)
        val calls = HashMap<Int, Int>()
        val table = arrayOfNulls<AttrRow>(AttrTable.SIZE)
        for (key in bp.attrKeys()) {
            table[key] = AttrRow { _, _ -> calls[key] = (calls[key] ?: 0) + 1 }
        }
        AttrTable.apply(table, View(ctx), bp)
        // Every distinct attribute key fired once, no key fired twice, none was skipped.
        assertEquals(bp.attrKeys().distinct().size, calls.size)
        assertTrue(calls.values.all { it == 1 })
    }

    @Test
    fun `an attribute added after the stores were built still applies`() {
        val bp = node()
        // setAttr writes the sparse store only, which is exactly the case the sparse scan covers.
        bp.setAttr(com.morpho.core.render.Attr.HINT, "added later")
        assertEquals(null, bp.typedAttrs?.getString(com.morpho.core.render.Attr.HINT))
        var fired = false
        val table = arrayOfNulls<AttrRow>(AttrTable.SIZE)
        table[com.morpho.core.render.Attr.HINT] = AttrRow { _, _ -> fired = true }
        AttrTable.apply(table, View(ctx), bp)
        assertTrue(fired)
    }

    @Test
    fun `legacy triple iteration against the typed-first path, same JVM`() {
        org.junit.Assume.assumeTrue(System.getenv("MORPHO_BENCH") == "1")
        val bp = node()
        val table = arrayOfNulls<AttrRow>(AttrTable.SIZE)
        var rowCalls = 0
        for (key in bp.attrKeys()) table[key] = AttrRow { _, _ -> rowCalls++ }
        val view = View(ctx)

        fun legacy() {
            bp.packedAttrs?.let { p ->
                for (i in 0 until p.size) {
                    val k = p.keyAt(i)
                    if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
                }
            }
            bp.typedAttrs?.let { t ->
                for (k in t.intKeys) if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
                for (k in t.floatKeys) if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
                for (k in t.boolKeys) if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
                for (k in t.stringKeys) if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
            }
            val sparse = bp.attrs
            for (i in 0 until sparse.size()) {
                val k = sparse.keyAt(i)
                if (k < AttrTable.SIZE) table[k]?.apply(view, bp)
            }
        }

        fun timed(block: () -> Unit): Double {
            val inner = 20000
            repeat(3) { repeat(inner / 10) { block() } }
            val rounds = DoubleArray(5)
            for (r in rounds.indices) {
                val t0 = System.nanoTime()
                repeat(inner) { block() }
                rounds[r] = (System.nanoTime() - t0) / 1000.0 / inner
            }
            rounds.sort()
            return rounds[rounds.size / 2]
        }

        rowCalls = 0
        legacy()
        val legacyCalls = rowCalls
        rowCalls = 0
        AttrTable.apply(table, view, bp)
        val newCalls = rowCalls
        val legacyUs = timed { legacy() }
        val newUs = timed { AttrTable.apply(table, view, bp) }
        println("MORPHO_ATTR_APPLY legacyRowCalls=$legacyCalls newRowCalls=$newCalls legacyUs=$legacyUs newUs=$newUs")
    }
}
