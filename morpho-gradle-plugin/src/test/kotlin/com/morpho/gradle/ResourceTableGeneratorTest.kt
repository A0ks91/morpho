package com.morpho.gradle

import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class ResourceTableGeneratorTest {
    private fun xml(body: String): File =
        File.createTempFile("values", ".xml").apply { writeText("<resources>$body</resources>"); deleteOnExit() }

    @Test fun hostileNamesAreSkippedNotWritten() {
        val warnings = mutableListOf<String>()
        val f = xml("""<color name="ok">#fff</color><color name='x" -> 1 } fun evil() {{ //'>#000</color>""")
        val out = ResourceTableGenerator.render("a.b", "a.b", ResourceTableGenerator.scan(listOf(f)) { warnings += it })
        assertTrue(out.contains("\"ok\" -> R.color.ok"))
        assertFalse(out.contains("evil"))
        assertEquals(1, warnings.size)
    }

    @Test fun doctypeIsRejectedAndOutputIsSortedAndDeduplicated() {
        val bad = File.createTempFile("vals", ".xml").apply {
            writeText("<!DOCTYPE r [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><resources><color name=\"x\">&x;</color></resources>")
            deleteOnExit()
        }
        val warnings = mutableListOf<String>()
        val scan = ResourceTableGenerator.scan(listOf(bad, xml("""<string name="b"/><string name="a"/><string name="b"/><style name="App.Dark"/>""")), { warnings += it })
        assertEquals(1, warnings.size)
        assertEquals(listOf("a", "b"), scan.getValue("string").toList())
        assertTrue(ResourceTableGenerator.render("p", "p", scan).contains("\"App.Dark\" -> R.style.App_Dark"))
    }

    @Test fun packageNamesAreValidated() {
        assertTrue(ResourceTableGenerator.isQualifiedName("com.morpho.generated"))
        assertFalse(ResourceTableGenerator.isQualifiedName("a.b; evil()"))
    }

    @Test fun kotlinKeywordNamesAreQuoted() {
        val out = ResourceTableGenerator.render("p", "p", ResourceTableGenerator.scan(listOf(xml("""<string name="fun"/><string name="when"/><string name="plain"/>"""))) { })
        assertTrue(out.contains("\"fun\" -> R.string.`fun`"))
        assertTrue(out.contains("\"when\" -> R.string.`when`"))
        assertTrue(out.contains("\"plain\" -> R.string.plain"))
    }
}
