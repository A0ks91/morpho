package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * Precompiled layouts must bind like runtime-compiled ones. The table below has the exact
 * shape the KSP generator emits (see KspBindingTableTest); the compiled layout built from it
 * must equal what compileWithBindings produces for the same JSON.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrecompiledBindingsTest {

    private val json = """{"data":{"variables":{"name":"String"}},"root":{"type":"LinearLayout","id":"root","children":[
        {"type":"TextView","id":"title","attributes":{"text":"Hi @{name}"}},
        {"type":"TextView","attributes":{"text":"@{name}"},"bindings":{"visibility":"@{name}"}},
        {"type":"EditText","id":"edit","bindings":{"text":"@={name}"}}]}}"""

    private val table = mapOf(
        "title" to listOf(arrayOf("text", "Hi @{name}", "a")),
        "root/TextView[1]" to listOf(arrayOf("text", "@{name}", "a"), arrayOf("visibility", "@{name}", "b")),
        "edit" to listOf(arrayOf("text", "@={name}", "b"))
    )

    @Test fun tableBuildsTheSameBindingsAsTheRuntimeCompiler() {
        val parser = MoshiStreamingParser()
        val node = parser.parse(ByteArrayInputStream(json.toByteArray()))
        val expected = BlueprintCompiler().compileWithBindings(node, parser.getDataBlock()?.variables ?: emptyMap())
        assertTrue("runtime layout should have bindings", expected.bindings.isNotEmpty())

        val actual = PrecompiledSupport.compiled(expected.blueprint, table, mapOf("name" to "String"))
        assertEquals(expected.dataVariables, actual.dataVariables)
        assertEquals(expected.bindings.keys, actual.bindings.keys)
        for (k in expected.bindings.keys) assertEquals("key $k", expected.bindings[k], actual.bindings[k])
    }

    @Test fun nullTableGivesAnEmptyBindingTable() {
        val bp = ViewBlueprint(type = "TextView", id = null)
        val c = PrecompiledSupport.compiled(bp, null, null)
        assertTrue(c.bindings.isEmpty())
        assertTrue(c.dataVariables.isEmpty())
    }

    @Test fun malformedEntriesAreSkippedNotFatal() {
        val bp = ViewBlueprint(type = "TextView", id = null)
        val c = PrecompiledSupport.compiled(bp, mapOf("root" to listOf(arrayOf("text"), arrayOf("nope", "@{x}", "b"))), null)
        assertTrue(c.bindings.isEmpty())
    }
}
