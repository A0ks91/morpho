package com.morpho.sdui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class SduiOfflineCacheTest {

    private class FakeClient(var online: Boolean, var etag: String? = "v1") : LayoutHttpClient {
        val seenHeaders = mutableListOf<Map<String, String>>()
        override fun get(url: String, headers: Map<String, String>): LayoutHttpResponse {
            seenHeaders += headers
            if (!online) throw IOException("offline")
            if (headers["If-None-Match"] == etag) return LayoutHttpResponse(304, "Not Modified", null)
            return LayoutHttpResponse(200, "OK", """{"type":"TextView"}""", mapOf("ETag" to etag!!))
        }
    }

    private fun engine(client: LayoutHttpClient) = SduiEngine(
        RuntimeEnvironment.getApplication(), "http://x",
        CoroutineScope(Dispatchers.Unconfined),
        SduiEngine.SduiConfig(enableDiskCache = true, maxRetries = 0),
        client
    )

    private fun fetch(e: SduiEngine): Pair<String?, Exception?> {
        var ok: String? = null; var err: Exception? = null
        e.fetchLayout("home", onSuccess = { ok = it }, onError = { err = it })
        return ok to err
    }

    @Test fun customClientIsUsedAndRevalidatesWithEtag() {
        val c = FakeClient(online = true)
        val e = engine(c); e.clearCache()
        assertEquals("""{"type":"TextView"}""", fetch(e).first)
        assertEquals("""{"type":"TextView"}""", fetch(e).first)
        assertEquals("v1", c.seenHeaders.last()["If-None-Match"])
    }

    @Test fun offlineServesLayoutFromDiskAfterProcessRestart() {
        val c = FakeClient(online = true)
        engine(c).also { it.clearCache() }.let { fetch(it) }
        c.online = false
        val fresh = engine(c) // new instance: empty memory cache, disk survives
        assertEquals("""{"type":"TextView"}""", fetch(fresh).first)
    }

    @Test fun offlineWithNothingCachedReportsError() {
        val e = engine(FakeClient(online = false)); e.clearCache()
        val (ok, err) = fetch(e)
        assertNull(ok)
        assertEquals("offline", err?.message)
    }
}

@RunWith(RobolectricTestRunner::class)
class SduiBinaryOptInTest {
    private val client = LayoutHttpClient { _, _ -> LayoutHttpResponse(200, "OK", """{"root":{"type":"TextView","text":"a"}}""") }

    private fun storedBinaries(storeBinary: Boolean): List<ByteArray?> {
        val ctx = RuntimeEnvironment.getApplication()
        val e = SduiEngine(ctx, "http://x", CoroutineScope(Dispatchers.Unconfined),
            SduiEngine.SduiConfig(enableDiskCache = true, maxRetries = 0, storeBinary = storeBinary), client)
        e.clearCache()
        e.fetchLayout("home", onSuccess = {}, onError = {})
        val dir = java.io.File(ctx.cacheDir, "morpho-sdui")
        return dir.listFiles { f -> f.name.endsWith(".mrpc") }!!.map {
            java.io.DataInputStream(it.inputStream().buffered()).use { s -> DiskLayoutCache.decode(s).binary }
        }
    }

    @Test fun binaryIsNotStoredByDefault() {
        val all = storedBinaries(false)
        assertEquals(1, all.size)
        assertNull(all[0])
    }

    @Test fun binaryIsStoredWhenOptedIn() {
        val all = storedBinaries(true)
        assertEquals(1, all.size)
        org.junit.Assert.assertNotNull(all[0])
    }
}
