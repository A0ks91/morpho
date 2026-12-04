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

    /** Records setter order; Robolectric's ProgressBar drops the values themselves. */
    private class RecordingBar(
        ctx: android.content.Context,
    ) : android.widget.ProgressBar(ctx) {
        val calls = ArrayList<String>()

        override fun setMax(max: Int) {
            // ProgressBar's constructor calls setMax before this subclass's fields exist.
            @Suppress("SENSELESS_COMPARISON")
            if (calls != null) calls.add("max=" + max)
            super.setMax(max)
        }

        override fun setProgress(progress: Int) {
            @Suppress("SENSELESS_COMPARISON")
            if (calls != null) calls.add("progress=" + progress)
            super.setProgress(progress)
        }
    }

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
    fun `progress above the default max is not clamped`() {
        // Progress clamps to max, so the progress row must apply max first regardless of row order.
        val bp =
            BlueprintCompiler().compile(
                LayoutNode(
                    type = "ProgressBar",
                    id = "p",
                    attributes = mapOf("progressMax" to 200, "progress" to 150),
                ),
            )
        // Robolectric's ProgressBar does not store progress, so the order the row calls the
        // setters in is what the test can observe: max must land before progress, whichever row fires.
        val bar = RecordingBar(ctx)
        ProgressBarAdapter().applyAttributes(bar, bp)
        val maxCall = bar.calls.indexOf("max=200")
        val progressCall = bar.calls.indexOf("progress=150")
        assertTrue(maxCall >= 0 && progressCall >= 0)
        assertTrue(maxCall < progressCall)
    }

    @Test
    fun `lines and its bounds apply as one group`() {
        // lines=3, maxLines=1, minLines=2 must end at min=2 max=1 regardless of row order:
        // setLines after maxLines would clobber it back to 3.
        val bp =
            BlueprintCompiler().compile(
                LayoutNode(
                    type = "TextView",
                    id = "t2",
                    attributes = mapOf("maxLines" to 1, "minLines" to 2, "lines" to 3),
                ),
            )
        val view = android.widget.TextView(ctx)
        TextViewAdapter().applyAttributes(view, bp)
        assertEquals(2, view.minLines)
        assertEquals(1, view.maxLines)

        val linesOnly =
            BlueprintCompiler().compile(
                LayoutNode(
                    type = "TextView",
                    id = "t3",
                    attributes = mapOf("lines" to 3),
                ),
            )
        val v2 = android.widget.TextView(ctx)
        TextViewAdapter().applyAttributes(v2, linesOnly)
        assertEquals(3, v2.minLines)
        assertEquals(3, v2.maxLines)
    }

    @Test
    fun `gradient angle is not misread after an invalid color`() {
        // A color literal that fails to parse must not shift the angle off the end of the list.
        assertEquals(null, ShapeApplier.parseGradient("linear(#fff, bogus, #000, 45)"))
        val ok = ShapeApplier.parseGradient("linear(#FF0000, #00FF00, 90)")
        assertEquals(2, ok?.first?.size)
        assertEquals(90f, ok?.second)
    }

    @Test
    fun `attribute count is the distinct count, not the packed subset`() {
        // textSize "16sp" and text pack differently: the string "x" cannot pack, so packed holds fewer keys.
        val bp = node()
        assertEquals(bp.attrKeys().size, bp.getAttrCount())
        assertEquals(3, bp.getAttrCount())
    }

    @Test
    fun `attrKeys returns each key once`() {
        val bp = node()
        val keys = bp.attrKeys()
        assertEquals(keys.distinct().size, keys.size)
        // Overriding a compiled key adds nothing; a genuinely new key adds exactly one.
        bp.setAttr(com.morpho.core.render.Attr.TEXT_SIZE, 99)
        val after = bp.attrKeys()
        assertEquals(after.distinct().size, after.size)
        assertEquals(keys.size, after.size)
        bp.setAttr(com.morpho.core.render.Attr.HINT, "new key")
        val grown = bp.attrKeys()
        assertEquals(grown.distinct().size, grown.size)
        assertEquals(keys.size + 1, grown.size)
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
