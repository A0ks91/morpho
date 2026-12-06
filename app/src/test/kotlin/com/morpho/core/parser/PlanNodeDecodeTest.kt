package com.morpho.core.parser

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The read path can produce [PlanNode]s instead of blueprints. Same bytes, so the two must agree on everything a node
 * exposes, and the plan node must be the smaller of the two to build.
 */
@RunWith(RobolectricTestRunner::class)
class PlanNodeDecodeTest {
    private val attributes = listOf("text", "textSize", "orientation")
    private val types = listOf("TextView", "LinearLayout", "Button")

    init {
        MorphoCatalog.installAttributes(0x51A7, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(0x51A7, IntArray(types.size) { 1 + it }, types.toTypedArray())
    }

    @After
    fun tearDown() {
        MorphoCatalog.clear()
    }

    private fun document(): ByteArray {
        // Built by hand rather than compiled, so the document holds the ids this test's catalog installed and both
        // decoders read the same bytes.
        val textId = MorphoCatalog.attributeId("text")
        val sizeId = MorphoCatalog.attributeId("textSize")
        val paddingId = MorphoCatalog.attributeId("orientation")
        fun label(
            id: String,
            text: String,
            size: String,
        ): ViewBlueprint =
            ViewBlueprint(
                type = "TextView",
                id = id,
                attrs =
                    android.util.SparseArray<Any?>().apply {
                        put(textId, text)
                        put(sizeId, size)
                    },
            )
        val root =
            ViewBlueprint(
                type = "LinearLayout",
                id = "root",
                attrs = android.util.SparseArray<Any?>().apply { put(paddingId, "vertical") },
                children = listOf(label("title", "Hello", "14sp"), label("subtitle", "World", "12sp")),
            )
        return PlanDocument.encode(root)
    }

    private fun walk(
        a: ViewFrame,
        b: ViewFrame,
    ) {
        assertEquals("type", a.type, b.type)
        assertEquals("id", a.id, b.id)
        assertEquals("flags", a.flags, b.flags)
        assertEquals("key count", a.attrKeys().sorted(), b.attrKeys().sorted())
        for (key in a.attrKeys()) {
            assertEquals("value of $key", a.attrValue(key), b.attrValue(key))
            assertEquals("tag of $key", a.hasAttr(key), b.hasAttr(key))
        }
        assertEquals("children", a.children.size, b.children.size)
        for (i in a.children.indices) walk(a.children[i], b.children[i])
    }

    @Test
    fun aPlanNodeCarriesEverythingABlueprintDoes() {
        val bytes = document()
        val blueprints = PlanDocument.decode(bytes)!!
        val nodes = PlanDocument.decodeNodes(bytes)!!
        assertEquals(blueprints.roots.size, nodes.size)
        for (i in blueprints.roots.indices) walk(blueprints.roots[i], nodes[i])
    }

    @Test
    fun aPlanNodeIsSmallerToBuild() {
        val bytes = document()
        repeat(50) {
            PlanDocument.decode(bytes)
            PlanDocument.decodeNodes(bytes)
        }
        var before = allocated()
        repeat(200) { PlanDocument.decode(bytes) }
        val blueprintBytes = (allocated() - before) / 200
        before = allocated()
        repeat(200) { PlanDocument.decodeNodes(bytes) }
        val planNodeBytes = (allocated() - before) / 200
        println("PLANNODE decode blueprint=${blueprintBytes}B planNode=${planNodeBytes}B")
        assertEquals("a plan node must not allocate more than a blueprint", true, planNodeBytes <= blueprintBytes)
    }

    private fun allocated(): Long {
        val bean = allocBean ?: return 0
        return bean.getThreadAllocatedBytes(Thread.currentThread().id)
    }

    private val allocBean: com.sun.management.ThreadMXBean? by lazy {
        val bean = java.lang.management.ManagementFactory.getThreadMXBean()
        val sun = bean as? com.sun.management.ThreadMXBean
        if (sun != null && sun.isThreadAllocatedMemorySupported) {
            if (!sun.isThreadAllocatedMemoryEnabled) sun.isThreadAllocatedMemoryEnabled = true
            sun
        } else {
            null
        }
    }
}
