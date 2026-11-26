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
}
