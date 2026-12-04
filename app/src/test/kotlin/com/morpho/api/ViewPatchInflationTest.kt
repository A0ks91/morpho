package com.morpho.api

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.control.MorphoView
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
        com.morpho.core.inflate.LayoutBinaryCache.clear()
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

    @Test fun replaceCarriesOldAttributesOntoTheNewViewType() {
        // Button -> Text swap: the op says only the text; color and visibility carry over.
        val buttonJson =
            """{"version":1,"root":{"type":"LinearLayout","children":[""" +
                """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
                """{"type":"Button","id":"cta","attributes":{"text":"Old","textColor":"#FF0000","visibility":"gone"}},""" +
                """{"type":"TextView","id":"footer","attributes":{"text":"Old"}}]}}"""
        ViewPatches.register(
            "vp_carry",
            listOf(ViewOp.Replace("id:cta", com.morpho.core.parser.LayoutNode(type = "TextView", attributes = mapOf("text" to "New")))),
        )
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, buttonJson.byteInputStream(), "vp_carry").getOrThrow() as LinearLayout
        val swapped = root.getChildAt(1) as TextView
        assertEquals("New", swapped.text) // the op's own value wins
        assertEquals(0xFFFF0000.toInt(), swapped.currentTextColor) // carried from the old view
        assertEquals(View.GONE, swapped.visibility) // carried too
    }

    @Test fun replaceWithoutAnIdKeepsTheTargetFindable() {
        ViewPatches.register(
            "vp_keepid",
            listOf(ViewOp.Replace("id:middle", com.morpho.core.parser.LayoutNode(type = "Button", attributes = mapOf("text" to "Now")))),
        )
        val root = inflate(MorphoEngine(), "vp_keepid")
        // The idless replacement keeps the old view's id, so code can still find the view.
        val found = MorphoView.find(root, "middle")
        assertEquals("Now", (found as android.widget.Button).text)
    }

    @Test fun setOpNeverAppliesAttributesTheViewTypeDoesNotSupport() {
        // scaleType and progress belong to ImageView/ProgressBar; a TextView must ignore them.
        ViewPatches.register(
            "vp_unsupported",
            listOf(ViewOp.Set("id:title", attrs = mapOf("scaleType" to "centerCrop", "progress" to 7, "text" to "Still applied"))),
        )
        val root = inflate(MorphoEngine(), "vp_unsupported")
        val title = root.getChildAt(0) as TextView
        assertEquals("Still applied", title.text) // supported attrs in the same op still land
        assertEquals(3, root.childCount) // nothing broke
    }

    @Test fun carriedAttributesTheNewTypeDoesNotSupportAreNeverApplied() {
        // CheckBox -> ImageView: `checked` and `text` mean nothing on an ImageView; the universal
        // visibility attr still carries and applies.
        val checkJson =
            """{"version":1,"root":{"type":"LinearLayout","children":[""" +
                """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
                """{"type":"CheckBox","id":"box","attributes":{"checked":true,"text":"Old","visibility":"invisible"}},""" +
                """{"type":"TextView","id":"footer","attributes":{"text":"Old"}}]}}"""
        ViewPatches.register(
            "vp_carry_skip",
            listOf(ViewOp.Replace("id:box", com.morpho.core.parser.LayoutNode(type = "ImageView"))),
        )
        val root =
            MorphoEngine().inflateSync(FrameLayout(context), checkJson.byteInputStream(), "vp_carry_skip").getOrThrow() as LinearLayout
        val swapped = root.getChildAt(1) as android.widget.ImageView
        assertEquals(View.INVISIBLE, swapped.visibility) // carried, valid everywhere, applied
        assertEquals(3, root.childCount) // nothing broke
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

    /** The same tree with a top-level "name": the layout names itself for patches. */
    private val namedJson =
        """{"name":"doc-home","version":1,"root":{"type":"LinearLayout","children":[""" +
            """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
            """{"type":"TextView","id":"middle","attributes":{"text":"Mid"}},""" +
            """{"type":"TextView","id":"footer","attributes":{"text":"Old"}}]}}"""

    @Test fun documentNameGivesAKeylessInflationItsPatchIdentity() {
        // No cache key anywhere: the document's own "name" is the patch identity.
        ViewPatches.register("doc-home", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Named"))))
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, namedJson.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals("Named", (root.getChildAt(0) as TextView).text)
    }

    @Test fun cacheKeyWithoutAPatchFallsBackToTheDocumentName() {
        ViewPatches.register("doc-home", listOf(ViewOp.Remove("id:footer")))
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, namedJson.byteInputStream(), "unpatched-key").getOrThrow() as LinearLayout
        assertEquals(2, root.childCount)
    }

    @Test fun cacheKeyPatchIsPreferredOverTheDocumentNamePatch() {
        ViewPatches.register("doc-home", listOf(ViewOp.Remove("id:footer")))
        ViewPatches.register("chosen", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "ByKey"))))
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, namedJson.byteInputStream(), "chosen").getOrThrow() as LinearLayout
        assertEquals("ByKey", (root.getChildAt(0) as TextView).text)
        assertEquals(3, root.childCount) // the doc-name patch did not run
    }

    @Test fun documentNameSurvivesTheBinaryLayoutCache() {
        // The second inflate of the same bytes decodes the MRPH cache entry instead of parsing;
        // the name must ride along or the patch would silently miss.
        ViewPatches.register("doc-home", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Cached"))))
        val first = MorphoEngine().inflateSync(FrameLayout(context), namedJson.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals("Cached", (first.getChildAt(0) as TextView).text)
        val second = MorphoEngine().inflateSync(FrameLayout(context), namedJson.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals("Cached", (second.getChildAt(0) as TextView).text)
    }

    @Test fun setOpChangesVisibilityAndLayoutParamsOnRealViews() {
        ViewPatches.register(
            "vp-attrs",
            listOf(ViewOp.Set("id:middle", attrs = mapOf("visibility" to "gone"), layoutParams = mapOf("height" to "match_parent"))),
        )
        val root = inflate(MorphoEngine(), "vp-attrs")
        val middle = root.getChildAt(1)
        assertEquals(View.GONE, middle.visibility)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, middle.layoutParams.height)
        assertEquals("Hello", (root.getChildAt(0) as TextView).text) // siblings untouched
    }

    @Test fun replaceInheritsTheReplacedViewsLayoutParamsOnRealViews() {
        val lpJson =
            """{"version":1,"root":{"type":"LinearLayout","children":[""" +
                """{"type":"TextView","id":"title","attributes":{"text":"Hello"}},""" +
                """{"type":"TextView","id":"middle","attributes":{"text":"Mid"},"layoutParams":{"height":"match_parent"}},""" +
                """{"type":"TextView","id":"footer","attributes":{"text":"Old"}}]}}"""
        ViewPatches.register(
            "vp-lp",
            listOf(
                ViewOp.Replace(
                    "id:middle",
                    com.morpho.core.parser.LayoutNode(type = "Button", id = "middle", attributes = mapOf("text" to "Swapped")),
                ),
            ),
        )
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, lpJson.byteInputStream(), "vp-lp").getOrThrow() as LinearLayout
        val swapped = root.getChildAt(1) as android.widget.Button
        assertEquals("Swapped", swapped.text)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, swapped.layoutParams.height)
    }

    @Test fun nullCacheKeyInflationIsUnaffected() {
        ViewPatches.register("vp8", listOf(ViewOp.Remove("id:footer")))
        val container = FrameLayout(context)
        val root = MorphoEngine().inflateSync(container, json.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals(3, root.childCount)
    }


    // The MorphoML @name directive and the imported-XML morpho:name attribute are the same patch
    // identity as the JSON document "name", so they must reach real views exactly the same way.

    private val namedMorphoMl =
        "@name doc-mml\n" +
            "Column {\n" +
            "  Text(\"Hello\", id=title)\n" +
            "  Text(\"Mid\", id=middle)\n" +
            "  Text(\"Old\", id=footer)\n" +
            "}\n"

    private val namedXml =
        """<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
          |    xmlns:morpho="http://schemas.android.com/apk/morpho"
          |    morpho:name="doc-xml"
          |    android:orientation="vertical"
          |    android:layout_width="match_parent"
          |    android:layout_height="match_parent">
          |  <TextView android:id="@+id/title" android:text="Hello" />
          |  <TextView android:id="@+id/middle" android:text="Mid" />
          |  <TextView android:id="@+id/footer" android:text="Old" />
          |</LinearLayout>""".trimMargin()

    @Test fun morphoMlDocumentNameGivesAKeylessInflationItsPatchIdentity() {
        ViewPatches.register("doc-mml", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "Named"))))
        val root = MorphoEngine().inflateSync(FrameLayout(context), namedMorphoMl.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals("Named", (root.getChildAt(0) as TextView).text)
        assertEquals("Old", (root.getChildAt(2) as TextView).text)
    }

    @Test fun morphoMlDocumentNameSurvivesTheBinaryLayoutCache() {
        // The second inflate decodes the MRPH cache entry; the name must ride along (binary v4).
        ViewPatches.register("doc-mml", listOf(ViewOp.Remove("id:footer")))
        val first = MorphoEngine().inflateSync(FrameLayout(context), namedMorphoMl.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals(2, first.childCount)
        val second = MorphoEngine().inflateSync(FrameLayout(context), namedMorphoMl.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals(2, second.childCount)
    }

    @Test fun xmlDocumentNameGivesAnImportedLayoutItsPatchIdentity() {
        ViewPatches.register("doc-xml", listOf(ViewOp.Set("id:title", attrs = mapOf("text" to "FromXml"))))
        val root = MorphoEngine().inflateSync(FrameLayout(context), namedXml.byteInputStream(), null).getOrThrow() as LinearLayout
        assertEquals("FromXml", (root.getChildAt(0) as TextView).text)
        assertEquals(3, root.childCount)
    }

    @Test fun xmlDocumentNamePatchAppliesAlongsideACacheKey() {
        // An arbitrary cache key with no patch of its own falls back to the XML document name.
        ViewPatches.register("doc-xml", listOf(ViewOp.Remove("id:footer")))
        val root = MorphoEngine().inflateSync(FrameLayout(context), namedXml.byteInputStream(), "screen:home").getOrThrow() as LinearLayout
        assertEquals(2, root.childCount)
    }
}
