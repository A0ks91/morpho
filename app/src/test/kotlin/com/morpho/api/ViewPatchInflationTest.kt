package com.morpho.api

import android.content.Context
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.inflate.ViewPatches
import com.morpho.core.patch.ViewOp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Registered view patches change what inflation produces (XML view path), keyed by cache key. */
@RunWith(RobolectricTestRunner::class)
class ViewPatchInflationTest {

    private lateinit var context: Context

    // Three children: removing one leaves two, so the root never collapses into its single child.
    private val json =
        """{"version":1,"root":{"type":"LinearLayout","children":[""" +
            """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
            """{"type":"TextView","id":"middle","attributes":{"text":"Mid"}},""" +
            """{"type":"TextView","id":"footer","attributes":{"text":"Old"}}]}}"""

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        Morpho.initialize(context)
        ViewPatches.clear()
    }

    @After fun tearDown() {
        ViewPatches.clear()
        MorphoEngine().clearCache()
    }

    private fun inflate(
        engine: MorphoEngine,
        key: String,
    ): LinearLayout {
        val container = FrameLayout(context)
        val result = engine.inflateSync(container, json.byteInputStream(), key)
        return result.getOrThrow() as LinearLayout
    }

    @Test fun setOpChangesAnExistingViewAttribute() {
        ViewPatches.register("vp1", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Patched"))))
        val root = inflate(MorphoEngine(), "vp1")
        assertEquals("Patched", (root.getChildAt(0) as TextView).text)
        assertEquals("Old", (root.getChildAt(2) as TextView).text)
    }

    @Test fun removeOpDropsAnExistingView() {
        ViewPatches.register("vp2", listOf(ViewOp.Remove("id:footer")))
        val root = inflate(MorphoEngine(), "vp2")
        assertEquals(2, root.childCount)
        assertEquals("Hello", (root.getChildAt(0) as TextView).text)
        assertEquals("Mid", (root.getChildAt(1) as TextView).text)
    }

    @Test fun replaceOpSwapsTheViewType() {
        ViewPatches.register(
            "vp3",
            listOf(
                ViewOp.Replace(
                    "id:title",
                    com.morpho.core.parser.LayoutNode(type = "Button", id = "title", attributes = mapOf("text" to "Now a button")),
                ),
            ),
        )
        val root = inflate(MorphoEngine(), "vp3")
        assertEquals("Now a button", (root.getChildAt(0) as android.widget.Button).text)
    }

    @Test fun patchRegisteredAfterACachedInflateWinsOverTheCache() {
        val engine = MorphoEngine()
        assertEquals("Hello", (inflate(engine, "vp4").getChildAt(0) as TextView).text)
        ViewPatches.register("vp4", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Updated"))))
        assertEquals("Updated", (inflate(engine, "vp4").getChildAt(0) as TextView).text)
    }

    @Test fun unregisteringReturnsToTheOriginalLayout() {
        val engine = MorphoEngine()
        ViewPatches.register("vp5", listOf(ViewOp.Remove("id:footer")))
        assertEquals(2, inflate(engine, "vp5").childCount)
        ViewPatches.unregister("vp5")
        assertEquals(3, inflate(engine, "vp5").childCount)
    }

    @Test fun patchKeyedToAnotherLayoutDoesNotLeak() {
        ViewPatches.register("someone-else", listOf(ViewOp.Remove("id:footer")))
        assertEquals(3, inflate(MorphoEngine(), "vp6").childCount)
    }

    @Test fun missingTargetStillRendersTheRest() {
        ViewPatches.register(
            "vp7",
            listOf(
                ViewOp.Remove("id:ghost"),
                ViewOp.Set("id:title", attrs = mapOf("text" to "Still works")),
            ),
        )
        val root = inflate(MorphoEngine(), "vp7")
        assertEquals("Still works", (root.getChildAt(0) as TextView).text)
        assertEquals(3, root.childCount)
    }

    @Test fun nullCacheKeyInflationIsUnaffected() {
        ViewPatches.register("vp8", listOf(ViewOp.Remove("id:footer")))
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, json.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals(3, root.childCount)
    }
}
