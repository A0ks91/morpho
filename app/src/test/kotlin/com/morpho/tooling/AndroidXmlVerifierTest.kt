package com.morpho.tooling

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The rules [AndroidXmlImporter] checks before it converts anything, and the typed XML form. */
@RunWith(RobolectricTestRunner::class)
class AndroidXmlVerifierTest {
    private val ns = """xmlns:android="http://schemas.android.com/apk/res/android" xmlns:app="http://schemas.android.com/apk/res-auto""""

    private fun problems(xml: String, typed: Boolean = false): List<String> = AndroidXmlImporter.verify(xml, typed)

    private fun assertRejected(
        xml: String,
        fragment: String,
        typed: Boolean = false,
    ) {
        val found = problems(xml, typed)
        assertTrue("expected a problem mentioning '$fragment', got $found", found.any { it.contains(fragment) })
        try {
            AndroidXmlImporter.import(xml, typed)
            fail("import should have refused the document")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message!!.contains(fragment))
        }
    }

    private fun assertAccepted(xml: String, typed: Boolean = false) {
        val found = problems(xml, typed)
        assertTrue("expected no problems, got $found", found.isEmpty())
        AndroidXmlImporter.import(xml, typed)
    }

    @Test
    fun aValidLayoutHasNoProblems() {
        assertAccepted("""<?xml version="1.0" encoding="utf-8"?>
            <LinearLayout $ns android:id="@+id/root" android:layout_width="match_parent" android:layout_height="wrap_content">
                <TextView android:id="@+id/title" android:text="@string/hello" android:maxLines="2" android:textSize="18sp" />
            </LinearLayout>""")
    }

    @Test
    fun errorsCarryTheLineTheyAreOn() {
        val found = problems("""<LinearLayout $ns>
            |    <TextView android:layout_width="match_parent" />
            |    <TextView android:layout_width="wide" />
            |</LinearLayout>""".trimMargin())
        assertEquals(1, found.size)
        assertTrue(found[0], found[0].startsWith("line 3:"))
    }

    @Test
    fun everyProblemIsReportedAtOnceNotJustTheFirst() {
        val found = problems("""<LinearLayout $ns>
            |    <TextView android:layout_width="wide" android:text="@string" android:id="@+id/a" />
            |    <TextView android:id="@+id/a" />
            |</LinearLayout>""".trimMargin())
        assertEquals(3, found.size)
        assertTrue(found.toString(), found.any { it.contains("not a dimension") })
        assertTrue(found.toString(), found.any { it.contains("not a resource reference") })
        assertTrue(found.toString(), found.any { it.contains("duplicate id 'a'") })
    }

    @Test
    fun malformedStructureIsRejected() {
        assertRejected("<LinearLayout><TextView></LinearLayout>", "does not match")
        assertRejected("<LinearLayout><TextView></LinearLayout>".replace("</LinearLayout>", ""), "unclosed element")
        assertRejected("<LinearLayout $ns /><FrameLayout />", "second root element")
        assertRejected("<1View $ns />", "not a valid element name")
        assertRejected("<LinearLayout $ns android:text=hello />", "is not quoted")
    }

    @Test
    fun documentTypeDeclarationsAndInstructionsAreRefused() {
        assertRejected("""<?xml version="1.0"?><!DOCTYPE layout [<!ENTITY x "y">]><LinearLayout $ns />""", "document type declarations")
        assertRejected("""<?xml-stylesheet href="evil.xsl"?><LinearLayout $ns />""", "processing instruction")
    }

    @Test
    fun namespacesHaveToBeKnownAndDeclared() {
        assertRejected("""<LinearLayout xmlns:android="http://example.com/nope" />""", "unknown namespace")
        assertRejected("""<LinearLayout $ns foo:text="hi" />""", "does not declare")
    }

    @Test
    fun referencesDimensionsAndIdsAreChecked() {
        assertRejected("""<LinearLayout $ns android:text="@string" />""", "not a resource reference")
        assertRejected("""<LinearLayout $ns android:text="?attr/" />""", "not a theme attribute reference")
        assertRejected("""<LinearLayout $ns android:id="title" />""", "not an id reference")
        assertRejected("""<LinearLayout $ns android:id="@+id/a"><View android:id="@id/a" /></LinearLayout>""", "duplicate id 'a'")
        assertRejected("""<LinearLayout $ns android:padding="lots" />""", "not a dimension")
    }

    @Test
    fun onlyAndroidIdSetsAViewsIdentity() {
        // There is one id attribute. Any other prefix's `id` (or a bare one) is refused, not
        // silently treated as the view id.
        assertRejected("""<LinearLayout $ns app:id="@+id/a" />""", "android:id is the only id attribute")
        assertRejected("""<LinearLayout $ns xmlns:morpho="http://schemas.android.com/apk/morpho" morpho:id="@+id/a" />""", "android:id is the only id attribute")
        assertRejected("""<LinearLayout $ns id="@+id/a" />""", "android:id is the only id attribute")
        assertRejected("""<LinearLayout $ns app:id="is:a" />""", "android:id is the only id attribute", typed = true)
        assertAccepted("""<LinearLayout $ns android:padding="@dimen/gap" android:textColor="?attr/colorPrimary" />""")
    }

    @Test
    fun plainXmlReportsWhatItInferred() {
        val inferred =
            AndroidXmlImporter.import("""<LinearLayout $ns>
                |    <TextView android:text="hi" android:maxLines="2" android:alpha="0.5" android:enabled="true" app:text="@{name}" />
                |</LinearLayout>""".trimMargin()).inferred
        assertTrue(inferred.toString(), inferred.contains("android:text -> attribute string"))
        assertTrue(inferred.toString(), inferred.contains("android:maxLines -> attribute int"))
        assertTrue(inferred.toString(), inferred.contains("android:alpha -> attribute number"))
        assertTrue(inferred.toString(), inferred.contains("android:enabled -> attribute boolean"))
        assertTrue(inferred.toString(), inferred.contains("app:text -> binding binding expression"))
        // nothing is inferred from a typed document: it says what it means
        assertEquals(
            emptyList<String>(),
            AndroidXmlImporter.import("""<LinearLayout $ns><TextView android:text="as:hi" /></LinearLayout>""", typed = true).inferred,
        )
    }

    @Test
    fun typedXmlReadsTypesFromTheMarkersInsteadOfGuessing() {
        val typed = """<LinearLayout $ns
            |    android:id="is:root"
            |    android:layout_width="ps:match_parent"
            |    android:layout_height="ps:wrap_content">
            |    <TextView
            |        android:id="is:title"
            |        android:text="as:2"
            |        android:maxLines="ai:2"
            |        android:alpha="af:0.5"
            |        android:enabled="ab:true"
            |        android:onClick="es:openDetail"
            |        android:contentDescription="ds:Open"
            |        app:text="bs:@{name}" />
            |</LinearLayout>""".trimMargin()
        assertAccepted(typed, typed = true)
        val root = AndroidXmlImporter.import(typed, typed = true).root
        val title = root.children!![0]
        // "as:2" is a string even though it looks like a number, which is the point of the marker
        assertEquals("2", title.attributes!!["text"])
        assertEquals(2, title.attributes!!["maxLines"])
        assertEquals(0.5f, title.attributes!!["alpha"])
        assertEquals(true, title.attributes!!["enabled"])
        assertEquals("openDetail", title.interaction!!["onClick"]!!.action)
        assertEquals("Open", title.accessibility!!.contentDescription)
        assertEquals("match_parent", root.layoutParams!!["width"])
        assertEquals("@{name}", title.bindings!!["text"])
    }

    @Test
    fun typedXmlAndPlainXmlOfTheSameScreenProduceTheSameTree() {
        val plain = AndroidXmlImporter.import("""<LinearLayout $ns android:id="@+id/root"
            |    android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="vertical">
            |    <TextView android:id="@+id/title" android:text="Hello" android:maxLines="2" android:textSize="18sp" />
            |</LinearLayout>""".trimMargin()).root
        val typed = AndroidXmlImporter.import("""<LinearLayout $ns android:id="is:root"
            |    android:layout_width="ps:match_parent" android:layout_height="ps:wrap_content" android:orientation="as:vertical">
            |    <TextView android:id="is:title" android:text="as:Hello" android:maxLines="ai:2" android:textSize="as:18sp" />
            |</LinearLayout>""".trimMargin(), typed = true).root
        assertEquals(plain, typed)
    }

    @Test
    fun typedXmlRefusesMissingMarkersWrongMarkersAndBadValues() {
        assertRejected("""<LinearLayout $ns><TextView android:text="hi" /></LinearLayout>""", "has no type marker", typed = true)
        assertRejected("""<LinearLayout $ns><TextView android:layout_width="as:16dp" /></LinearLayout>""", "would land in the wrong place", typed = true)
        assertRejected("""<LinearLayout $ns><TextView android:maxLines="ai:two" /></LinearLayout>""", "is marked as an int", typed = true)
        assertRejected("""<LinearLayout $ns><TextView android:enabled="ab:yes" /></LinearLayout>""", "is marked as a boolean", typed = true)
        // the Android id form already says where it goes and what it is, so it needs no marker
        assertAccepted("""<LinearLayout $ns android:id="@+id/root" android:layout_width="ps:match_parent" />""", typed = true)
    }

    @Test
    fun aRefusedDocumentConvertsNothing() {
        try {
            AndroidXmlImporter.import("""<LinearLayout $ns><TextView android:layout_width="wide" /></LinearLayout>""")
            fail("import should have refused the document")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message!!.contains("Invalid layout XML"))
        }
    }

    @Test fun aRepeatedAttributeInOneTagIsRefused() {
        assertRejected("""<TextView $ns android:text="a" android:text="b" />""", "has the attribute android:text twice")
        // the same attribute on two different elements is fine
        assertTrue(problems("""<LinearLayout $ns><TextView android:text="a" /><TextView android:text="b" /></LinearLayout>""").isEmpty())
    }

    @Test fun aRawLessThanInAValueIsRefused() {
        assertRejected("""<TextView $ns android:text="a < b" />""", "contains '<'")
        assertTrue(problems("""<TextView $ns android:text="a &lt; b" />""").isEmpty())
    }

    @Test fun numbersWithLeadingZerosStayText() {
        val attrs = AndroidXmlImporter.import("""<TextView $ns android:text="02134" android:tag="007" android:maxLines="2" android:alpha="0.5" />""").root.attributes!!
        assertEquals("02134", attrs["text"])
        assertEquals("007", attrs["tag"])
        assertEquals(2, attrs["maxLines"])
        assertEquals(0.5f, attrs["alpha"])
    }
}
