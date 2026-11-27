package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Test

/** Small authoring slips must not break a layout: comments and trailing commas are tolerated. */
class JsonLenientTest {
    private fun parse(s: String) = MoshiStreamingParser().parse(s.byteInputStream())

    @Test fun trailingCommasAreTolerated() {
        val n = parse("""{"root":{"type":"LinearLayout","children":[{"type":"TextView","text":"a",},],},}""")
        assertEquals(1, n.children!!.size)
    }

    @Test fun lineAndBlockCommentsAreTolerated() {
        val n = parse("// hi\n{ /* c */ \"root\":{\"type\":\"TextView\", // x\n \"text\":\"a\" } }")
        assertEquals("TextView", n.type)
    }
}
