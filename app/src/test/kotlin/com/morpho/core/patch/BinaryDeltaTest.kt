package com.morpho.core.patch

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

class BinaryDeltaTest {
    private fun bytes(n: Int, seed: Long) = ByteArray(n).also { Random(seed).nextBytes(it) }

    private fun roundTrip(old: ByteArray, new: ByteArray): ByteArray {
        val d = BinaryDelta.diff(old, new)
        assertArrayEquals(new, BinaryDelta.apply(old, d))
        return d
    }

    @Test fun smallChangeInTheMiddleIsTiny() {
        val old = bytes(200_000, 1)
        val new = old.copyOf().also { for (k in 0 until 50) it[100_000 + k] = 7 }
        assertTrue(roundTrip(old, new).size < 400)
    }

    @Test fun insertedBytesShiftTheRestButStillCopy() {
        val old = bytes(100_000, 2)
        val new = old.copyOfRange(0, 40_000) + bytes(100, 3) + old.copyOfRange(40_000, old.size)
        assertTrue(roundTrip(old, new).size < 500)
    }

    @Test fun unrelatedFilesStillRoundTrip() {
        roundTrip(bytes(5_000, 4), bytes(7_000, 5))
        roundTrip(ByteArray(0), bytes(100, 6))
        roundTrip(bytes(100, 7), ByteArray(0))
        roundTrip(bytes(10, 8), bytes(10, 9))
    }

    @Test fun corruptDeltasAreRejected() {
        val old = bytes(1_000, 10)
        val d = BinaryDelta.diff(old, old.copyOf().also { it[5] = 1 })
        val bad = listOf(d.copyOf(3), d.copyOf(d.size - 1), d + byteArrayOf(9), ByteArray(8), "MDLT".toByteArray() + byteArrayOf(0x7F, 0x7F, 0x7F, 0x7F, 0x7F))
        for (b in bad) {
            try {
                BinaryDelta.apply(old, b)
                fail("accepted corrupt delta")
            } catch (e: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test fun copyOutsideTheOldFileIsRejected() {
        val d = byteArrayOf('M'.code.toByte(), 'D'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte(), 10, 0, 100, 10)
        try {
            BinaryDelta.apply(ByteArray(20), d)
            fail()
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }
}
