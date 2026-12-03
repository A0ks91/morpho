package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * Deeply nested layouts (for example hostile server-driven content) must fail
 * with a clean parse error, not a StackOverflowError (review round 4 F1).
 */
class ParserDepthLimitTest {

    private fun jsonLayout(depth: Int): String {
        val sb = StringBuilder("{\"version\":1,\"root\":")
        repeat(depth) { sb.append("{\"type\":\"LinearLayout\",\"children\":[") }
        sb.append("{\"type\":\"TextView\"}")
        repeat(depth) { sb.append("]}") }
        return sb.append('}').toString()
    }

    private fun mlLayout(depth: Int): String {
        val sb = StringBuilder()
        repeat(depth) { sb.append("LinearLayout { ") }
        sb.append("Text(\"x\")")
        repeat(depth) { sb.append(" }") }
        return sb.toString()
    }

    private fun binaryLayout(depth: Int): ByteArray {
        var node = LayoutNode(type = "TextView")
        repeat(depth) { node = LayoutNode(type = "LinearLayout", children = listOf(node)) }
        return MorphoBinary.encode(node)
    }

    @Test
    fun jsonWithinLimitParses() {
        val root = MoshiStreamingParser().parse(ByteArrayInputStream(jsonLayout(150).toByteArray()))
        assertEquals("LinearLayout", root.type)
    }

    @Test
    fun jsonBeyondLimitFailsCleanly() {
        try {
            MoshiStreamingParser().parse(ByteArrayInputStream(jsonLayout(1000).toByteArray()))
            fail("expected a parse error")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message, e.message!!.contains("deep"))
        }
    }

    @Test
    fun jsonDeeplyNestedSkippedValueFailsCleanly() {
        val sb = StringBuilder("{\"version\":1,\"unknown\":")
        repeat(1000) { sb.append('[') }
        repeat(1000) { sb.append(']') }
        sb.append(",\"root\":{\"type\":\"TextView\"}}")
        try {
            MoshiStreamingParser().parse(ByteArrayInputStream(sb.toString().toByteArray()))
            fail("expected a parse error")
        } catch (e: com.morpho.core.error.MorphoParseException) {
            assertTrue(e.message, e.message!!.contains("deep"))
        }
    }

    @Test
    fun morphoMlWithinLimitParses() {
        val root = MorphoMlParser().parse(mlLayout(150))
        assertEquals("LinearLayout", root.type)
    }

    @Test
    fun morphoMlBeyondLimitFailsCleanly() {
        try {
            MorphoMlParser().parse(mlLayout(1000))
            fail("expected a parse error")
        } catch (e: MorphoMlException) {
            assertTrue(e.message, e.message!!.contains("deep"))
        }
    }

    @Test
    fun binaryWithinLimitParses() {
        val root = MorphoBufferReader(binaryLayout(150)).readRoot()
        assertEquals("LinearLayout", root.type)
    }

    @Test
    fun binaryBeyondLimitFailsCleanly() {
        try {
            MorphoBufferReader(binaryLayout(1000)).readRoot()
            fail("expected a parse error")
        } catch (e: MorphoBinaryException) {
            assertTrue(e.message, e.message!!.contains("deep"))
        }
    }
}
