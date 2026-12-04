package com.morpho.core.parser

import android.util.SparseArray
import com.morpho.core.render.Attr
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViewBlueprintTest {

    @Test
    fun `getAttr returns value for existing key`() {
        val bp = ViewBlueprint(
            type = "TextView",
            id = null,
            attrs = SparseArray<Any?>(1).apply { put(Attr.TEXT, "hello") }
        )
        assertEquals("hello", bp.getAttr(Attr.TEXT))
    }

    @Test
    fun `getAttr returns null for missing key`() {
        val bp = ViewBlueprint(
            type = "TextView",
            id = null,
            attrs = SparseArray<Any?>(1).apply { put(Attr.TEXT, "hello") }
        )
        assertNull(bp.getAttr(Attr.ALPHA))
    }

    @Test
    fun `getAttr returns null when value is actually null`() {
        val bp = ViewBlueprint(
            type = "View",
            id = null,
            attrs = SparseArray<Any?>(1).apply { put(Attr.VISIBILITY, null) }
        )
        // getAttr should return null for null values too (not confusing with missing)
        assertNull(bp.getAttr(Attr.VISIBILITY))
    }

    @Test
    fun `hasAttr returns correct results`() {
        val bp = ViewBlueprint(
            type = "View",
            id = null,
            attrs = SparseArray<Any?>(2).apply {
                put(Attr.VISIBILITY, 0)
                put(Attr.TEXT, "hi")
            }
        )
        assertTrue(bp.hasAttr(Attr.VISIBILITY))
        assertTrue(bp.hasAttr(Attr.TEXT))
        assertFalse(bp.hasAttr(Attr.ALPHA))
    }

    @Test
    fun `setAttr updates value`() {
        val bp = ViewBlueprint(type = "View", id = null)
        bp.setAttr(Attr.VISIBILITY, 1)
        assertEquals(1, bp.getAttr(Attr.VISIBILITY))
    }

    @Test
    fun `removeAttr removes and returns old value`() {
        val bp = ViewBlueprint(
            type = "View",
            id = null,
            attrs = SparseArray<Any?>(1).apply { put(Attr.TEXT, "hello") }
        )
        val removed = bp.removeAttr(Attr.TEXT)
        assertEquals("hello", removed)
        assertNull(bp.getAttr(Attr.TEXT))
    }

    @Test
    fun `removeAttr returns null for missing key`() {
        val bp = ViewBlueprint(type = "View", id = null)
        assertNull(bp.removeAttr(999))
    }

    @Test
    fun `getAttrCount returns correct count`() {
        val bp = ViewBlueprint(
            type = "View",
            id = null,
            attrs = SparseArray<Any?>(3).apply {
                put(1, 0); put(2, 0f); put(3, true)
            }
        )
        assertEquals(3, bp.getAttrCount())
    }

    @Test
    fun `flags are properly packed`() {
        val bp = ViewBlueprint(
            type = "View", id = null,
            flags = (1 and 0x1) or ((2 and 0x3) shl 2)
        )
        assertTrue(bp.isFocusable())
        assertFalse(bp.isClickable())
        assertEquals(2, bp.getVisibility()) // flags shr 2 and 0x3 = 2 (GONE)
    }

    @Test
    fun `deepCopy creates independent copy`() {
        val bp = ViewBlueprint(
            type = "TextView",
            id = null,
            attrs = SparseArray<Any?>(1).apply { put(Attr.TEXT, "hello") }
        )
        val copy = bp.deepCopy()
        assertEquals(bp.type, copy.type)
        assertEquals("hello", copy.getAttr(Attr.TEXT))
        // Modify original, copy should not change
        bp.setAttr(Attr.TEXT, "world")
        assertEquals("hello", copy.getAttr(Attr.TEXT))
    }

    @Test
    fun `interaction lookup works`() {
        val bp = ViewBlueprint(
            type = "Button",
            id = null,
            interactKeys = intArrayOf(Attr.ON_CLICK),
            interactActions = arrayOf(ActionBinding("navigate"))
        )
        val binding = bp.getInteraction(Attr.ON_CLICK)
        assertNotNull(binding)
        assertEquals("navigate", binding!!.action)
        assertNull(bp.getInteraction(Attr.ON_LONG_CLICK))
    }

    @Test
    fun `accessibility lookup works`() {
        val bp = ViewBlueprint(
            type = "View",
            id = null,
            accessKeys = intArrayOf(Attr.CONTENT_DESCRIPTION),
            accessValues = arrayOf("Hello world")
        )
        assertEquals("Hello world", bp.getAccess(Attr.CONTENT_DESCRIPTION))
    }

    private fun compiled(attributes: Map<String, Any>): ViewBlueprint =
        BlueprintCompiler().compile(LayoutNode(type = "TextView", id = "t", attributes = attributes))

    @Test
    fun `blueprints differing only in a string attribute are not equal`() {
        // The packed store holds numbers only, so it used to make these compare equal and an
        // incremental reload skipped the changed text.
        val one = compiled(mapOf("textSize" to "16sp", "text" to "one"))
        val two = compiled(mapOf("textSize" to "16sp", "text" to "two"))
        assertNotNull(one.packedAttrs)
        assertNotNull(two.packedAttrs)
        assertEquals(one.packedAttrs, two.packedAttrs)
        assertNotEquals(one, two)
    }

    @Test
    fun `blueprints with the same attributes are equal and hash alike`() {
        val a = compiled(mapOf("textSize" to "16sp", "text" to "same"))
        val b = compiled(mapOf("textSize" to "16sp", "text" to "same"))
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }
}
