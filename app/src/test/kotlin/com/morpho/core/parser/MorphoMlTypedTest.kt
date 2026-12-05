package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The marked form: every value states where it goes and what type it is, and the parser reads
 * that instead of inferring it. The plain form stays the fallback for documents written by hand.
 */
class MorphoMlTypedTest {
    private val parser = MorphoMlParser()

    private fun tree(): LayoutNode =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            attributes = mapOf("orientation" to "vertical", "padding" to 16, "alpha" to 0.5f, "visible" to true, "textSize" to "18sp"),
            layoutParams = mapOf("width" to "match_parent", "weight" to 2),
            children =
                listOf(
                    LayoutNode(
                        type = "TextView",
                        attributes = mapOf("text" to "Hello world"),
                        bindings = mapOf("visibility" to "@{count > 0 ? 0 : 2}"),
                        interaction = mapOf("onClick" to ActionBinding("navigate", "detail")),
                        accessibility = AccessibilityMetadata(contentDescription = "Open detail"),
                    ),
                ),
        )

    @Test fun writerMarksEveryValue() {
        val marked = MorphoMlWriter.write(tree(), pretty = false)
        for (marker in listOf("is:root", "as:vertical", "ai:16", "af:0.5", "ab:true", "as:18sp", "ps:match_parent", "pi:2", "bs:\"", "es:navigate:detail", "ds:\"Open detail\"")) {
            assertTrue("$marker missing from $marked", marked.contains(marker))
        }
        assertTrue(marked, everyValueIsMarked(marked))
        val plain = MorphoMlWriter.write(tree(), pretty = false, typed = false)
        assertTrue(plain, !plain.contains("as:") && !plain.contains("ai:") && !everyValueIsMarked(plain))
    }

    @Test fun markedOutputRoundTrips() {
        val t = tree()
        assertEquals(t, parser.parse(MorphoMlWriter.write(t)))
        assertEquals(t, parser.parse(MorphoMlWriter.write(t, pretty = false)))
    }

    @Test fun markedTypesComeBackWithoutInference() {
        val t = parser.parse("Text(as:hello, padding=ai:7, alpha=af:1.5, visible=ab:false, elevation=ai:-9)")
        assertEquals("hello", t.attributes!!["text"])
        assertEquals(7, t.attributes!!["padding"])
        assertEquals(1.5f, t.attributes!!["alpha"])
        assertEquals(false, t.attributes!!["visible"])
        assertEquals(-9, t.attributes!!["elevation"])
    }

    @Test fun markedDestinationBeatsTheName() {
        // The value says where it goes, so an id-named argument marked as an attribute is an attribute.
        val t = parser.parse("Column(id=as:notAnId)")
        assertNull(t.id)
        assertEquals("notAnId", t.attributes!!["id"])
        val u = parser.parse("Column(padding=pi:4, width=as:match_parent)")
        assertEquals(4, u.layoutParams!!["padding"])
        assertEquals("match_parent", u.attributes!!["width"])
    }

    @Test fun markedValueThatDoesNotFitItsTypeFails() {
        assertTrue(errorOf("Text(ai:abc)").message!!, errorOf("Text(ai:abc)").message!!.contains("not a valid int"))
        assertTrue(errorOf("Text(af:x)").message!!.contains("not a valid float"))
        assertTrue(errorOf("Text(ab:maybe)").message!!.contains("not a valid bool"))
        assertTrue(errorOf("Text(ai:\"16\")").message!!.contains("quoted value is a string"))
        assertTrue(errorOf("Text(ai:)").message!!.contains("Expected a value"))
        assertTrue(errorOf("Text(ai:99999999999999)").message!!.contains("not a valid int"))
    }

    @Test fun unknownMarkerIsAnOrdinaryValue() {
        // Not a destination letter, so nothing is marked: the old reading applies and the value stays text.
        assertEquals("ax:12", parser.parse("Text(ax:12)").attributes!!["text"])
        assertEquals("zz:1", parser.parse("Text(zz:1)").attributes!!["text"])
        assertEquals("s:12", parser.parse("Text(s:12)").attributes!!["text"])
    }

    @Test fun plainDocumentsStillLoad() {
        val t =
            parser.parse(
                """
                Column(padding=16, width=match_parent, id=root) {
                  Text("Hello @{user.name}", size=18sp, color=#333333)
                  Row(weight=1) { Button("Go", onClick=navigate:detail) }
                }
                """.trimIndent(),
            )
        assertEquals("root", t.id)
        assertEquals(16, t.attributes!!["padding"])
        assertEquals("match_parent", t.layoutParams!!["width"])
        assertEquals("Hello @{user.name}", t.children!![0].bindings!!["text"])
        assertEquals(ActionBinding("navigate", "detail"), t.children!![1].children!![0].interaction!!["onClick"])
    }

    @Test fun markedAndPlainProduceTheSameTree() {
        for (cards in intArrayOf(1, 3)) {
            val t = com.morpho.bench.sampleTree(cards)
            assertEquals(t, parser.parse(MorphoMlWriter.write(t, pretty = false)))
            assertEquals(t, parser.parse(MorphoMlWriter.write(t, pretty = false, typed = false)))
        }
    }

    /** True when every argument value after '=' starts with a destination letter, a type letter and ':'. */
    private fun everyValueIsMarked(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '"') {
                i++
                while (i < text.length && text[i] != '"') {
                    if (text[i] == '\\') i++
                    i++
                }
                i++
                continue
            }
            if (c == '=') {
                if (i + 3 >= text.length) return false
                if (text[i + 1] !in "apebid" || text[i + 2] !in "sifb" || text[i + 3] != ':') return false
                i += 4
                continue
            }
            i++
        }
        return true
    }

    private fun errorOf(doc: String): MorphoMlException =
        try {
            parser.parse(doc)
            fail("should not parse: $doc")
            throw IllegalStateException()
        } catch (e: MorphoMlException) {
            e
        }

    @Test fun eventOptionsAndFocusOrderRoundTrip() {
        // Both used to have no MorphoML syntax, so writing a layout silently dropped them.
        val node =
            LayoutNode(
                type = "Button",
                attributes = mapOf("text" to "Go"),
                interaction =
                    mapOf(
                        "onClick" to
                            ActionBinding(
                                action = "navigate",
                                target = "detail",
                                debounceMs = 250,
                                preventDoubleTap = true,
                                doubleTapWindowMs = 300,
                                validator = "com.example.Valid",
                            ),
                    ),
                accessibility =
                    AccessibilityMetadata(
                        contentDescription = "Open detail",
                        nextFocusDown = "field2",
                        nextFocusUp = "field0",
                        nextFocusLeft = "left",
                        nextFocusRight = "right",
                        nextFocusForward = "next",
                    ),
            )
        for (typed in listOf(true, false)) {
            val text = MorphoMlWriter.write(node, pretty = false, typed = typed)
            assertEquals("typed=$typed: $text", node, parser.parse(text))
        }
    }
}
