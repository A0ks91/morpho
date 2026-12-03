package com.morpho.view

import android.content.Context
import android.view.View
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.render.Attr
import com.morpho.view.adapter.FamilyAttrs
import com.morpho.view.adapter.floatOrNull
import com.morpho.view.adapter.row
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A family registered lazily is built only when a node carries one of its attrs, then applies as normal. */
@RunWith(RobolectricTestRunner::class)
class LazyAttrRowsTest {
    class LazyProbeView(
        c: Context,
    ) : View(c)

    private fun bp(json: String) = BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))

    @Test fun builtOnlyWhenANodeUsesItsAttr() {
        var built = 0
        var applied = 0
        FamilyAttrs.registerLazy(intArrayOf(Attr.S5_WEIGHT_SUM)) {
            built++
            listOf(row<LazyProbeView, Float>(Attr.S5_WEIGHT_SUM, { b, id -> b.floatOrNull(id) }, { null }, { _, _ -> applied++ }))
        }
        val ctx = RuntimeEnvironment.getApplication()
        FamilyAttrs.apply(LazyProbeView(ctx), bp("""{"version":1,"root":{"type":"View","attributes":{"alpha":1}}}"""))
        assertEquals("no rare attr, nothing built", 0, built)
        val used = bp("""{"version":1,"root":{"type":"View","attributes":{"weightSum":1}}}""")
        FamilyAttrs.apply(LazyProbeView(ctx), used)
        FamilyAttrs.apply(LazyProbeView(ctx), used)
        assertEquals(1, built)
        assertEquals(2, applied)
    }
}
