package com.morpho.api

import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoBinary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class BinaryInputTest {
    private val node = LayoutNode(type = "TextView", attributes = mapOf("text" to "from binary"))

    @Test fun parseBlueprintAcceptsMrphBytes() {
        val bp = Morpho.parseBlueprint(MorphoBinary.encode(node)).getOrThrow()
        assertEquals("TextView", bp.type)
    }

    @Test fun inflateSyncAcceptsMrphBytes() {
        val ctx = RuntimeEnvironment.getApplication()
        Morpho.initialize(ctx)
        val container = FrameLayout(ctx)
        val view = Morpho.inflateSync(container, MorphoBinary.encode(node)).getOrThrow()
        assertTrue(view is TextView)
        assertEquals("from binary", (view as TextView).text.toString())
    }

    @Test fun jsonBytesStillWork() {
        val bp = Morpho.parseBlueprint("""{"version":1,"root":{"type":"TextView"}}""".toByteArray()).getOrThrow()
        assertEquals("TextView", bp.type)
    }
}
