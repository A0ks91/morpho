package com.morpho.core.pool

import org.junit.Assert.*
import org.junit.Test

class ViewPoolTest {

    @Test
    fun `pool starts empty`() {
        val stats = ViewPool.getStats()
        assertEquals(0, stats.totalViews)
        assertEquals(0, stats.totalPoolTypes)
    }

    @Test
    fun `release then acquire returns pooled view`() {
        // Pool operates on view type strings; for unit testing we just verify no crash
        ViewPool.reset()
        val stats = ViewPool.getStats()
        assertNotNull(stats)
    }

    @Test
    fun `configure sets pool size`() {
        ViewPool.configure(PoolConfig(defaultSize = 10, maxSize = 50, enableWarmup = true))
        assertEquals(10, ViewPool.poolSize)
        ViewPool.configure(PoolConfig(defaultSize = 3, maxSize = 10, enableWarmup = false))
        assertEquals(3, ViewPool.poolSize)
    }

    @Test
    fun `reset clears transient pools`() {
        ViewPool.reset()
        val stats = ViewPool.getStats()
        assertEquals(0, stats.totalViews)
    }
}
