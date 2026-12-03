package com.morpho.core.error

import com.morpho.core.error.MorphoException.Area
import com.morpho.core.error.MorphoException.Code
import com.morpho.core.parser.MorphoMlParser
import com.morpho.core.patch.ByteDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MorphoErrorContextTest {
    @Test fun everyCodeHasAnAreaAndAHint() {
        for (c in Code.values()) {
            assertTrue(c.name, c.hint.isNotBlank())
            assertNotNull(c.area)
        }
    }

    @Test fun messageCarriesWhereWhatAndHowToFix() {
        val e = MorphoException(Code.PATCH_WRONG_BASE, "Patch is for another file", null, ErrorContext(source = "x.patch", expected = "10 bytes", actual = "12 bytes"))
        assertEquals(Area.PATCH, e.area)
        assertEquals("Patch is for another file", e.reason)
        assertTrue(e.message!!.contains("expected: 10 bytes, found: 12 bytes"))
        assertTrue(e.message!!.contains("at: x.patch"))
        assertTrue(e.message!!.contains("fix: "))
        assertEquals("12 bytes", e.context.actual)
    }

    @Test fun morphoMlErrorCarriesLineAndColumnAsFields() {
        try {
            MorphoMlParser().parse("Column {\n  Text(\n")
            fail("must not parse")
        } catch (e: MorphoException) {
            assertEquals(Code.PARSE_SYNTAX, e.code)
            assertEquals(Area.PARSE, e.area)
            assertNotNull(e.context.line)
            assertNotNull(e.context.column)
            assertEquals("MorphoML", e.context.source)
        }
    }

    @Test fun wrongBasePatchNamesBothSizes() {
        val patch = ByteDelta.diff(ByteArray(100) { it.toByte() }, ByteArray(100) { (it + 1).toByte() })
        try {
            ByteDelta.apply(ByteArray(50), patch)
            fail("must not apply")
        } catch (e: MorphoException) {
            assertEquals(Code.PATCH_WRONG_BASE, e.code)
            assertEquals("50 bytes", e.context.expected)
            assertEquals("100 bytes", e.context.actual)
        }
    }

    @Test fun notAPatchHasItsOwnCode() {
        try {
            ByteDelta.apply(ByteArray(4), ByteArray(8))
            fail("must not apply")
        } catch (e: MorphoException) {
            assertEquals(Code.PATCH_NOT_A_PATCH, e.code)
        }
    }

    @Test fun binaryErrorCarriesTheByteOffset() {
        try {
            com.morpho.core.parser.MorphoBufferReader(ByteArray(12) { 1 }).readRoot()
            fail("must not decode")
        } catch (e: MorphoException) {
            assertEquals(Code.BINARY_BAD_MAGIC, e.code)
            assertNotNull(e.context.offset)
        }
    }
}
