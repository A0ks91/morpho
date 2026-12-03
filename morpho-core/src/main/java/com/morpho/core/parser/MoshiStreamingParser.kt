package com.morpho.core.parser

import java.io.InputStream

public class MoshiStreamingParser : LayoutParser {
    // No instance-level parse buffers: readViewNode recurses, so shared
    // buffers corrupt every tree deeper than two levels and make the parser
    // unsafe for the parallel prefetch path (review round 1 #1). Every node
    // builds its own local lists and maps.
    @Volatile
    private var dataBlock: DataBlock? = null

    public data class DataBlock(
        val imports: List<String> = emptyList(),
        val variables: Map<String, String> = emptyMap(),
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
        // A UTF-8 BOM must not poison format detection (it used to route a
        // BOM'd JSON document into the MorphoML parser, which choked on it).
        input.mark(3)
        if (input.read() == 0xEF) {
            if (input.read() != 0xBB || input.read() != 0xBF) input.reset()
        } else {
            input.reset()
        }
        // Skip whitespace one byte at a time, marking each step, then back up
        // exactly one byte so the chosen parser sees its first real token.
        var first: Int
        while (true) {
            input.mark(1)
            first = input.read()
            if (first == ' '.code || first == '\n'.code || first == '\r'.code || first == '\t'.code) continue
            break
        }
        input.reset()
        if (first == '/'.code) {
            // Leading comments: a JSON document may start with // or /* */ before its '{'.
            // (MorphoML also allows // comments, but its first real token is never '{'.)
            val bytes = input.readBytes()
            val text = String(bytes, Charsets.UTF_8)
            var i = 0
            while (i < text.length) {
                val ch = text[i]
                if (ch.isWhitespace()) {
                    i++
                } else if (text.startsWith("//", i)) {
                    while (i < text.length && text[i] != '\n') i++
                } else if (text.startsWith("/*", i)) {
                    val e = text.indexOf("*/", i + 2)
                    i = if (e < 0) text.length else e + 2
                } else {
                    break
                }
            }
            if (i < text.length && text[i] == '{') {
                val scanner = JsonLayoutScanner(text)
                val root = scanner.parseDocument()
                dataBlock = scanner.dataBlock
                return root
            }
            dataBlock = null
            return MorphoMlParser().parse(text)
        }
        if (first == '<'.code) {
            // Android layout XML: imported on the fly (one streaming pass).
            dataBlock = null
            val xml = String(input.readBytes(), Charsets.UTF_8)
            return com.morpho.tooling.AndroidXmlImporter
                .import(xml, typed = com.morpho.tooling.AndroidXmlImporter.looksTyped(xml))
                .root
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
