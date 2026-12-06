package com.morpho.core.parser

import com.morpho.bench.sampleTree
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * MRPH version 6 carries the compiled plan; versions 2 to 5 still carry a tree. Both have to keep working: a file
 * written by an older build opens unchanged, and a plan document hands the reader a blueprint with no tree and no
 * compile.
 */
@RunWith(RobolectricTestRunner::class)
class PlanDocumentTest {
    private val attributes = listOf("text", "textSize", "orientation")
    private val types = listOf("TextView", "LinearLayout", "Button")

    private fun installCatalogs(catalogId: Int = 0x51A7) {
        MorphoCatalog.installAttributes(catalogId, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(catalogId, IntArray(types.size) { 1 + it }, types.toTypedArray())
    }

    @After
    fun cleanUp() {
        MorphoCatalog.clear()
    }

    private val tree =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            attributes = mapOf("orientation" to "vertical"),
            children =
                listOf(
                    LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "hi", "textSize" to 14f)),
                ),
        )

    @Test
    fun aVersionFiveDocumentStillDecodesToItsTree() {
        installCatalogs()
        val bytes = MorphoBinary.encode(tree)
        assertEquals(MorphoBinary.VERSION_WITH_IDS, bytes[4].toInt())
        assertFalse(PlanDocument.isPlan(bytes))
        assertNull(PlanDocument.decode(bytes))
        assertEquals(tree, MorphoBinary.decode(bytes))
    }

    @Test
    fun aVersionSixDocumentCarriesThePlanAndItsHeader() {
        installCatalogs()
        val compiled = BlueprintCompiler().compile(sampleTree(20))
        val bytes = PlanDocument.encode(compiled)
        assertEquals("MRPH", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals(MorphoBinary.VERSION_WITH_PLAN, bytes[4].toInt())
        assertTrue(PlanDocument.isPlan(bytes))
        val back = PlanDocument.decode(bytes)!!.roots.single()
        assertEquals(compiled.type, back.type)
        assertEquals(compiled.getAttrCount(), back.getAttrCount())
        println("PLANDOC nodes=${count(compiled)} bytes=${bytes.size}")
    }

    @Test
    fun variablesAndBindingsTravelInThePlanDocument() {
        installCatalogs()
        val compiled = BlueprintCompiler().compileWithBindings(sampleTree(2), mapOf("title" to "Hello"))
        val bytes = PlanDocument.encode(compiled.blueprint, compiled.dataVariables, compiled.bindings)
        val back = PlanDocument.decode(bytes)!!
        assertEquals(mapOf("title" to "Hello"), back.variables)
        assertEquals(compiled.bindings.keys, back.bindings.keys)
        for (path in compiled.bindings.keys) {
            assertEquals("$path bindings", compiled.bindings.getValue(path), back.bindings.getValue(path))
        }
        assertTrue("the sample declares bindings", back.bindings.values.any { it.isNotEmpty() })
    }

    @Test
    fun aLayoutWithNoVariablesOrBindingsPaysOneZeroByte() {
        installCatalogs()
        val compiled = BlueprintCompiler().compile(sampleTree(20))
        val plan = PlanCodec.encode(listOf(compiled))
        val plain = PlanDocument.encode(compiled)
        // header + the plan-length varint + the plan + one tail-bits byte saying nothing follows.
        assertEquals(varintSize(plan.size) + 1, plain.size - PlanDocument.HEADER_BYTES - plan.size)
        assertEquals("the tail-bits byte says no sections follow", 0, plain.last().toInt())
        assertEquals(compiled.getAttrCount(), PlanDocument.decode(plain)!!.roots.single().getAttrCount())
        val withVars = PlanDocument.encode(compiled, mapOf("a" to "b"))
        assertTrue("a variable costs bytes", withVars.size > plain.size)
        assertEquals(mapOf("a" to "b"), PlanDocument.decode(withVars)!!.variables)
    }

    @Test
    fun aTreeDocumentIsNotMistakenForAPlan() {
        val bytes = MorphoBinary.encode(sampleTree(2))
        assertFalse(PlanDocument.isPlan(bytes))
        assertNull(PlanDocument.decode(bytes))
    }

    @Test
    fun aPlanBuiltAgainstAnotherCatalogIsRefused() {
        installCatalogs(0x51A7)
        val bytes = PlanDocument.encode(BlueprintCompiler().compile(tree))
        MorphoCatalog.clear()
        installCatalogs(0x9999)
        val thrown = assertThrows(IllegalArgumentException::class.java) { PlanDocument.decode(bytes) }
        assertTrue(thrown.message!!.contains("different catalog"))
    }

    private fun varintSize(value: Int): Int {
        var n = value
        var size = 1
        while (n >= 0x80) {
            n = n ushr 7
            size++
        }
        return size
    }

    private fun count(bp: ViewBlueprint): Int = 1 + bp.children.sumOf { count(it) }
}
