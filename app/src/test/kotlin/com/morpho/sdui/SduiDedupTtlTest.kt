package com.morpho.sdui

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Review round 4 F10 (TTL enforced) and F11 (dedup never loses a callback). */
@RunWith(RobolectricTestRunner::class)
class SduiDedupTtlTest {

    private class SlowClient(val delayMs: Long = 0) : LayoutHttpClient {
        val calls = AtomicInteger()
        override fun get(url: String, headers: Map<String, String>): LayoutHttpResponse {
            calls.incrementAndGet()
            if (delayMs > 0) Thread.sleep(delayMs)
            return LayoutHttpResponse(200, "OK", """{"type":"TextView"}""")
        }
    }

    private fun engine(client: LayoutHttpClient, maxAgeMs: Long = 24L * 3600_000) = SduiEngine(
        RuntimeEnvironment.getApplication(), "http://x",
        CoroutineScope(Dispatchers.IO),
        SduiEngine.SduiConfig(maxRetries = 0, maxCacheAgeMs = maxAgeMs),
        client
    )

    @Test fun everyConcurrentCallerGetsTheResult() {
        val c = SlowClient(delayMs = 150)
        val e = engine(c)
        val n = 20
        val done = CountDownLatch(n)
        val got = AtomicInteger()
        repeat(n) {
            e.fetchLayout("home", onSuccess = { got.incrementAndGet(); done.countDown() }, onError = { done.countDown() })
        }
        assertTrue("callbacks lost", done.await(10, TimeUnit.SECONDS))
        assertEquals(n, got.get())
        assertTrue("dedup should keep requests far below callers", c.calls.get() < n)
    }

    @Test fun expiredCacheEntryIsRefetchedByInflateRemote() {
        val c = SlowClient()
        val e = engine(c, maxAgeMs = 0)
        val first = CountDownLatch(1)
        e.fetchLayout("home", onSuccess = { first.countDown() })
        assertTrue(first.await(5, TimeUnit.SECONDS))
        assertEquals(1, c.calls.get())
        Thread.sleep(5)
        e.inflateRemote("home", onComplete = {}, onError = {})
        val deadline = System.currentTimeMillis() + 5000
        while (c.calls.get() < 2 && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals(2, c.calls.get())
    }

    @Test fun throwingSuccessCallbackNeitherFiresErrorNorBlocksOthers() {
        val e = engine(SlowClient(delayMs = 150))
        val done = CountDownLatch(2)
        val errors = AtomicInteger()
        e.fetchLayout("boom", onSuccess = { done.countDown(); throw IllegalStateException("app bug") }, onError = { errors.incrementAndGet() })
        e.fetchLayout("boom", onSuccess = { done.countDown() }, onError = { errors.incrementAndGet() })
        assertTrue("second callback lost", done.await(10, TimeUnit.SECONDS))
        Thread.sleep(100)
        assertEquals("success callback failure must not reach onError", 0, errors.get())
    }
}
