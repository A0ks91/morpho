package com.morpho.tooling

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AndroidXmlImporterTest {
    private val xml = """
        <?xml version="1.0" encoding="utf-8"?>
        <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
            xmlns:app="http://schemas.android.com/apk/res-auto"
            xmlns:tools="http://schemas.android.com/tools"
            android:id="@+id/root"
            android:layout_width="match_parent"
            android:layout_height="fill_parent"
            android:orientation="vertical"
            android:padding="16"
            tools:context=".Main">
            <!-- a comment -->
            <TextView
                android:id="@+id/title"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:layout_marginTop="8dp"
                android:layout_weight="1"
                android:text="Hello @{user.name}"
                android:textSize="18sp"
                android:textColor="#333333"
                android:maxLines="2"
                android:enabled="true" />
            <android.widget.Button
                android:id="@+id/go"
                android:onClick="openDetail"
                android:contentDescription="Open"
                android:text="Go" />
            <include layout="@layout/other" />
        </LinearLayout>
    """.trimIndent()

    @Test fun mapsStructureAttributesAndRoutesThem() {
        val r = AndroidXmlImporter.import(xml)
        val root = r.root
        assertEquals("LinearLayout", root.type)
        assertEquals("root", root.id)
        assertEquals("vertical", root.attributes!!["orientation"])
        assertEquals(16, root.attributes!!["padding"])
        assertEquals("match_parent", root.layoutParams!!["width"])
        assertEquals("match_parent", root.layoutParams!!["height"])
        assertEquals(null, root.attributes!!["context"])
        assertEquals(3, root.children!!.size)
        val title = root.children!![0]
        assertEquals("title", title.id)
        assertEquals("8dp", title.layoutParams!!["marginTop"])
        assertEquals(1f, title.layoutParams!!["weight"])
        assertEquals("Hello @{user.name}", title.bindings!!["text"])
        assertEquals("18sp", title.attributes!!["textSize"])
        assertEquals(2, title.attributes!!["maxLines"])
        assertEquals(true, title.attributes!!["enabled"])
        val button = root.children!![1]
        assertEquals("Button", button.type)
        assertEquals("openDetail", button.interaction!!["onClick"]!!.action)
        assertEquals("Open", button.accessibility!!.contentDescription)
        assertEquals(r.warnings.toString(), 0, r.warnings.size)
        val inc = root.children!![2]
        assertEquals("Include", inc.type); assertEquals("@layout/other", inc.attributes!!["layout"])
    }

    @Test fun engineParserDetectsXmlAndCompiles() {
        val node = MoshiStreamingParser().parse(xml.byteInputStream())
        assertEquals("root", node.id)
        val bp = BlueprintCompiler().compile(node)
        assertEquals(3, bp.children.size)
        // dp margins now resolve to pixels instead of being dropped
        assertTrue(bp.children!![0].layoutParams.margins.top > 0)
    }

    @Test fun xmlToMorphoMlRoundTrips() {
        val ml = AndroidXmlImporter.toMorphoMl(xml)
        assertEquals(AndroidXmlImporter.import(xml).root.children!!.size, MorphoMlParser().parse(ml).children!!.size)
    }

    @Test fun xmlToBinaryRoundTrips() {
        val node = AndroidXmlImporter.import(xml).root
        assertEquals(node, MorphoBinary.decode(AndroidXmlImporter.toBinary(xml)))
    }

    @Test fun mergeBecomesFrameLayout() {
        val n = AndroidXmlImporter.import("""<merge xmlns:android="http://schemas.android.com/apk/res/android"><View/></merge>""").root
        assertEquals("FrameLayout", n.type)
    }

    @Test fun brokenXmlFailsWithClearError() {
        try { AndroidXmlImporter.import("<LinearLayout><TextView></LinearLayout>"); fail() }
        catch (e: com.morpho.core.error.MorphoParseException) { assertNotNull(e.message); assertTrue(e.message!!.startsWith("Invalid layout XML")) }
    }


    @Test fun numericAttributeValuesKeepTheirTypesLikeJson() {
        val r = AndroidXmlImporter.import("""
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android">
                <TextView
                    android:alpha="0.5"
                    android:elevation="-1.5"
                    android:maxLines="2"
                    android:enabled="true"
                    android:textSize="18sp" />
            </LinearLayout>
        """.trimIndent())
        val attrs = r.root.children!![0].attributes!!
        assertEquals(0.5f, attrs["alpha"])
        assertEquals(-1.5f, attrs["elevation"])
        assertEquals(2, attrs["maxLines"])
        assertEquals(true, attrs["enabled"])
        assertEquals("18sp", attrs["textSize"])
    }

    @Test fun xmlAndJsonProduceTheSameAttributeTypes() {
        val xmlNode = AndroidXmlImporter.import("""
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android">
                <TextView android:alpha="0.5" android:maxLines="2" android:enabled="false" android:text="hi" />
            </LinearLayout>
        """.trimIndent()).root.children!![0]
        val jsonNode = com.morpho.core.parser.JsonLayoutScanner("""
            {"version":1,"root":{"type":"LinearLayout","children":[
              {"type":"TextView","attributes":{"alpha":0.5,"maxLines":2,"enabled":false,"text":"hi"}}]}}
        """.trimIndent()).parseDocument().children!![0]
        assertEquals(jsonNode.attributes, xmlNode.attributes)
    }

    @Test fun nestingWithinTheLimitConvertsAndDeeperNestingIsRejectedLikeTheOtherFormats() {
        fun nested(depth: Int) = "<FrameLayout>".repeat(depth) + "</FrameLayout>".repeat(depth)
        assertNotNull(AndroidXmlImporter.import(nested(com.morpho.core.parser.MAX_LAYOUT_DEPTH)).root)
        try {
            AndroidXmlImporter.import(nested(com.morpho.core.parser.MAX_LAYOUT_DEPTH + 1))
            fail("expected a depth error")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message!!.contains("nesting too deep"))
        }
        // far deeper than any stack could handle later: must fail cleanly, not overflow
        try { AndroidXmlImporter.import(nested(50_000)); fail("expected a depth error") } catch (e: com.morpho.core.error.MorphoParseException) { assertNotNull(e.message) }
    }

    @Test fun badNumericEntityStaysLiteralInsteadOfCrashing() {
        val r = AndroidXmlImporter.import("<TextView xmlns:android=\"http://schemas.android.com/apk/res/android\" android:text=\"a&#99999999;b &#65;\" />")
        assertEquals("a&#99999999;b A", r.root.attributes?.get("text"))
    }

    @Test fun eventsWithoutAnXmlAttributeAreAcceptedByName() {
        val src = """<com.google.android.material.chip.Chip xmlns:android="http://schemas.android.com/apk/res/android"
            xmlns:app="http://schemas.android.com/apk/res-auto"
            android:layout_width="wrap_content" android:layout_height="wrap_content"
            android:text="tag" app:closeIconVisible="true" android:onClick="open" app:onCloseIconClick="removeTag" app:onLongClick="pinTag" />"""
        val n = AndroidXmlImporter.import(src).root
        assertEquals("removeTag", n.interaction!!["onCloseIconClick"]!!.action)
        assertEquals("pinTag", n.interaction!!["onLongClick"]!!.action)
        assertEquals("open", n.interaction!!["onClick"]!!.action)
        assertEquals(null, n.attributes!!["onCloseIconClick"])
        // Typed XML: the event marker is accepted for the same name.
        val typed = AndroidXmlImporter.import(src.replace("\"removeTag\"", "\"es:removeTag\"").replace("\"pinTag\"", "\"es:pinTag\"").replace("\"open\"", "\"es:open\"").replace("\"tag\"", "\"as:tag\"").replace("\"true\"", "\"ab:true\"").replace("\"wrap_content\"", "\"ps:wrap_content\""), typed = true).root
        assertEquals("removeTag", typed.interaction!!["onCloseIconClick"]!!.action)
    }

    @Test
    fun morphoNameOnTheRootNamesTheDocument() {
        val doc = """
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                xmlns:morpho="http://schemas.android.com/apk/morpho"
                morpho:name="home"
                android:layout_width="match_parent"
                android:layout_height="match_parent">
                <TextView android:text="Hi" android:layout_width="wrap_content" android:layout_height="wrap_content" />
            </LinearLayout>
        """.trimIndent()
        assertEquals("home", AndroidXmlImporter.import(doc).root.name)
    }

    @Test
    fun morphoNameOnAChildIsRefused() {
        val doc = """
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                xmlns:morpho="http://schemas.android.com/apk/morpho"
                android:layout_width="match_parent"
                android:layout_height="match_parent">
                <TextView morpho:name="wrong" android:text="Hi" android:layout_width="wrap_content" android:layout_height="wrap_content" />
            </LinearLayout>
        """.trimIndent()
        try {
            AndroidXmlImporter.import(doc)
            fail("morpho:name on a child must be refused")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message!!.contains("root"))
        }
    }

    @Test
    fun morphoNameSurvivesTheBinaryRoundTrip() {
        val doc = """
            <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
                xmlns:morpho="http://schemas.android.com/apk/morpho"
                morpho:name="home"
                android:layout_width="match_parent"
                android:layout_height="match_parent" />
        """.trimIndent()
        val bytes = AndroidXmlImporter.toBinary(doc)
        assertEquals("home", MorphoBinary.decode(bytes).name)
        assertEquals("home", MoshiStreamingParser().parse(bytes.inputStream()).name)
    }
}
