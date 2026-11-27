package com.morpho.core.parser

import org.junit.Assert.assertTrue
import org.junit.Test

/** Corrupt or truncated input must fail with a regular exception, never hang or throw Errors. */
class FormatFuzzTest {
    private val json = """{"root":{"type":"LinearLayout","children":[{"type":"TextView","text":"a"},{"type":"Button","text":"b"}]}}"""

    private fun failsCleanly(bytes: ByteArray) {
        try { MoshiStreamingParser().parse(bytes.inputStream()) }
        catch (e: Exception) { /* fine */ }
        // An Error (OOM, StackOverflow, NegativeArraySize is an Exception) would escape and fail the test.
    }

    @Test fun truncatedBinaryAtEveryLengthFailsCleanly() {
        val bin = MorphoBinary.encode(MoshiStreamingParser().parse(json.byteInputStream()))
        for (len in 0 until bin.size) failsCleanly(bin.copyOf(len))
        assertTrue(bin.isNotEmpty())
    }

    @Test fun flippedBinaryBytesFailCleanly() {
        val bin = MorphoBinary.encode(MoshiStreamingParser().parse(json.byteInputStream()))
        for (i in bin.indices) { val c = bin.copyOf(); c[i] = (c[i].toInt() xor 0x7F).toByte(); failsCleanly(c) }
    }

    @Test fun truncatedJsonAtEveryLengthFailsCleanly() {
        val b = json.toByteArray()
        for (len in 0 until b.size) failsCleanly(b.copyOf(len))
    }

    @Test fun truncatedXmlAtEveryLengthFailsCleanly() {
        val xml = """<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android" android:orientation="vertical"><TextView android:text="a"/><Button android:text="b"/></LinearLayout>""".toByteArray()
        for (len in 0 until xml.size) failsCleanly(xml.copyOf(len))
    }
}
