package com.morpho.core.patch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateBackoffTest {
    private var now = 1_000L
    private fun b(jitter: Double = 0.0, rnd: Double = 0.0) = UpdateBackoff(100, 1_000, jitter, { rnd }, { now })

    @Test fun startsDue() = assertTrue(b().due())

    @Test fun failuresDoubleUntilTheCap() {
        val x = b()
        val waits = (1..6).map { x.onFailure(); x.waitMs() }
        assertEquals(listOf(100L, 200L, 400L, 800L, 1000L, 1000L), waits)
    }

    @Test fun successResetsToBase() {
        val x = b()
        repeat(4) { x.onFailure() }
        x.onSuccess()
        assertEquals(100L, x.waitMs())
        x.onFailure()
        assertEquals(100L, x.waitMs())
    }

    @Test fun dueAfterTimePasses() {
        val x = b()
        x.onFailure()
        assertFalse(x.due())
        now += 100
        assertTrue(x.due())
    }

    @Test fun jitterOnlyAddsAndStaysBounded() {
        val x = b(jitter = 0.5, rnd = 1.0)
        x.onFailure()
        assertEquals(150L, x.waitMs())
    }

    @Test fun retryAfterIsHonoredAndHugeFailureCountsDoNotOverflow() {
        val x = b()
        x.onRetryAfter(5_000)
        assertEquals(5_000L, x.waitMs())
        repeat(200) { x.onFailure() }
        assertEquals(1_000L, x.waitMs())
    }

    @Test fun hugeBaseNeverOverflowsToANegativeWait() {
        val max = Long.MAX_VALUE / 4
        val x = UpdateBackoff(5_000_000_000_000_000L, max, 0.0, { 0.0 }, { 0L })
        repeat(14) {
            x.onFailure()
            assertTrue("wait must stay positive", x.waitMs() > 0L)
        }
        assertEquals(max, x.waitMs())
    }
}
