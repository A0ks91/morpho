package com.morpho.sdui

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiskLayoutCacheTest {
    private fun cache() = DiskLayoutCache(Files.createTempDirectory("morpho-cache").toFile())

    @Test fun roundTripsAllFieldsIncludingUnicode() {
        val c = cache()
        val v = SduiEngine.CachedLayout("{\"root\":\"\u0645\u0631\u062d\u0628\u0627 \\\" end\"}", 3, "W/\"abc\"", "Wed, 21 Oct", 12345L)
        c.write("k", v)
        assertEquals(v, c.read("k"))
    }

    @Test fun nullValidatorsSurvive() {
        val c = cache()
        val v = SduiEngine.CachedLayout("x", 1, null, null, 7L)
        c.write("k", v)
        assertEquals(v, c.read("k"))
    }

    @Test fun missAndCorruptEntriesReadAsNull() {
        val dir = Files.createTempDirectory("morpho-cache").toFile()
        val c = DiskLayoutCache(dir)
        assertNull(c.read("absent"))
        c.write("k", SduiEngine.CachedLayout("x", 1))
        dir.listFiles()!!.first().writeBytes(byteArrayOf(1, 2, 3))
        assertNull(c.read("k"))
    }

    @Test fun binaryPayloadRoundTrips() {
        val c = cache()
        val v = SduiEngine.CachedLayout("x", 1, null, null, 9L, byteArrayOf(1, 2, 3, 4))
        c.write("k", v)
        assertEquals(v, c.read("k"))
    }
}

class DiskLayoutCacheHugeValidatorTest {
    @org.junit.Test fun anOversizedEtagIsDroppedAndTheEntryStaysReadable() {
        val v = SduiEngine.CachedLayout("{}", 3, "e".repeat(40000), "lm", 5L, byteArrayOf(1, 2))
        val bos = java.io.ByteArrayOutputStream()
        DiskLayoutCache.encode(java.io.DataOutputStream(bos), v)
        val back = DiskLayoutCache.decode(java.io.DataInputStream(java.io.ByteArrayInputStream(bos.toByteArray())))
        org.junit.Assert.assertNull(back.etag)
        org.junit.Assert.assertEquals("lm", back.lastModified)
        org.junit.Assert.assertEquals("{}", back.json)
        org.junit.Assert.assertEquals(2, back.binary!!.size)
    }
}
