package com.morpho.sdui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A 4xx answer is final (the request is wrong); only 5xx and network errors are worth retrying. */
@RunWith(RobolectricTestRunner::class)
class SduiRetryPolicyTest {
    private class Counting(val code: Int) : LayoutHttpClient {
        var calls = 0
        override fun get(url: String, headers: Map<String, String>): LayoutHttpResponse {
            calls++
            return LayoutHttpResponse(code, "x", null)
        }
    }

    private fun run(code: Int): Int {
        val c = Counting(code)
        val e = SduiEngine(
            RuntimeEnvironment.getApplication(), "http://x", CoroutineScope(Dispatchers.Unconfined),
            SduiEngine.SduiConfig(enableDiskCache = false, maxRetries = 2, baseRetryDelayMs = 1), c
        )
        e.clearCache()
        val done = java.util.concurrent.CountDownLatch(1)
        e.fetchLayout("p$code", onSuccess = { done.countDown() }, onError = { done.countDown() })
        done.await(5, java.util.concurrent.TimeUnit.SECONDS)
        return c.calls
    }

    @Test fun notFoundIsNotRetried() = assertEquals(1, run(404))
    @Test fun serverErrorIsRetried() = assertEquals(3, run(503))
}
