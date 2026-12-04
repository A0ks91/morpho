package com.morpho.api

import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.api.Morpho
import com.morpho.api.MorphoBindingValues
import com.morpho.core.render.Attr
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * A screen restored after its bindings ran shows what they left on the views, not the values the
 * layout shipped with.
 */
@RunWith(RobolectricTestRunner::class)
class BindingValueReplayTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private val layout =
        """{"version":1,"root":{"type":"TextView","id":"title","attributes":{"text":"from the layout"}}}"""

    @Before
    fun setUp() {
        Morpho.initialize(ctx)
        Morpho.clearCache()
        MorphoBindingValues.clear()
    }

    @After
    fun tearDown() {
        MorphoBindingValues.clear()
        Morpho.clearCache()
    }

    private fun inflate(key: String): TextView {
        val container = FrameLayout(ctx)
        Morpho.inflateSync(container, layout.byteInputStream(), key).getOrThrow()
        val root = container.getChildAt(0)
        assertNotNull(root)
        return root as TextView
    }

    @Test
    fun `a remembered value replaces what the layout carried`() {
        MorphoBindingValues.record("screen", Attr.TEXT, "set by a binding")
        assertEquals("set by a binding", inflate("screen").text.toString())
    }

    @Test
    fun `without a remembered value the layout wins`() {
        assertEquals("from the layout", inflate("screen").text.toString())
    }

    @Test
    fun `a remembered value for a screen with no record does not leak into another`() {
        MorphoBindingValues.record("screen-a", Attr.TEXT, "belongs to a")
        assertEquals("from the layout", inflate("screen-b").text.toString())
    }

    @Test
    fun `an id the layout does not carry is ignored`() {
        // 999999 is not an attribute this layout declares; nothing may be invented for it.
        MorphoBindingValues.record("screen", 999999, "never applied")
        assertEquals("from the layout", inflate("screen").text.toString())
    }

    @Test
    fun `a remembered number reaches the getters that read the packed store first`() {
        // alpha packs into the packed store, which the numeric getters answer from before the
        // others; a replay that skipped it would be invisible there.
        val withAlpha =
            """{"version":1,"root":{"type":"TextView","id":"title","attributes":{"text":"x","alpha":0.9}}}"""
        MorphoBindingValues.record("screen", Attr.ALPHA, 0.25f)
        val container = FrameLayout(ctx)
        Morpho.inflateSync(container, withAlpha.byteInputStream(), "screen").getOrThrow()
        assertEquals(0.25f, (container.getChildAt(0) as TextView).alpha)
    }
}
