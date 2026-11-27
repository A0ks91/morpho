package com.morpho.core.pool

import android.content.Context
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Pool entries and the persistent map are shared by prefetch threads: concurrent use must neither throw nor lose or duplicate a view. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ViewPoolConcurrencyTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        com.morpho.core.view.ViewFactoryRegistry.register("ConcPoolView", object : com.morpho.view.adapter.ViewAdapter<android.widget.TextView> {
            override fun createView(context: Context) = android.widget.TextView(context)
        })
        ViewPool.reset()
    }

    @After fun tearDown() { ViewPool.reset() }

    @Test fun parallelAcquireReleaseNeverThrowsAndNeverSharesAView() {
        val threads = 8
        val executor = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val failures = AtomicInteger()
        val inUse = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<android.view.View, Boolean>())
        val done = CountDownLatch(threads)
        repeat(threads) {
            executor.execute {
                try {
                    start.await()
                    repeat(300) {
                        val v = ViewPool.acquire(context, "ConcPoolView")
                        if (!inUse.add(v)) failures.incrementAndGet()
                        inUse.remove(v)
                        ViewPool.release("ConcPoolView", v)
                    }
                } catch (e: Throwable) { failures.incrementAndGet() } finally { done.countDown() }
            }
        }
        start.countDown()
        assertTrue(done.await(60, java.util.concurrent.TimeUnit.SECONDS))
        executor.shutdown()
        assertEquals(0, failures.get())
    }
}
