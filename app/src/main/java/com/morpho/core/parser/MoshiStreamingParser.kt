package com.morpho.core.parser

import java.io.InputStream

import com.morpho.core.lifecycle.PersistenceMode
import java.util.HashMap

public class MoshiStreamingParser : LayoutParser {
    // No instance-level parse buffers: readViewNode recurses, so shared
    // buffers corrupt every tree deeper than two levels and make the parser
    // unsafe for the parallel prefetch path (review round 1 #1). Every node
    // builds its own local lists and maps.
    @Volatile
    private var dataBlock: DataBlock? = null

    public data class DataBlock(
        val imports: List<String> = emptyList(),
        val variables: Map<String, String> = emptyMap()
    )

    public fun getDataBlock(): DataBlock? = dataBlock

    override fun parse(inputStream: InputStream): LayoutNode {
        // Format detection: MRPH binary by its magic, JSON documents start with '{', anything else is MorphoML.
        val input = if (inputStream.markSupported()) inputStream else java.io.BufferedInputStream(inputStream)
        input.mark(8192)
        val head = ByteArray(5)
        val got = input.read(head)
        input.reset()
        if (MorphoBinary.isBinary(head, got)) {
            val (node, data) = MorphoBinary.decodeWithData(input.readBytes())
            dataBlock = data
            return node
        }
        input.mark(8192)
        var first = input.read()
        while (first == ' '.code || first == '\n'.code || first == '\r'.code || first == '\t'.code) first = input.read()
        input.reset()
        if (first == '<'.code) {
            // Android layout XML: imported on the fly (one streaming pass).
            dataBlock = null
            return com.morpho.tooling.AndroidXmlImporter.import(input).root
        }
        if (first != '{'.code) {
            dataBlock = null
            return MorphoMlParser().parse(input)
        }
        val scanner = JsonLayoutScanner(String(input.readBytes(), Charsets.UTF_8))
        val root = scanner.parseDocument()
        dataBlock = scanner.dataBlock
        return root
    }
}
