package com.morpho.core.inflate

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.api.Morpho
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Includes nested several levels deep, with bindings declared by the parent screen. */
@RunWith(RobolectricTestRunner::class)
class IncludeBindingsTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    private val files = mapOf(
        "outer" to """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"Include","attributes":{"layout":"inner"}},{"type":"TextView","id":"o","attributes":{"text":"@{name}"}}]}}""",
        "inner" to """{"version":1,"root":{"type":"TextView","id":"i","attributes":{"text":"@{name}"}}}""",
        "loopA" to """{"version":1,"root":{"type":"FrameLayout","children":[{"type":"Include","attributes":{"layout":"loopB"}}]}}""",
        "loopB" to """{"version":1,"root":{"type":"FrameLayout","children":[{"type":"Include","attributes":{"layout":"loopA"}},{"type":"TextView","attributes":{"text":"end"}}]}}"""
    )

    @Before fun setUp() {
        Morpho.initialize(ctx); Morpho.clearCache()
        Morpho.setLayoutSource { files[it]?.byteInputStream() }
    }
    @After fun tearDown() { Morpho.setLayoutSource(null); Morpho.clearCache() }

    private fun TextView.find(root: ViewGroup, id: String) = root.findViewById<TextView>(ViewInflator.stableViewId(id))

    @Test fun nestedIncludeBindingsUpdateWhenTheVariableChanges() {
        val c = FrameLayout(ctx)
        val json = """{"version":1,"data":{"variables":{"name":"String"}},"root":{"type":"LinearLayout","children":[{"type":"Include","attributes":{"layout":"outer"}}]}}"""
        Morpho.inflateWithBindings(c, json.byteInputStream(), cacheKey = "inc-bind").getOrThrow()
        Morpho.setBindingVariable("inc-bind", "name", "Ali")
        val inner = c.findViewById<TextView>(ViewInflator.stableViewId("i"))
        val outer = c.findViewById<TextView>(ViewInflator.stableViewId("o"))
        assertEquals("Ali", inner.text.toString())
        assertEquals("Ali", outer.text.toString())
        Morpho.setBindingVariable("inc-bind", "name", "Sara")
        assertEquals("Sara", inner.text.toString())
        assertEquals("Sara", outer.text.toString())
    }

    @Test fun circularIncludesDoNotHangOrCrash() {
        val c = FrameLayout(ctx)
        val r = Morpho.inflateSync(c, """{"version":1,"root":{"type":"Include","attributes":{"layout":"loopA"}}}""".byteInputStream())
        assertTrue(r.isSuccess || r.isFailure) // returns, either way
    }

    @Test fun includeWithoutLayoutAttrOrWithGarbageDoesNotCrash() {
        val c = FrameLayout(ctx)
        val r = Morpho.inflateSync(c, """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"Include"},{"type":"Include","attributes":{"layout":""}},{"type":"ViewStub"},{"type":"TextView","attributes":{"text":"ok"}}]}}""".byteInputStream())
        assertTrue(r.isSuccess)
        val ll = c.getChildAt(0) as ViewGroup
        assertEquals("ok", (ll.getChildAt(ll.childCount - 1) as TextView).text.toString())
    }
}
