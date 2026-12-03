package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@Suppress("UNNECESSARY_NOT_NULL_ASSERTION")
class MorphoMlTest {
    private val parser = MorphoMlParser()

    private val sample = """
        // a screen
        Column(padding=16, width=match_parent, id=root) {
          Text("Hello @{user.name}", size=18sp, color=#333333)
          Row(weight=1) {
            Button("Go", onClick=navigate:detail, contentDescription="Open detail")
            Text(count, visible=true, alpha=0.5)
          }
        }
    """.trimIndent()

    @Test fun parsesStructureAndRoutesArguments() {
        val root = parser.parse(sample)
        assertEquals("LinearLayout", root.type)
        assertEquals("root", root.id)
        assertEquals("vertical", root.attributes!!["orientation"])
        assertEquals(16, root.attributes!!["padding"])
        assertEquals("match_parent", root.layoutParams!!["width"])
        val text = root.children!![0]
        assertEquals("TextView", text.type)
        assertEquals("Hello @{user.name}", text.bindings!!["text"])
        assertNull(text.attributes!!["text"])
        assertEquals("18sp", text.attributes!!["textSize"])
        assertEquals("#333333", text.attributes!!["textColor"])
        val row = root.children!![1]
        assertEquals("horizontal", row.attributes!!["orientation"])
        assertEquals(1, row.layoutParams!!["weight"])
        val button = row.children!![0]
        assertEquals(ActionBinding("navigate", "detail"), button.interaction!!["onClick"])
        assertEquals("Open detail", button.accessibility!!.contentDescription)
        val count = row.children!![1]
        assertEquals("count", count.attributes!!["text"])
        assertEquals(true, count.attributes!!["visible"])
        assertEquals(0.5f, count.attributes!!["alpha"])
    }

    @Test fun roundTripsThroughTheWriter() {
        val tree = parser.parse(sample)
        assertEquals(tree, parser.parse(MorphoMlWriter.write(tree)))
        assertEquals(tree, parser.parse(MorphoMlWriter.write(tree, pretty = false)))
    }

    @Test fun stringsThatLookLikeNumbersStayStrings() {
        val tree = parser.parse("""Text("16", hint="true", id="7")""")
        assertEquals(tree, parser.parse(MorphoMlWriter.write(tree)))
        assertEquals("16", tree.attributes!!["text"])
    }

    @Test fun escapesAndBindingsWithSpaces() {
        val tree = parser.parse("""Text("a \"q\"\nb", visibility=@{count > 0 ? 0 : 2})""")
        assertEquals("a \"q\"\nb", tree.attributes!!["text"])
        assertEquals("@{count > 0 ? 0 : 2}", tree.bindings!!["visibility"])
        assertEquals(tree, parser.parse(MorphoMlWriter.write(tree)))
    }

    private fun errorOf(src: String): MorphoMlException = try {
        parser.parse(src); fail("should not parse: $src"); throw IllegalStateException()
    } catch (e: MorphoMlException) { e }

    @Test fun reportsLineAndColumn() {
        val e = errorOf("Column {\n  Text(\"x\"\n}")
        assertTrue(e.message!!, e.line >= 2)
        assertEquals(1, errorOf("").line)
        assertTrue(errorOf("Column { Text(\"x\")").message!!.contains("Missing '}'"))
        assertTrue(errorOf("Text(\"abc)").message!!.contains("Unterminated"))
        assertTrue(errorOf("Text(a, b)").message!!.contains("first argument"))
        assertTrue(errorOf("Text() Text()").message!!.contains("after the root"))
    }

    @Test fun enginePathDetectsTheFormat() {
        val viaJsonParser = MoshiStreamingParser()
        val node = viaJsonParser.parse("  \n Column(padding=4)".byteInputStream())
        assertEquals("LinearLayout", node.type)
        val json = viaJsonParser.parse("""{"version":1,"root":{"type":"TextView"}}""".byteInputStream())
        assertEquals("TextView", json.type)
    }

    @Test fun typedLiteralsAreExplicitAndUntypedKeepsCoercion() {
        val root = parser.parse("Text(a=str:12, b=int:7, c=float:2, d=bool:true, e=12, f=1.5, g=true, h=str:true)")
        val a = root.attributes!!
        assertEquals("12", a["a"])
        assertEquals(7, a["b"])
        assertEquals(2.0f, a["c"])
        assertEquals(true, a["d"])
        assertEquals(12, a["e"])
        assertEquals(1.5f, a["f"])
        assertEquals(true, a["g"])
        assertEquals("true", a["h"])
    }

    @Test fun badTypedLiteralFailsWithAClearMessage() {
        try { parser.parse("Text(a=int:abc)"); fail("expected failure") }
        catch (e: Exception) { assertTrue(e.message!!.contains("int")) }
    }

    @Test fun textThatLooksLikeATypedLiteralRoundTrips() {
        val tree = LayoutNode(type = "TextView", attributes = mapOf("text" to "int:5", "hint" to "str:x", "tag" to "bool:true", "label" to "float:1.5"))
        assertEquals(tree, parser.parse(MorphoMlWriter.write(tree)))
    }

    @Test fun documentNameDirectiveNamesTheRoot() {
        val root = parser.parse("@name home\nColumn { Text(\"Hi\") }")
        assertEquals("home", root.name)
        assertEquals("LinearLayout", root.type) // Column maps to LinearLayout
    }

    @Test fun documentNameAcceptsAQuotedValueAndComments() {
        val root = parser.parse("// c\n@name \"my home\" // trailing\nText(\"Hi\")")
        assertEquals("my home", root.name)
    }

    @Test fun documentNameDeclaredTwiceFails() {
        try {
            parser.parse("@name a\n@name b\nText(\"Hi\")")
            fail("two @name directives must not parse")
        } catch (e: MorphoMlException) {
            assertTrue(e.message!!.contains("twice"))
        }
    }

    @Test fun unknownDirectiveFails() {
        try {
            parser.parse("@version 2\nText(\"Hi\")")
            fail("an unknown directive must not parse")
        } catch (e: MorphoMlException) {
            assertTrue(e.message!!.contains("@version"))
        }
    }

    @Test fun documentNameRoundTripsThroughTheWriter() {
        val root = parser.parse("@name home\nColumn { Text(\"Hi\", size=18sp) }")
        val again = parser.parse(MorphoMlWriter.write(root))
        assertEquals(root, again)
        assertEquals("home", again.name)
    }

    @Test fun documentNameMatchesTheJsonDocumentName() {
        // The same layout named in MorphoML and in JSON carries the same patch identity.
        val fromMml = parser.parse("@name home\nText(\"Hi\")")
        val fromJson = MoshiStreamingParser().parse("""{"name":"home","root":{"type":"TextView","attributes":{"text":"Hi"}}}""".byteInputStream())
        assertEquals(fromJson.name, fromMml.name)
    }
}
