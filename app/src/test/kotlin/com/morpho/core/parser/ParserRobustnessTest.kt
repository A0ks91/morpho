package com.morpho.core.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream

/**
 * Full review F12/F18: corrupt or hostile input must fail cleanly, never
 * crash. Bounded reads in the caches and a trailing-content check in the
 * JSON scanner.
 */
class ParserRobustnessTest {

    @Test fun jsonScannerRejectsTrailingContent() {
        val doc = """{"version":1,"root":{"type":"TextView"}} trailing"""
        val ex = runCatching { JsonLayoutScanner(doc).parseDocument() }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoParseException) { "expected MorphoParseException, got $ex" }
    }

    @Test fun diskCacheCorruptLengthIsAMissNotACrash() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val cache = com.morpho.sdui.DiskLayoutCache(dir)
        val entry = com.morpho.sdui.SduiEngine.CachedLayout("""{"root":{"type":"TextView"}}""", 1, null, null, 0L, null)
        cache.write("k", entry)
        // Corrupt the body length field (offset 21) to a huge value.
        val f = dir.listFiles()!!.single { it.name.endsWith(".mrpc") }
        val bytes = f.readBytes()
        bytes[21] = 0x7F; bytes[22] = 0xFF.toByte(); bytes[23] = 0xFF.toByte(); bytes[24] = 0xFF.toByte()
        f.writeBytes(bytes)
        assertNull(cache.read("k"))
    }

    @Test fun statePersistenceCorruptLengthFailsCleanly() {
        val buf = java.io.ByteArrayOutputStream()
        val dos = java.io.DataOutputStream(buf)
        dos.writeByte(5) // TYPE_TEXT_LONG
        dos.writeInt(Int.MAX_VALUE)
        dos.flush()
        val ex = runCatching {
            com.morpho.core.state.BinaryStatePersistence.read(DataInputStream(ByteArrayInputStream(buf.toByteArray())))
        }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoException) { "expected MorphoException, got $ex" }
    }

    @Test fun httpBodyOverTheCapFailsCleanly() {
        val big = ByteArray(com.morpho.sdui.UrlConnectionLayoutClient.MAX_LAYOUT_BYTES + 1)
        val ex = runCatching {
            com.morpho.sdui.UrlConnectionLayoutClient.readBodyLimited(ByteArrayInputStream(big))
        }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoException) { "expected MorphoException, got $ex" }
    }

    @Test fun httpBodyUnderTheCapReadsFully() {
        val text = """{"root":{"type":"TextView"}}"""
        assertEquals(text, com.morpho.sdui.UrlConnectionLayoutClient.readBodyLimited(ByteArrayInputStream(text.toByteArray())))
    }

    @Test fun unknownEnumsAreParseErrorsNotCrashes() {
        // valueOf threw an IllegalArgumentException, so a misspelled persistence or touchMode escaped as an
        // untyped crash instead of a parse error the caller can report.
        val persistence = """{"version":1,"root":{"type":"TextView","persistence":"bogus"}}"""
        val ex = runCatching { JsonLayoutScanner(persistence).parseDocument() }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoParseException) { "expected MorphoParseException, got $ex" }

        val touch = """{"version":1,"root":{"type":"TextView","touchMode":"bogus"}}"""
        val ex2 = runCatching { JsonLayoutScanner(touch).parseDocument() }.exceptionOrNull()
        assert(ex2 is com.morpho.core.error.MorphoParseException) { "expected MorphoParseException, got $ex2" }
    }

    @Test fun aPatchClaimingAHugeCollectionIsRejectedNotAllocated() {
        // MVP header, layout name, one Set op whose attribute map claims 2^31-1 entries. The reader used to size
        // the map from that number, so nine bytes could turn into an OutOfMemoryError instead of a typed rejection.
        val bytes =
            byteArrayOf(
                'M'.code.toByte(), 'V'.code.toByte(), 'P'.code.toByte(), 1,
                1, 'x'.code.toByte(),
                1,
                0,
                1, 't'.code.toByte(),
                0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x07,
            )
        val ex = runCatching { com.morpho.core.patch.ViewPatchBinary.decode(bytes) }.exceptionOrNull()
        assert(ex is com.morpho.core.error.MorphoParseException) { "expected a typed parse error, got $ex" }
    }
}
