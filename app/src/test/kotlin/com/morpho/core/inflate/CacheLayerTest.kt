package com.morpho.core.inflate

import android.content.Context
import android.view.View
import android.widget.TextView
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.pool.ViewPool
import com.morpho.core.render.Attr
import com.morpho.core.view.BuiltinAdapters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Per-view opt-in for the RenderNode fast path: the developer marks a static
 * view with cacheLayer="true" (XML, JSON, MorphoML or binary - all land in the
 * same attribute store) and only that view gets a hardware layer. Unmarked
 * views are never touched; the global switch disables the feature entirely.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CacheLayerTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
        RenderNodeFastPath.setEnabled(true)
    }

    @After fun tearDown() {
        RenderNodeFastPath.setEnabled(true)
    }

    private fun bp(json: String) =
        BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))

    private fun inflateMarked(marked: Boolean): View {
        val attr = if (marked) ""","cacheLayer":true""" else ""
        return ViewInflator(context).inflate(
            bp("""{"version":1,"root":{"type":"TextView","attributes":{"text":"a"$attr}}}""")
        )
    }

    @Test fun cacheLayerAttrIsRegistered() {
        assertEquals(Attr.CACHE_LAYER, Attr.fromString("cacheLayer"))
    }

    @Test fun markedViewGetsHardwareLayer() {
        assertEquals(View.LAYER_TYPE_HARDWARE, inflateMarked(true).layerType)
    }

    @Test fun unmarkedViewKeepsDefaultLayer() {
        assertEquals(View.LAYER_TYPE_NONE, inflateMarked(false).layerType)
    }

    @Test fun globalSwitchOffDisablesFastPath() {
        RenderNodeFastPath.setEnabled(false)
        assertEquals(View.LAYER_TYPE_NONE, inflateMarked(true).layerType)
    }

    @Test fun recycleClearsHardwareLayer() {
        val view = inflateMarked(true) as TextView
        assertEquals(View.LAYER_TYPE_HARDWARE, view.layerType)
        ViewPool.release("TextView", view)

        val again = ViewPool.acquire(context, "TextView")
        assertSame(view, again)
        assertEquals(View.LAYER_TYPE_NONE, again.layerType)
    }
}
