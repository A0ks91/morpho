package com.morpho.sdui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The received-bytes metric counts the UTF-8 size of the body, not the number of characters. */
@RunWith(RobolectricTestRunner::class)
class SduiByteCountTest {
    private class Body(val text: String) : LayoutHttpClient {
        override fun get(url: String, headers: Map<String, String>): LayoutHttpResponse = LayoutHttpResponse(200, "OK", text)
    }

    private fun bytesOf(body: String): Int {
        val e =
            SduiEngine(
                RuntimeEnvironment.getApplication(),
                "http://x",
                CoroutineScope(Dispatchers.Unconfined),
                SduiEngine.SduiConfig(enableDiskCache = false, maxRetries = 0),
                Body(body),
            )
        e.clearCache()
        val done = java.util.concurrent.CountDownLatch(1)
        e.fetchLayout("p", onSuccess = { done.countDown() }, onError = { done.countDown() })
        done.await(5, java.util.concurrent.TimeUnit.SECONDS)
        return e.getMetrics().totalBytesReceived.get()
    }

    @Test fun countsUtf8Bytes() {
        assertEquals("{\"a\":\"bc\"}".toByteArray().size, bytesOf("{\"a\":\"bc\"}"))
        // Two-byte and three-byte characters, and a surrogate pair (four bytes).
        val arabic = "{\"t\":\"مرحبا\"}"
        assertEquals(arabic.toByteArray().size, bytesOf(arabic))
        val emoji = "{\"t\":\"😀\"}"
        assertEquals(emoji.toByteArray().size, bytesOf(emoji))
    }
}
