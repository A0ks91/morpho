package com.morpho.core.state

import java.nio.file.Files
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class StateSyncEngineTest {
    private fun file() = Files.createTempDirectory("morpho-state").resolve("s.state").toFile()

    @Test fun roundTripsMixedState() {
        val f = file()
        val state = mapOf<String, ViewState>("1" to TextState("héllo"), "2" to CheckState(true), "3" to ScrollState(4, 5), "4" to ProgressState(70))
        StateSyncEngine.writeAtomically(f, state)
        assertEquals(state, StateSyncEngine.readFile(f))
    }

    @Test fun textBeyondTheWriteUtfLimitRoundTrips() {
        val f = Files.createTempDirectory("morpho-state").resolve("s.state").toFile()
        val long = "\u0627".repeat(40_000) // 80,000 UTF-8 bytes, over the 65,535 writeUTF limit
        val state = mapOf<String, ViewState>("1" to TextState(long), "2" to TextState("short"))
        StateSyncEngine.writeAtomically(f, state)
        assertEquals(state, StateSyncEngine.readFile(f))
    }

    @Test fun incompressibleStateIsNotTruncated() {
        val f = file()
        val rnd = Random(7)
        val state = HashMap<String, ViewState>()
        for (i in 0 until 400) state["$i"] = TextState(String(CharArray(60) { ('!'.code + rnd.nextInt(90)).toChar() }))
        StateSyncEngine.writeAtomically(f, state)
        assertEquals(state, StateSyncEngine.readFile(f))
    }

    @Test fun spannedAndImageStatesRoundTrip() {
        val f = file()
        val spanned = SpannedState("styled text", byteArrayOf(1, 2, 3, 4, 5))
        val res = ImageResState(0x7f080123)
        val bitmap = ImageBitmapState(2, 1, byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
        StateSyncEngine.writeAtomically(f, mapOf("1" to spanned, "2" to res, "3" to bitmap))
        val back = StateSyncEngine.readFile(f)!!
        assertEquals("styled text", (back["1"] as SpannedState).text)
        assertEquals(5, (back["1"] as SpannedState).parcel.size)
        assertEquals(res, back["2"])
        assertEquals(2, (back["3"] as ImageBitmapState).width)
        assertEquals(8, (back["3"] as ImageBitmapState).argb.size)
    }

    @Test fun noTempFileLeftBehind() {
        val f = file()
        StateSyncEngine.writeAtomically(f, mapOf("1" to TextState("x")))
        assertNotNull(f.parentFile!!.listFiles()!!.single { it.name == "s.state" })
        assertEquals(1, f.parentFile!!.listFiles()!!.size)
    }
}

class StateFileNameTest {
    @org.junit.Test fun normalNamesStayTheSame() {
        org.junit.Assert.assertEquals("MainActivity.state", StateSyncEngine.stateFileName("MainActivity"))
    }

    @org.junit.Test fun pathCharactersCannotEscapeTheFolder() {
        for (n in listOf("../../x", "a/b", "a\\b", "..", "../x\u0000")) {
            val r = StateSyncEngine.stateFileName(n)
            org.junit.Assert.assertFalse(r, r.contains('/') || r.contains('\\') || r.contains('\u0000') || r.startsWith(".."))
        }
    }

    @Test fun theOldUncompressedFormatStillReadsLongText() {
        // Files written before compression existed: an entry count, then writeUTF ids, then the entries. Reading goes
        // through a buffered stream, where available() reports only the buffer and used to reject a long entry.
        val f = Files.createTempDirectory("morpho-state").resolve("s.state").toFile()
        val long = "\u0627".repeat(40_000)
        java.io.DataOutputStream(f.outputStream().buffered()).use { dos ->
            dos.writeInt(2)
            dos.writeUTF("1")
            BinaryStatePersistence.write(dos, TextState(long))
            dos.writeUTF("2")
            BinaryStatePersistence.write(dos, CheckState(true))
        }
        val back = StateSyncEngine.readFile(f)
        assertNotNull(back)
        assertEquals(long, (back!!["1"] as TextState).text)
        assertEquals(CheckState(true), back["2"])
    }
}
