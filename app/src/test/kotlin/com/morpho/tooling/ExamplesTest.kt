package com.morpho.tooling

import com.morpho.core.parser.JsonLayoutScanner
import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.parser.MorphoMlWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The examples folder is checked, not just written: every format there has to load to the same tree,
 * the committed MorphoML and binary have to be exactly what the writers produce, and the broken
 * layout has to fail with the problems listed next to it.
 */
@RunWith(RobolectricTestRunner::class)
class ExamplesTest {
    private val dir = File("../examples")

    private fun text(name: String) = File(dir, name).readText()

    private val plain = AndroidXmlImporter.import(text("screen.xml")).root

    @Test
    fun everyFormatLoadsTheSameScreen() {
        assertEquals("typed XML", plain, AndroidXmlImporter.import(text("screen.typed.xml"), typed = true).root)
        assertEquals("MorphoML", plain, MorphoMlParser().parse(text("screen.mml")))
        assertEquals("JSON", plain, JsonLayoutScanner(text("screen.json")).parseDocument())
        assertEquals("binary", plain, MorphoBinary.decode(File(dir, "screen.mrph").readBytes()))
    }

    @Test
    fun theCommittedFilesAreWhatTheWritersProduce() {
        assertEquals(text("screen.mml"), MorphoMlWriter.write(plain))
        assertTrue(MorphoBinary.encode(plain).contentEquals(File(dir, "screen.mrph").readBytes()))
    }

    private val dashboard = JsonLayoutScanner(text("dashboard.json")).parseDocument()

    @Test
    fun theDashboardLoadsFromEveryFormat() {
        assertEquals("the document name survives JSON", "dashboard", dashboard.name)
        assertEquals("MorphoML", dashboard, MorphoMlParser().parse(text("dashboard.mml")))
        assertEquals("binary", dashboard, MorphoBinary.decode(File(dir, "dashboard.mrph").readBytes()))
    }

    @Test
    fun theDashboardFilesAreWhatTheWritersProduce() {
        assertEquals(text("dashboard.mml"), MorphoMlWriter.write(dashboard))
        assertTrue(MorphoBinary.encode(dashboard).contentEquals(File(dir, "dashboard.mrph").readBytes()))
    }

    @Test
    fun regenerateTheDashboardFiles() {
        assumeTrue(System.getenv("UPDATE_EXAMPLES") == "1")
        File(dir, "dashboard.mml").writeText(MorphoMlWriter.write(dashboard))
        File(dir, "dashboard.mrph").writeBytes(MorphoBinary.encode(dashboard))
    }

    @Test
    fun brokenXmlReportsEveryProblemWithItsLine() {
        val expected = text("broken.expected.txt").trim().lines()
        assertEquals(expected, AndroidXmlImporter.verify(text("broken.xml")))
    }

    @Test
    fun plainAndTypedXmlAgreeOnWhatTheyInferred() {
        // typed XML infers nothing; plain XML lists what it worked out
        assertTrue(AndroidXmlImporter.import(text("screen.typed.xml"), typed = true).inferred.isEmpty())
        val inferred = AndroidXmlImporter.import(text("screen.xml")).inferred
        assertTrue(inferred.toString(), inferred.contains("android:maxLines -> attribute int"))
        assertTrue(inferred.toString(), inferred.contains("android:enabled -> attribute boolean"))
    }
}
