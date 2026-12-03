package com.morpho.core.patch

import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ViewPatchBinaryTest {

    private val ops = listOf(
        ViewOp.Set("id:title", attrs = mapOf("text" to "Hello", "size" to 18, "alpha" to 0.5, "on" to true, "off" to false, "drop" to null), layoutParams = mapOf("layout_width" to "48dp")),
        ViewOp.Remove("#legacy_banner"),
        ViewOp.Replace("0/2", LayoutNode(type = "Button", id = "cta", attributes = mapOf("text" to "Go"), children = listOf(LayoutNode(type = "TextView", id = "inner")))),
        ViewOp.Set("root"),
    )

    @Test fun roundTripKeepsEveryOpAndValue() {
        val bytes = ViewPatchBinary.encode("home", ops)
        val (layout, decoded) = ViewPatchBinary.decode(bytes)
        assertEquals("home", layout)
        assertEquals(4, decoded.size)
        val set = decoded[0] as ViewOp.Set
        assertEquals("id:title", set.target)
        assertEquals(mapOf("text" to "Hello", "size" to 18, "alpha" to 0.5, "on" to true, "off" to false, "drop" to null), set.attrs)
        assertEquals(mapOf("layout_width" to "48dp"), set.layoutParams)
        assertEquals("#legacy_banner", (decoded[1] as ViewOp.Remove).target)
        val rep = decoded[2] as ViewOp.Replace
        assertEquals("0/2", rep.target)
        assertEquals("Button", rep.view.type)
        assertEquals("cta", rep.view.id)
        assertEquals(mapOf("text" to "Go"), rep.view.attributes)
        assertEquals("inner", rep.view.children!!.single().id)
        assertEquals("root", (decoded[3] as ViewOp.Set).target)
    }

    @Test fun nestedMapsAndListsRoundTrip() {
        val deep = listOf(ViewOp.Set("id:a", attrs = mapOf("style" to mapOf("corner" to 8, "states" to listOf("pressed", "checked", 1, true, null)))))
        val (_, decoded) = ViewPatchBinary.decode(ViewPatchBinary.encode("x", deep))
        assertEquals(deep[0].attrs, (decoded[0] as ViewOp.Set).attrs)
    }

    @Test fun longValuesKeepTheirType() {
        // The explicit <String, Any?> keeps the 42 an Int: with an inferred map type Kotlin would
        // coerce the literal to Long next to the 5_000_000_000L.
        val big = listOf(ViewOp.Set("id:a", attrs = mapOf<String, Any?>("n" to 5_000_000_000L, "i" to 42)))
        val (_, decoded) = ViewPatchBinary.decode(ViewPatchBinary.encode("x", big))
        val attrs = (decoded[0] as ViewOp.Set).attrs
        assertEquals(5_000_000_000L, attrs["n"])
        assertEquals(42, attrs["i"])
    }

    @Test fun emptyOpsAndEmptyLayoutNameRoundTrip() {
        val (layout, decoded) = ViewPatchBinary.decode(ViewPatchBinary.encode("", emptyList()))
        assertEquals("", layout)
        assertTrue(decoded.isEmpty())
    }

    @Test fun encodedBytesAreCompactNextToJson() {
        val bytes = ViewPatchBinary.encode("home", ops)
        assertTrue("MVP ${bytes.size} should stay small", bytes.size < 220)
    }

    @Test fun magicAndVersionDetection() {
        val bytes = ViewPatchBinary.encode("home", emptyList())
        assertTrue(ViewPatchBinary.isViewPatchBinary(bytes))
        assertFalse(ViewPatchBinary.isViewPatchBinary("[{\"op\":\"set\"}]".toByteArray()))
        assertFalse(ViewPatchBinary.isViewPatchBinary(byteArrayOf('M'.code.toByte(), 'V'.code.toByte(), 'P'.code.toByte(), 99)))
    }

    @Test fun badMagicTruncatedAndTrailingBytesAreRejected() {
        for (bad in listOf(
            byteArrayOf(1, 2, 3),
            "not mvp".toByteArray(),
            ViewPatchBinary.encode("home", ops).copyOf(7), // truncated
            ViewPatchBinary.encode("home", ops) + byteArrayOf(0), // trailing
        )) {
            try {
                ViewPatchBinary.decode(bad)
                fail("bad bytes must be rejected: ${bad.size}")
            } catch (e: com.morpho.core.parser.MorphoBinaryException) {
                // expected
            }
        }
    }
}
