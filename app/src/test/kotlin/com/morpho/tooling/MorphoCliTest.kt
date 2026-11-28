package com.morpho.tooling

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream

class MorphoCliTest {
    private fun cli(vararg args: String): Triple<Int, String, String> {
        val o = ByteArrayOutputStream()
        val e = ByteArrayOutputStream()
        val code = MorphoCli.run(arrayOf(*args), PrintStream(o), PrintStream(e))
        return Triple(code, o.toString(), e.toString())
    }

    private fun tmp(): File = java.nio.file.Files.createTempDirectory("mcli").toFile().apply { deleteOnExit() }

    @Test fun importXmlThenBinaryAndBackKeepsTheLayout() {
        val d = tmp()
        File(d, "a.xml").writeText("""<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:layout_width="match_parent" android:layout_height="wrap_content"><TextView android:id="@+id/t" android:text="Hi"/></LinearLayout>""")
        assertEquals(0, cli("import-xml", "$d/a.xml", "$d/a.morphoml").first)
        assertEquals(0, cli("to-binary", "$d/a.morphoml", "$d/a.mrph").first)
        assertEquals(0, cli("to-text", "$d/a.mrph", "$d/b.morphoml").first)
        val a = MorphoMlParser().parse(File(d, "a.morphoml").readText())
        val b = MorphoMlParser().parse(File(d, "b.morphoml").readText())
        assertEquals(MorphoBinary.encode(a).toList(), MorphoBinary.encode(b).toList())
    }

    @Test fun deltaAndApplyDeltaRebuildTheNewFileAndPrintItsHash() {
        val d = tmp()
        val old = ByteArray(50_000).also { java.util.Random(1).nextBytes(it) }
        val new = old.copyOf().also { it[25_000] = 1 }
        File(d, "o.jar").writeBytes(old)
        File(d, "n.jar").writeBytes(new)
        assertEquals(0, cli("delta", "$d/o.jar", "$d/n.jar", "$d/u.mdlt").first)
        assertTrue(File(d, "u.mdlt").length() < 300)
        val (code, out, _) = cli("apply-delta", "$d/o.jar", "$d/u.mdlt", "$d/r.jar")
        assertEquals(0, code)
        assertArrayEquals(new, File(d, "r.jar").readBytes())
        assertEquals(cli("sha256", "$d/n.jar").second.trim(), out.substringAfter("sha256=").trim())
    }

    @Test fun badInputGivesExitCodesNotCrashes() {
        assertEquals(2, cli().first)
        assertEquals(2, cli("nope").first)
        assertEquals(2, cli("sha256").first)
        val d = tmp()
        assertEquals(1, cli("sha256", "$d/missing").first)
        File(d, "bad.mdlt").writeText("junk junk junk")
        File(d, "o").writeText("x")
        assertEquals(1, cli("apply-delta", "$d/o", "$d/bad.mdlt", "$d/out").first)
    }

    @Test fun initWritesTemplateAndNeverOverwrites() {
        val d = tmp()
        assertEquals(0, cli("init", "$d/proj").first)
        assertTrue(File(d, "proj/layouts/main.morphoml").exists())
        MorphoMlParser().parse(File(d, "proj/layouts/main.morphoml").readText())
        File(d, "proj/README.md").writeText("mine")
        cli("init", "$d/proj")
        assertEquals("mine", File(d, "proj/README.md").readText())
    }
}
