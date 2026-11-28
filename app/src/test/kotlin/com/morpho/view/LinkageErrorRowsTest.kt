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

/** A row whose Android or Material method is missing in the installed version (a LinkageError) is skipped, logged once, and never crashes the inflate. */
@RunWith(RobolectricTestRunner::class)
class LinkageErrorRowsTest {
    class ProbeView(
        c: Context,
    ) : View(c)

    @Test fun aMissingMethodIsSkippedAndNotTriedAgain() {
        var calls = 0
        FamilyAttrs.register(
            listOf(
                row<ProbeView, Float>(Attr.S5_WEIGHT_SUM, { bp, id -> bp.floatOrNull(id) }, { null }, { _, _ ->
                    calls++
                    throw NoSuchMethodError("Material 99 removed this setter")
                }),
            ),
        )
        val bp = BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"View","attributes":{"weightSum":1}}}""".byteInputStream()))
        val ctx = RuntimeEnvironment.getApplication()
        FamilyAttrs.apply(ProbeView(ctx), bp)
        FamilyAttrs.apply(ProbeView(ctx), bp)
        FamilyAttrs.apply(ProbeView(ctx), bp)
        assertEquals(1, calls)
    }
}
