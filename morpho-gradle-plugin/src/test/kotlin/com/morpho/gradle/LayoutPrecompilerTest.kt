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

    @Test fun badFileFailsNamingIt() {
        val bad = tmp("e.json", """{"root":""")
        val e = try { LayoutPrecompiler.convert(listOf(bad), outDir()); null } catch (e: IllegalArgumentException) { e }
        assertTrue(e!!.message!!.contains(bad.path))
    }
}
