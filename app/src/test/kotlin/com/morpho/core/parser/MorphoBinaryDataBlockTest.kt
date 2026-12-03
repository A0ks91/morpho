package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MorphoBinaryDataBlockTest {
    private val node = LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "hi"))

    @Test fun dataBlockRoundTrips() {
        val data = MoshiStreamingParser.DataBlock(listOf("com.example.Vm"), mapOf("count" to "int", "title" to "string"))
        val (n, d) = MorphoBinary.decodeWithData(MorphoBinary.encode(node, data))
        assertEquals(node, n)
        assertEquals(data, d)
    }

    @Test fun withoutDataStaysVersion2() {
        val bytes = MorphoBinary.encode(node, null)
        assertEquals(MorphoBinary.VERSION, bytes[4].toInt())
        assertNull(MorphoBinary.decodeWithData(bytes).second)
        assertEquals(node, MorphoBinary.decode(bytes))
    }

    @Test fun plainDecodeStillReadsVersion3() {
        val data = MoshiStreamingParser.DataBlock(emptyList(), mapOf("a" to "int"))
        assertEquals(node, MorphoBinary.decode(MorphoBinary.encode(node, data)))
    }

    @Test fun parserExposesDataBlockFromBinary() {
        val data = MoshiStreamingParser.DataBlock(emptyList(), mapOf("a" to "int"))
        val p = MoshiStreamingParser()
        p.parse(MorphoBinary.encode(node, data).inputStream())
        assertEquals(data, p.getDataBlock())
    }

    @Test fun documentNameRoundTrips() {
        val named = LayoutNode(type = "LinearLayout", name = "home", children = listOf(LayoutNode(type = "TextView")))
        val bytes = MorphoBinary.encode(named, null)
        assertEquals(MorphoBinary.VERSION_WITH_NAME, bytes[4].toInt())
        val (n, d) = MorphoBinary.decodeWithData(bytes)
        assertEquals(named, n)
        assertEquals("home", n.name)
        assertNull(d) // a named layout without a data block reads as no data block
    }

    @Test fun documentNameAndDataBlockRoundTripTogether() {
        val data = MoshiStreamingParser.DataBlock(listOf("com.example.Vm"), mapOf("count" to "int"))
        val named = LayoutNode(type = "TextView", name = "home", attributes = mapOf("text" to "hi"))
        val bytes = MorphoBinary.encode(named, data)
        assertEquals(MorphoBinary.VERSION_WITH_NAME, bytes[4].toInt())
        val (n, d) = MorphoBinary.decodeWithData(bytes)
        assertEquals(named, n)
        assertEquals(data, d)
    }

    @Test fun namedLayoutParsesThroughTheStreamingParser() {
        val named = LayoutNode(type = "TextView", name = "home")
        val n = MoshiStreamingParser().parse(MorphoBinary.encode(named, null).inputStream())
        assertEquals("home", n.name)
    }
}
