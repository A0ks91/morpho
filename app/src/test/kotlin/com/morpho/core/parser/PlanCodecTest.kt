package com.morpho.core.parser

import com.morpho.bench.sampleTree
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The plan format has to hand back the node it was written from: same type, same attributes with the same types,
 * same params, same children, same interactions. Anything it cannot carry it must refuse, not drop.
 */
@RunWith(RobolectricTestRunner::class)
class PlanCodecTest {
    private val attributes = listOf("text", "textSize", "orientation", "padding", "background", "marginBottom")
    private val types = listOf("LinearLayout", "TextView", "Button")

    private fun installCatalogs(catalogId: Int = 0x51A7) {
        MorphoCatalog.installAttributes(catalogId, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(catalogId, IntArray(types.size) { 1 + it }, types.toTypedArray())
    }

    @After
    fun cleanUp() {
        MorphoCatalog.clear()
    }

    private fun sameNode(
        a: ViewBlueprint,
        b: ViewBlueprint,
    ) {
        assertEquals("type", a.type, b.type)
        assertEquals("id", a.id, b.id)
        assertEquals("persistence", a.persistence, b.persistence)
        assertEquals("attr count of ${a.id}", a.getAttrCount(), b.getAttrCount())
        val keys = a.attrKeys()
        for (k in keys) {
            assertEquals("attr $k of ${a.id}", a.attrValue(k), b.attrValue(k))
            assertTrue("attr $k of ${a.id} is present", b.hasAttr(k))
        }
        assertEquals("params of ${a.id}", a.layoutParams.width, b.layoutParams.width)
        assertEquals("params of ${a.id}", a.layoutParams.height, b.layoutParams.height)
        assertEquals("margins of ${a.id}", a.layoutParams.margins, b.layoutParams.margins)
        assertEquals("gravity of ${a.id}", a.layoutParams.gravity, b.layoutParams.gravity)
        assertEquals("interactions of ${a.id}", a.interactKeys.toList(), b.interactKeys.toList())
        assertEquals("accessibility of ${a.id}", a.accessKeys.toList(), b.accessKeys.toList())
        assertEquals("children of ${a.id}", a.children.size, b.children.size)
        for (i in a.children.indices) sameNode(a.children[i], b.children[i])
    }

    @Test
    fun aCompiledPlanRoundTripsNodeForNode() {
        installCatalogs()
        val compiled = BlueprintCompiler().compile(sampleTree(20))
        val back = PlanCodec.decodeOne(PlanCodec.encode(compiled))
        sameNode(compiled, back)
        assertEquals("121 nodes", 121, count(back))
    }

    @Test
    fun thePlanIsSmallerThanTheTreeDocument() {
        installCatalogs()
        val tree = sampleTree(20)
        val plan = PlanCodec.encode(BlueprintCompiler().compile(tree))
        val treeBytes = MorphoBinary.encode(tree)
        println("PLANCODEC nodes=${count(BlueprintCompiler().compile(tree))} plan=${plan.size}B tree=${treeBytes.size}B")
        assertTrue("a plan of ${plan.size}B should not exceed the tree document of ${treeBytes.size}B", plan.size <= treeBytes.size)
    }

    @Test
    fun aNodeWithoutACatalogTypeIsWrittenByName() {
        // No catalog installed: every type goes out as a literal, and still comes back whole.
        val compiled = BlueprintCompiler().compile(sampleTree(1))
        val back = PlanCodec.decodeOne(PlanCodec.encode(compiled))
        assertEquals(compiled.type, back.type)
        assertEquals(count(compiled), count(back))
    }

    @Test
    fun aValueThatCannotBeCarriedIsRefused() {
        val bp =
            ViewBlueprint(
                type = "TextView",
                id = "t",
                attrs = android.util.SparseArray<Any?>().apply { put(1, listOf("not", "a", "scalar")) },
            )
        val thrown = org.junit.Assert.assertThrows(IllegalArgumentException::class.java) { PlanCodec.encode(bp) }
        assertTrue(thrown.message!!.contains("cannot carry"))
    }

    private fun count(bp: ViewBlueprint): Int = 1 + bp.children.sumOf { count(it) }
}
