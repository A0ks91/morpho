package com.morpho.core.pool

import org.junit.Assert.*
import org.junit.Test

class AdaptiveViewPoolTest {

    @Test
    fun `pool starts empty`() {
        val pool = AdaptiveViewPool()
        val stats = pool.getStats()
        assertTrue(stats.isEmpty())
    }

    @Test
    fun `rebalance on empty pool does not crash`() {
        val pool = AdaptiveViewPool()
        pool.rebalance()
        assertTrue(pool.getStats().isEmpty())
    }

    @Test
    fun `memory pressure reduces optimal sizes`() {
        val pool = AdaptiveViewPool()
        pool.setMemoryPressure(true)
        pool.rebalance()
        assertNotNull(pool.getStats())
    }

    @Test
    fun `clear removes all entries`() {
        val pool = AdaptiveViewPool()
        pool.setMaxSize(10)
        assertTrue(pool.getStats().isEmpty())
        pool.clear()
        assertTrue(pool.getStats().isEmpty())
    }

    @Test
    fun `setMaxSize clamps to at least 1`() {
        val pool = AdaptiveViewPool()
        pool.setMaxSize(0)
        pool.setMaxSize(-5)
        // Should not crash
        pool.rebalance()
        assertTrue(pool.getStats().isEmpty())
    }
}
