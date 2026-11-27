package com.morpho.core.inflate

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.api.Morpho
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LayoutSourcesTest {
    private val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    private val files = mapOf(
        "row" to """{"version":1,"root":{"type":"TextView","id":"inner","attributes":{"text":"from include"}}}""",
        "stubbed" to """{"version":1,"root":{"type":"TextView","id":"lazy","attributes":{"text":"lazy"}}}"""
    )

    @Before fun setUp() {
        Morpho.initialize(ctx)
        Morpho.clearCache()
        Morpho.setLayoutSource { name -> files[name]?.byteInputStream() }
    }
    @After fun tearDown() { Morpho.setLayoutSource(null); Morpho.clearCache() }

    private fun root(json: String): ViewGroup {
        val c = FrameLayout(ctx)
        Morpho.inflateSync(c, """{"version":1,"root":$json}""".byteInputStream()).getOrThrow()
        return c
    }

    @Test fun includeIsInflatedFromTheSource() {
        val c = root("""{"type":"LinearLayout","children":[{"type":"Include","attributes":{"layout":"@layout/row"}},{"type":"TextView","attributes":{"text":"after"}}]}""")
        val ll = c.getChildAt(0) as ViewGroup
        assertEquals(2, ll.childCount)
        assertEquals("from include", (ll.getChildAt(0) as TextView).text.toString())
    }

    @Test fun missingIncludeDoesNotBreakTheScreen() {
        val c = root("""{"type":"LinearLayout","children":[{"type":"Include","attributes":{"layout":"missing"}},{"type":"TextView","attributes":{"text":"still here"}}]}""")
        val ll = c.getChildAt(0) as ViewGroup
        assertEquals("still here", (ll.getChildAt(1) as TextView).text.toString())
    }

    @Test fun viewStubInflatesOnDemand() {
        val c = root("""{"type":"LinearLayout","children":[{"type":"ViewStub","id":"s","attributes":{"layout":"stubbed"}},{"type":"TextView"}]}""")
        val stub = (c.getChildAt(0) as ViewGroup).getChildAt(0) as ViewGroup
        assertEquals(View.GONE, stub.visibility); assertEquals(0, stub.childCount)
        val v = Morpho.inflateStub(stub).getOrThrow()
        assertEquals("lazy", (v as TextView).text.toString())
        assertEquals(View.VISIBLE, stub.visibility)
        assertTrue(Morpho.inflateStub(stub).getOrThrow() === v)
        assertTrue(Morpho.inflateStub(TextView(ctx)).isFailure)
    }

    @Test fun fragmentGivesATaggedSlot() {
        val c = root("""{"type":"LinearLayout","children":[{"type":"Fragment","id":"f","attributes":{"name":"com.app.Home"}},{"type":"TextView"}]}""")
        val slot = (c.getChildAt(0) as ViewGroup).getChildAt(0)
        assertNotNull(slot); assertEquals("morpho.fragment:com.app.Home", slot.tag)
    }
}
