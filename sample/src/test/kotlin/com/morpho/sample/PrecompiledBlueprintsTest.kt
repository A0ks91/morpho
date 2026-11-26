package com.morpho.sample

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.generated.CompiledAdapters
import com.morpho.generated.PrecompiledBlueprints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Verifies the KSP-generated blueprints against the runtime parser: a
 * precompiled layout must be the same tree the parser would produce.
 */
@RunWith(RobolectricTestRunner::class)
class PrecompiledBlueprintsTest {

    private fun parsed(name: String): ViewBlueprint {
        val f = File("src/main/assets/layouts/$name.json")
        return f.inputStream().use { BlueprintCompiler().compile(MoshiStreamingParser().parse(it)) }
    }

    @Test
    fun `sample_login matches the parsed tree`() = compare("sample_login")

    @Test
    fun `sample matches the parsed tree`() = compare("sample")

    private fun compare(name: String) {
        val pre = PrecompiledBlueprints.getBlueprint(name) ?: error("no precompiled blueprint for $name")
        compareNode(pre, parsed(name), name)
    }

    private fun compareNode(pre: ViewBlueprint, ref: ViewBlueprint, path: String) {
        assertEquals("$path: type", ref.type, pre.type)
        assertEquals("$path: id", ref.id, pre.id)
        assertEquals("$path: children", ref.children.size, pre.children.size)
        val refKeys = (0 until ref.attrs.size()).map { ref.attrs.keyAt(it) }.toSet()
        val preKeys = (0 until pre.attrs.size()).map { pre.attrs.keyAt(it) }.toSet()
        assertEquals("$path: attribute ids", refKeys, preKeys)
        for (k in refKeys) {
            assertEquals("$path: attr[$k]", ref.attrs.get(k)?.toString(), pre.attrs.get(k)?.toString())
        }
        assertEquals("$path: interact keys", ref.interactKeys.toList(), pre.interactKeys.toList())
        assertEquals("$path: flags", ref.flags, pre.flags)
        assertEquals("$path: width", ref.layoutParams.width, pre.layoutParams.width)
        assertEquals("$path: height", ref.layoutParams.height, pre.layoutParams.height)
        pre.children.zip(ref.children).forEachIndexed { i, (a, b) -> compareNode(a, b, "$path/${b.type}[$i]") }
    }

    @Test
    fun `compiled adapters register the sample CardView`() {
        CompiledAdapters.registerAll()
        assertNotNull(ViewFactoryRegistry.getAdapter("CardView"))
    }

    @Test
    fun `precompiled lookup skips the JSON parse entirely`() {
        val bytes = File("src/main/assets/layouts/sample_login.json").readBytes()
        repeat(20) { PrecompiledBlueprints.getBlueprint("sample_login") }
        repeat(3) { BlueprintCompiler().compile(MoshiStreamingParser().parse(bytes.inputStream())) }
        val lookupNanos = timed { repeat(2000) { PrecompiledBlueprints.getBlueprint("sample_login") } } / 2000
        val parseNanos = timed { repeat(20) { BlueprintCompiler().compile(MoshiStreamingParser().parse(bytes.inputStream())) } } / 20
        println("precompiled lookup: ${lookupNanos}ns vs parse+compile: ${parseNanos}ns")
        assertTrue("lookup ($lookupNanos ns) should beat parsing ($parseNanos ns)", lookupNanos < parseNanos)
    }

    private fun timed(block: () -> Unit): Long {
        val t0 = System.nanoTime()
        block()
        return System.nanoTime() - t0
    }
}
