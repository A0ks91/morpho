package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Format detection skips leading whitespace before the first token
 * (spaces, tabs, CR/LF), MorphoML may also open with a // comment,
 * and a UTF-8 BOM must not poison detection (user-reported question).
 */
class FormatDetectionTest {
    private val json = """{"version":1,"root":{"type":"TextView","attributes":{"text":"hi"}}}"""
    private val ml = "Text(\"hi\")"

    private fun parse(bytes: ByteArray): LayoutNode = MoshiStreamingParser().parse(bytes.inputStream())

    @Test fun jsonWithLeadingSpacesTabsNewlines() {
        assertEquals("TextView", parse("  \t \r\n\r\n$json".toByteArray()).type)
    }

    @Test fun morphoMlWithLeadingWhitespace() {
        assertEquals("TextView", parse("\n  \t $ml".toByteArray()).type)
    }

    @Test fun morphoMlWithLeadingComment() {
        assertEquals("TextView", parse("// a comment\n// another\n$ml".toByteArray()).type)
    }

    @Test fun jsonWithUtf8Bom() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals("TextView", parse(bom + json.toByteArray()).type)
    }

    @Test fun morphoMlWithUtf8Bom() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        assertEquals("TextView", parse(bom + ml.toByteArray()).type)
    }
}
