package com.morpho.gradle

import com.morpho.core.parser.MorphoBinary
import java.io.File
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class LayoutPrecompilerTest {
    private fun tmp(name: String, text: String) = File.createTempFile("lay", name).apply { writeText(text); deleteOnExit() }
    private fun outDir() = java.nio.file.Files.createTempDirectory("mrph").toFile().apply { deleteOnExit() }

    @Test fun convertsOnlyTheListedFilesToDecodableBinary() {
        val a = tmp("a.json", """{"root":{"type":"TextView","text":"hi"}}""")
        val untouched = tmp("b.json", """{"root":{"type":"Button"}}""")
        val out = outDir()
        val written = LayoutPrecompiler.convert(listOf(a), out)
        assertEquals(1, written.size)
        assertEquals(listOf(written[0].name), out.list()!!.toList())
        assertEquals("TextView", MorphoBinary.decode(written[0].readBytes()).type)
        assertTrue(untouched.exists())
    }

    @Test fun convertsMorphoMlAndXml() {
        val ml = tmp("c.mml", "Text(\"x\")")
        val xml = tmp("d.xml", """<TextView xmlns:android="http://schemas.android.com/apk/res/android" android:text="x"/>""")
        assertEquals(2, LayoutPrecompiler.convert(listOf(ml, xml), outDir()).size)
    }

    @Test fun twoSourcesWithTheSameNameCannotBothShip() {
        val src = java.nio.file.Files.createTempDirectory("src").toFile().apply { deleteOnExit() }
        val json = File(src, "assets/home.json").apply { parentFile.mkdirs(); writeText("""{"root":{"type":"TextView"}}""") }
        val xml = File(src, "res/home.xml").apply { parentFile.mkdirs(); writeText("""<Button xmlns:android="http://schemas.android.com/apk/res/android"/>""") }
        val out = outDir()
        // A named file list is strict: the build fails instead of shipping one layout under the other's name.
        val e = try { LayoutPrecompiler.convert(listOf(json, xml), out); null } catch (e: Exception) { e }
        assertTrue(e!!.message!!.contains("home.mrph"))
        // Discovered files warn and skip the second; the first still converts.
        val warnings = mutableListOf<String>()
        val written = LayoutPrecompiler.convert(listOf(json, xml), out, strict = false) { warnings += it }
        assertEquals(1, written.size)
        assertEquals(1, warnings.size)
        assertEquals("TextView", MorphoBinary.decode(written[0].readBytes()).type)
    }

    @Test fun badFileFailsNamingIt() {
        val bad = tmp("e.json", """{"root":""")
        val e = try { LayoutPrecompiler.convert(listOf(bad), outDir()); null } catch (e: com.morpho.core.error.MorphoParseException) { e }
        assertTrue(e!!.message!!.contains(bad.path))
    }
}
