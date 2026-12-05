package com.morpho.ksp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The discovery path reads a real third-party artifact: a module that depends only on the
 * annotations artifact, annotates its view and its setters, and is compiled to a jar.
 */
class DependencyScannerTest {
    private val fixtureJar = File(System.getProperty("morpho.fixtureJar").orEmpty())

    @Test
    fun aDependencyViewIsDiscoveredFromItsClassFile() {
        val types = DependencyScanner.scan(listOf(fixtureJar))
        val badge = types.firstOrNull { it.type == "FancyBadge" }
        assertNotNull("the fixture view should be discovered", badge)
        assertEquals("com.example.fancy.FancyBadge", badge!!.className)
    }

    @Test
    fun itsAttributesAndSettersAreDiscovered() {
        val badge = DependencyScanner.scan(listOf(fixtureJar)).first { it.type == "FancyBadge" }
        val color = badge.attributes.firstOrNull { it.name == "badgeColor" }
        assertNotNull("badgeColor should be discovered", color)
        assertEquals("COLOR", color!!.type)
        assertEquals("setBadgeColor", color.setter)
        assertTrue(color.setterDescriptor!!.startsWith("(I)"))
        val label = badge.attributes.first { it.name == "badgeLabel" }
        assertEquals("setBadgeLabel", label.setter)
        assertTrue(label.setterDescriptor!!.startsWith("(Ljava/lang/String;)"))
    }

    @Test
    fun theScanIsCachedPerArtifact() {
        val cache = File.createTempFile("morpho-discovery-", ".txt").also { it.deleteOnExit() }
        val first = DependencyScanner.scan(listOf(fixtureJar), cache)
        assertTrue(cache.isFile)
        // Second pass reads the cache: same answer, and the cache file still parses.
        val second = DependencyScanner.scan(listOf(fixtureJar), cache)
        assertEquals(first.map { it.type }, second.map { it.type })
        assertEquals(first.first().attributes.map { it.name }, second.first().attributes.map { it.name })
        // The setter descriptor has to survive the cache too: without it the cached pass generates no
        // typed setters at all, so the second build differs from the first.
        assertEquals(first.first().attributes.map { it.setterDescriptor }, second.first().attributes.map { it.setterDescriptor })
        val ids = linkedMapOf("badgeColor" to 2048, "badgeLabel" to 2049)
        val source = MorphoCodegen.discoveredSettersSource(second, ids, MorphoCodegen.attrConstNames(ids))
        assertTrue(source.contains("DirectAttributeSetters.registerInt(MorphoAttrIds.BADGECOLOR)"))
        assertTrue(source.contains("setBadgeColor(value)"))
    }

    @Test
    fun anArtifactWithNothingOfOursYieldsNothing() {
        val empty = File.createTempFile("morpho-empty-", ".jar")
        java.util.zip.ZipOutputStream(empty.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("nothing.txt"))
            zip.write("hello".toByteArray())
            zip.closeEntry()
        }
        empty.deleteOnExit()
        assertTrue(DependencyScanner.scan(listOf(empty)).isEmpty())
    }
}

/** Generated setters for discovered attributes are direct typed calls, not reflection. */
class DiscoveredSettersTest {
    private val fixtureJar = File(System.getProperty("morpho.fixtureJar").orEmpty())

    @Test
    fun aDiscoveredAttributeBecomesADirectTypedCall() {
        val types = DependencyScanner.scan(listOf(fixtureJar))
        val ids = linkedMapOf("badgeColor" to 2048, "badgeLabel" to 2049)
        val source = MorphoCodegen.discoveredSettersSource(types, ids, MorphoCodegen.attrConstNames(ids))
        assertTrue(source.contains("DirectAttributeSetters.registerInt(MorphoAttrIds.BADGECOLOR) { view, value ->"))
        assertTrue(source.contains("(view as com.example.fancy.FancyBadge).setBadgeColor(value)"))
        assertTrue(source.contains("(view as com.example.fancy.FancyBadge).setBadgeLabel(value as String)"))
        assertFalse(source.contains("reflect", ignoreCase = true))
    }
}
