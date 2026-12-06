package com.morpho.sample

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The sample's Application class is what enables startup timing and stages the update config, so a manifest that
 * names it wrongly is invisible until a device throws ClassNotFoundException at launch: nothing in the build reads
 * the attribute.
 *
 * The name is resolved the way the platform resolves it, against the module's namespace, because that is the
 * mistake this test exists for: `android:name=".SampleApp"` with `namespace = "com.morpho.sample"` points at
 * `com.morpho.sample.SampleApp`, and the class is `com.morpho.SampleApp`.
 */
class SampleApplicationTest {
    private val repo = File("..")
    private val manifest = File(repo, "sample/src/main/AndroidManifest.xml")
    private val gradle = File(repo, "sample/build.gradle.kts")

    private fun namespace(): String =
        Regex("namespace\\s*=\\s*\"([\\w.]+)\"").find(gradle.readText())!!.groupValues[1]

    private fun applicationName(): String =
        Regex("<application[^>]*?android:name=\"([^\"]+)\"")
            .find(manifest.readText().replace("\n", " "))!!
            .groupValues[1]

    private fun resolve(name: String): String = if (name.startsWith(".")) namespace() + name else name

    @Test fun theApplicationClassResolvesToTheClassTheSampleDeclares() {
        assertEquals("com.morpho.SampleApp", resolve(applicationName()))
    }

    @Test fun thatClassExistsInTheSampleSources() {
        val name = resolve(applicationName())
        val source = File(repo, "sample/src/main/java/${name.replace('.', '/')}.kt")
        assertTrue("no source at ${source.path}", source.isFile)
        val text = source.readText()
        val pkg = name.substringBeforeLast('.')
        val simple = name.substringAfterLast('.')
        assertTrue("package $pkg missing", text.contains("package $pkg"))
        assertTrue("class $simple missing", Regex("class\\s+$simple\\b").containsMatchIn(text))
    }
}
