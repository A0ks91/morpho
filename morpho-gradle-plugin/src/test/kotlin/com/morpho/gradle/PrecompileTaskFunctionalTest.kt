package com.morpho.gradle

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser
import org.gradle.testkit.runner.GradleRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Real Gradle runs of morphoPrecompileLayouts against a throwaway project that applies the plugin. */
class PrecompileTaskFunctionalTest {
    @get:Rule val tmp = TemporaryFolder()

    private val json = """{"root":{"type":"LinearLayout","children":[{"type":"TextView","text":"hi"}]}}"""
    private val ml = "Column(padding=16) {\n  Text(\"hello\")\n}\n"
    private val xml = """<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:orientation="vertical"><TextView android:text="x"/></LinearLayout>"""

    private fun project(files: String, bad: Boolean = false): File {
        val dir = tmp.newFolder()
        File(dir, "settings.gradle").writeText("rootProject.name = 'fx'")
        File(dir, "build.gradle").writeText("plugins { id 'io.github.A0ks91.morpho' }\nmorpho { precompileFiles = [$files] }\n")
        File(dir, "layouts").mkdirs()
        File(dir, "layouts/a.json").writeText(json)
        File(dir, "layouts/b.mml").writeText(ml)
        File(dir, "layouts/c.xml").writeText(xml)
        File(dir, "layouts/unlisted.json").writeText(json)
        if (bad) File(dir, "layouts/bad.json").writeText("""{"root":""")
        return dir
    }

    private fun runner(dir: File) = GradleRunner.create()
        .withProjectDir(dir)
        .withGradleInstallation(File(System.getProperty("gradleHome")))
        .withPluginClasspath(System.getProperty("java.class.path").split(File.pathSeparator).map { File(it) })
        .withArguments("morphoPrecompileLayouts", "--offline", "--stacktrace")

    private fun out(dir: File) = File(dir, "build/morpho/precompiled")

    @Test fun anEmptyListConvertsEveryLayoutInTheConventionalFolders() {
        val dir = tmp.newFolder()
        File(dir, "settings.gradle").writeText("rootProject.name = 'fx'")
        File(dir, "build.gradle").writeText("plugins { id 'io.github.A0ks91.morpho' }\nmorpho { }\n")
        File(dir, "src/main/assets/nested").mkdirs()
        File(dir, "src/main/assets/screen.json").writeText(json)
        File(dir, "src/main/assets/nested/part.mml").writeText(ml)
        File(dir, "src/main/assets/notes.txt").writeText("not a layout")
        File(dir, "src/main/res/layout").mkdirs()
        File(dir, "src/main/res/layout/item.xml").writeText(xml)
        runner(dir).build()
        assertEquals(listOf("item.mrph", "part.mrph", "screen.mrph"), out(dir).list()!!.sorted())
    }

    @Test fun aDiscoveredLayoutThatDoesNotConvertIsAWarningNotAFailure() {
        val dir = tmp.newFolder()
        File(dir, "settings.gradle").writeText("rootProject.name = 'fx'")
        File(dir, "build.gradle").writeText("plugins { id 'io.github.A0ks91.morpho' }\nmorpho { }\n")
        File(dir, "src/main/assets").mkdirs()
        File(dir, "src/main/assets/good.json").writeText(json)
        File(dir, "src/main/assets/bad.json").writeText("""{"root":""")
        val result = runner(dir).build()
        assertTrue(result.output, result.output.contains("skipped"))
        assertEquals(listOf("good.mrph"), out(dir).list()!!.sorted())
    }

    @Test fun onlyListedFilesAreConvertedAndDecodeToTheRuntimeBlueprint() {
        val dir = project("'layouts/a.json', 'layouts/b.mml', 'layouts/c.xml'")
        runner(dir).build()
        assertEquals(listOf("a.mrph", "b.mrph", "c.mrph"), out(dir).list()!!.sorted())
        assertFalse(File(out(dir), "unlisted.mrph").exists())
        for ((src, name) in listOf("a.json" to "a.mrph", "b.mml" to "b.mrph", "c.xml" to "c.mrph")) {
            val expected = File(dir, "layouts/$src").inputStream().use { MoshiStreamingParser().parse(it) }
            val decoded = MorphoBinary.decode(File(out(dir), name).readBytes())
            assertEquals("$src must decode to the runtime parser's tree", expected, decoded)
        }
    }

    @Test fun emptyListWithNoConventionalFoldersConvertsNothing() {
        val dir = project("")
        val result = runner(dir).build()
        assertTrue(result.output.contains("no layouts to precompile"))
        assertTrue(!out(dir).exists() || out(dir).list()!!.isEmpty())
    }

    @Test fun badFileFailsNamingIt() {
        val dir = project("'layouts/a.json', 'layouts/bad.json'", bad = true)
        val result = runner(dir).buildAndFail()
        assertTrue(result.output.contains("bad.json"))
    }
}
