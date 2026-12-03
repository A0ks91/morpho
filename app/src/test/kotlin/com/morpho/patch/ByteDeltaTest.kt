package com.morpho.patch

import com.morpho.core.patch.ByteDelta
import com.morpho.core.patch.PatchException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

class ByteDeltaTest {
    private fun bytes(n: Int, seed: Long = 1) = ByteArray(n).also { Random(seed).nextBytes(it) }

    private fun roundTrip(old: ByteArray, new: ByteArray): ByteArray {
        val patch = ByteDelta.diff(old, new)
        assertArrayEquals(new, ByteDelta.apply(old, patch))
        return patch
    }

    @Test fun aSmallEditInABigFileShipsAFewBytes() {
        val old = bytes(500_000)
        val new = old.copyOf().also { for (i in 250_000 until 250_040) it[i] = 7 }
        val patch = roundTrip(old, new)
        assertTrue("patch is ${patch.size} bytes", patch.size < 200)
    }

    @Test fun insertedAndRemovedBytesStillMatchTheRest() {
        val old = bytes(100_000, 2)
        val inserted = old.copyOfRange(0, 40_000) + bytes(300, 3) + old.copyOfRange(40_000, 100_000)
        assertTrue(roundTrip(old, inserted).size < 600)
        val removed = old.copyOfRange(0, 30_000) + old.copyOfRange(31_000, 100_000)
        assertTrue(roundTrip(old, removed).size < 200)
    }

    @Test fun textEditsOnALineWork() {
        val old = ("{\"type\":\"TextView\",\"attributes\":{\"text\":\"Hello\"}}\n".repeat(400)).toByteArray()
        val new = String(old).replaceFirst("Hello", "Hi there").toByteArray()
        assertTrue(roundTrip(old, new).size < 100)
    }

    @Test fun edgeCases() {
        roundTrip(ByteArray(0), ByteArray(0))
        roundTrip(ByteArray(0), bytes(50))
        roundTrip(bytes(50), ByteArray(0))
        roundTrip(bytes(10), bytes(10, 9))
        roundTrip(bytes(5000), bytes(5000, 8))
        val same = bytes(3000)
        assertTrue(roundTrip(same, same.copyOf()).size < 80)
    }

    @Test fun aPatchForAnotherFileIsRefused() {
        val patch = ByteDelta.diff(bytes(1000, 1), bytes(1000, 2))
        try {
            ByteDelta.apply(bytes(1000, 3), patch)
            fail()
        } catch (e: PatchException) {
            assertTrue(e.message!!.contains("different file"))
        }
    }

    @Test fun damagedPatchesAreRefusedNeverCrash() {
        val old = bytes(5000)
        val patch = ByteDelta.diff(old, old.copyOf().also { it[100] = 1; it[4000] = 2 })
        for (cut in listOf(0, 3, 10, 40, patch.size - 1)) {
            try {
                ByteDelta.apply(old, patch.copyOf(cut))
                fail("cut at $cut")
            } catch (e: PatchException) {
            }
        }
        val rnd = Random(5)
        repeat(300) {
            val bad = patch.copyOf().also { p -> p[rnd.nextInt(p.size)] = rnd.nextInt().toByte() }
            try {
                ByteDelta.apply(old, bad)
            } catch (e: PatchException) {
            }
        }
        try {
            ByteDelta.apply(old, patch + byteArrayOf(1))
            fail()
        } catch (e: PatchException) {
        }
    }

    @Test fun applyingIsMuchFasterThanSendingTheWholeFile() {
        val old = bytes(2_000_000, 11)
        val new = old.copyOf().also { for (i in 1_000_000 until 1_000_100) it[i] = 1 }
        val patch = ByteDelta.diff(old, new)
        repeat(5) { ByteDelta.apply(old, patch) }
        val t0 = System.nanoTime()
        repeat(20) { ByteDelta.apply(old, patch) }
        val ms = (System.nanoTime() - t0) / 20 / 1e6
        println("DELTA 2MB file, 100 bytes changed: patch ${patch.size} bytes (full file ${new.size}), apply ${"%.2f".format(ms)} ms")
        assertTrue(patch.size < new.size / 1000)
    }

    // A rebuilt dex shifts its id tables: many changed bytes, but repetitive ones.
    private fun shifted(): Pair<ByteArray, ByteArray> {
        val old = ByteArray(100_000) { i -> ((i / 4) * 7 % 251).toByte() }
        val new = old.copyOf()
        for (i in 4 until new.size step 8) new[i] = (new[i] + 1).toByte()
        return old to new
    }

    @Test fun aRepetitiveBigChangeIsShippedDeflated() {
        val (old, new) = shifted()
        val patch = roundTrip(old, new)
        assertTrue("MPD2 marker", patch[3] == '2'.code.toByte())
        assertTrue("patch is ${patch.size} bytes", patch.size < new.size / 20)
    }

    @Test fun aDamagedDeflatedPatchIsRefused() {
        val (old, new) = shifted()
        val patch = ByteDelta.diff(old, new)
        for (bad in listOf(patch.copyOf(patch.size / 2), patch.copyOf().also { it[patch.size / 2] = (it[patch.size / 2] + 1).toByte() }, patch + byteArrayOf(1, 2, 3))) {
            try {
                assertTrue(!ByteDelta.apply(old, bad).contentEquals(new))
            } catch (e: PatchException) {
                // refused: fine
            }
        }
    }
}
