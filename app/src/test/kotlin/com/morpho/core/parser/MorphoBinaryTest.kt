package com.morpho.core.parser

import com.morpho.core.lifecycle.PersistenceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MorphoBinaryTest {
    private val full = LayoutNode(
        type = "LinearLayout", id = "root", persistence = PersistenceMode.PERSISTENT,
        attributes = mapOf("padding" to 16, "alpha" to 0.5f, "big" to 5_000_000_000L, "d" to 1.25, "neg" to -7,
            "on" to true, "off" to false, "text" to "héllo ☃", "list" to listOf(1, "a", listOf(2)), "map" to mapOf("k" to "v")),
        layoutParams = mapOf("width" to "match_parent", "weight" to 1),
        children = listOf(LayoutNode("TextView", bindings = mapOf("text" to "Hi @{user.name}")), LayoutNode("View")),
        interaction = mapOf("onClick" to ActionBinding("navigate", "detail", 300, true, 500, "v")),
        accessibility = AccessibilityMetadata("desc", "down", null, "left", null, "fwd"),
        focusable = false, touchMode = TouchMode.INTERCEPT, bindings = mapOf("visibility" to "@{a ? 0 : 2}")
    )

    @Test fun roundTripsEveryField() {
        assertEquals(full, MorphoBinary.decode(MorphoBinary.encode(full)))
    }

    @Test fun unsupportedValueTypeFailsClearly() {
        val node = LayoutNode("View", attributes = mapOf("bad" to java.util.Date(0)))
        try {
            MorphoBinary.encode(node)
            fail("encoding an unsupported value type must throw")
        } catch (e: MorphoBinaryException) {
            assertTrue(e.message!!.contains("java.util.Date"))
        }
    }

    @Test fun morphoMlToBinaryToNode() {
        val src = "Column(padding=16) { Text(\"Hello @{user.name}\", size=18sp) Button(\"Go\", onClick=navigate:detail) }"
        val node = MorphoMlParser().parse(src)
        assertEquals(node, MorphoBinaryParser().parse(MorphoBinary.encode(node).inputStream()))
    }

    @Test fun repeatedStringsAreStoredOnce() {
        val kids = (0 until 50).map { LayoutNode("TextView", attributes = mapOf("text" to "same long string value")) }
        val bytes = MorphoBinary.encode(LayoutNode("LinearLayout", children = kids))
        assertEquals(1, String(bytes, Charsets.ISO_8859_1).windowed(22).count { it == "same long string value" })
    }

    @Test fun engineParserDetectsBinary() {
        val node = LayoutNode("TextView", attributes = mapOf("text" to "x"))
        assertEquals(node, MoshiStreamingParser().parse(MorphoBinary.encode(node).inputStream()))
    }

    @Test fun corruptInputFailsCleanly() {
        val good = MorphoBinary.encode(full)
        for (cut in listOf(0, 3, 5, 9, good.size / 2, good.size - 1)) {
            try { MorphoBinary.decode(good.copyOf(cut)); fail("cut $cut should fail") } catch (e: MorphoBinaryException) { }
        }
        try { MorphoBinary.decode(good + byteArrayOf(0)); fail() } catch (e: MorphoBinaryException) { }
        val rnd = java.util.Random(1)
        repeat(300) {
            val junk = good.copyOf().also { for (k in 0 until 3) it[5 + rnd.nextInt(it.size - 5)] = rnd.nextInt().toByte() }
            try { MorphoBinary.decode(junk) } catch (e: MorphoBinaryException) { } // must never throw anything else
        }
    }

    @Test fun smallerThanJsonForTypicalLayouts() {
        val kids = (0 until 30).map { LayoutNode("TextView", attributes = mapOf("text" to "Item $it", "textSize" to "14sp", "padding" to 8)) }
        val tree = LayoutNode("LinearLayout", attributes = mapOf("orientation" to "vertical"), children = kids)
        val bin = MorphoBinary.encode(tree).size
        val text = MorphoMlWriter.write(tree, pretty = false).length
        assertTrue("binary $bin vs text $text", bin < text)
    }
}
