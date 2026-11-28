package com.morpho.core.benchmark

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MorphoProfilerTest {
    @Test fun metricsWithNoFramesDoNotCrash() {
        MorphoProfiler.reset()
        val m = MorphoProfiler.getMetrics()
        assertEquals(0, m.totalFrames)
        assertEquals(0L, m.p95FrameTimeNs)
    }

    @Test fun measureKeepsAtMostAThousandMarkers() {
        MorphoProfiler.reset()
        MorphoProfiler.start()
        try {
            repeat(1500) { MorphoProfiler.measure("m") { it } }
            assertEquals(true, MorphoProfiler.getMetrics().markersCollected <= 1001)
        } finally {
            MorphoProfiler.stop()
            MorphoProfiler.reset()
        }
    }
}
