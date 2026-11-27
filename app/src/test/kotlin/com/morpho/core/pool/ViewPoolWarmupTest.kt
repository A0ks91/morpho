package com.morpho.core.pool

import android.content.Context
import org.robolectric.RuntimeEnvironment
import com.morpho.core.parser.ViewBlueprint
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Full review (lows): warmup indexed the ring buffer with the wanted size, not the entry's own capacity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewPoolWarmupTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        com.morpho.core.view.ViewFactoryRegistry.register("PoolTestView", object : com.morpho.view.adapter.ViewAdapter<android.widget.TextView> {
            override fun createView(context: Context) = android.widget.TextView(context)
        })
        ViewPool.reset()
        ViewPool.configure(PoolConfig(defaultSize = 2, maxSize = 10, enableWarmup = true))
    }

    @After fun tearDown() {
        ViewPool.reset()
        com.morpho.core.view.ViewFactoryRegistry.unregister("PoolTestView")
    }

    @Test fun warmupFromBlueprintsOnAnExistingSmallerEntryDoesNotOverflow() {
        ViewPool.warmup(context, listOf("PoolTestView"), 2)
        val before = ViewPool.getStats().totalViews
        assertEquals(2, before)
        val five = ViewBlueprint(type = "LinearLayout", id = null,
            children = List(5) { ViewBlueprint(type = "PoolTestView", id = null) })
        ViewPool.warmupFromBlueprints(context, mapOf("l" to five))
        // The entry keeps its own capacity (2); no exception, no overwrite beyond it.
        assertTrue(ViewPool.getStats().totalViews >= 2)
        // Pooled views are all still usable.
        repeat(2) { ViewPool.acquire(context, "PoolTestView") }
    }

    @Test fun repeatedWarmupAfterPartialUseFillsToCapacityOnly() {
        ViewPool.warmup(context, listOf("PoolTestView"), 3)
        ViewPool.acquire(context, "PoolTestView") // head moves to 1
        ViewPool.warmup(context, listOf("PoolTestView"), 3)
        assertEquals(3, ViewPool.getStats().totalViews)
    }
}
