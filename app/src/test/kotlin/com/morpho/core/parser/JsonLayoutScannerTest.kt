package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class JsonLayoutScannerTest {
    private fun parse(json: String) = MoshiStreamingParser().parse(json.byteInputStream())

    @Test fun numbersKeepTheirType() {
        val n = parse("""{"root":{"type":"View","attributes":{"i":16,"neg":-3,"big":3000000000,"f":1.5,"whole":2.0,"exp":1e2,"b":true,"s":"x"}}}""")
        val a = n.attributes!!
        assertEquals(16, a["i"]); assertEquals(-3, a["neg"])
        assertEquals(3000000000L, a["big"])
        assertEquals(1.5f, a["f"]); assertEquals(2, a["whole"]); assertEquals(100, a["exp"])
        assertEquals(true, a["b"]); assertEquals("x", a["s"])
    }

    @Test fun escapesAndUnicode() {
        val n = parse("{\"root\":{\"type\":\"TextView\",\"attributes\":{\"text\":\"a\\n\\\"q\\\" \\u00e9 \\\\ \u0627\"}}}")
        assertEquals("a\n\"q\" \u00e9 \\ \u0627", n.attributes!!["text"])
    }

    @Test fun nullsAreDroppedAndUnknownKeysSkipped() {
        val n = parse("""{"version":2,"extra":{"a":[1,{"b":null}]},"root":{"type":"V","zzz":[1,2],"attributes":{"a":null,"l":[1,null,"x"],"m":{"k":1}}}}""")
        assertNull(n.attributes!!["a"])
        assertEquals(listOf<Any?>(1, "x"), n.attributes!!["l"])
        assertEquals(mapOf("k" to 1), n.attributes!!["m"])
    }

    @Test fun fullNodeAndDataBlock() {
        val p = MoshiStreamingParser()
        val n = p.parse("""{"data":{"imports":["a.B"],"variables":{"x":"1"}},"root":{"type":"LinearLayout","id":"r","persistence":"transient","focusable":true,"touchMode":"consume",
          "interaction":{"onClick":{"action":"go","target":"t","debounceMs":300,"preventDoubleTap":true}},
          "accessibility":{"contentDescription":"d"},"bindings":{"text":"@{x}"},
          "children":[{"type":"View"}]}}""".byteInputStream())
        assertEquals("r", n.id); assertEquals(true, n.focusable)
        assertEquals(300, n.interaction!!["onClick"]!!.debounceMs)
        assertEquals("d", n.accessibility!!.contentDescription)
        assertEquals("@{x}", n.bindings!!["text"])
        assertEquals(1, n.children!!.size)
        assertEquals(listOf("a.B"), p.getDataBlock()!!.imports)
        assertEquals(mapOf("x" to "1"), p.getDataBlock()!!.variables)
    }

    @Test fun malformedInputFailsClearly() {
        for (bad in listOf("""{"root":{"type":"V"""", """{"root":{"attributes":{}}}""", """{"version":1}""", """{"root":{"type":"V","attributes":{"a":tru}}}""")) {
            try { parse(bad); fail("accepted: $bad") } catch (e: com.morpho.core.error.MorphoParseException) { assertTrue(e.message!!.isNotEmpty()) }
        }
    }

    @Test fun documentNameIsReadOntoTheRoot() {
        val n = parse("""{"version":1,"name":"home","root":{"type":"TextView"}}""")
        assertEquals("home", n.name)
    }

    @Test fun documentNameAfterTheRootStillApplies() {
        val n = parse("""{"root":{"type":"TextView"},"name":"late"}""")
        assertEquals("late", n.name)
    }

    @Test fun aNonStringDocumentNameFails() {
        try {
            parse("""{"name":5,"root":{"type":"TextView"}}""")
            fail("a numeric document name must not parse")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message!!.contains("'name' must be a string"))
        }
    }

    @Test fun layoutsWithoutANameHaveNone() {
        assertNull(parse("""{"root":{"type":"TextView"}}""").name)
    }
}
