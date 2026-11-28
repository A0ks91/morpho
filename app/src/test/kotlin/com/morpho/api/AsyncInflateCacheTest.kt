package com.morpho.api

import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch

/**
 * A warm cacheKey must make the second inflateAsync skip parsing entirely
 * (full review F2): the engine used to build a fresh LayoutInflationService
 * per call, so the service's compiled-layout cache was always cold and every
 * async inflate re-read and re-parsed the stream.
 */
@RunWith(RobolectricTestRunner::class)
class AsyncInflateCacheTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    /** Fails the test if anything tries to read it: a cache hit must not touch the stream. */
    private class PoisonedStream : InputStream() {
        override fun read(): Int = throw IOException("stream read after the layout was cached")
    }

    private fun inflate(engine: MorphoEngine, container: FrameLayout, stream: InputStream): Pair<Exception?, Boolean> {
        val done = CountDownLatch(1)
        var error: Exception? = null
        engine.inflateAsync(container, stream, "async-cache-key", onError = { error = it; done.countDown() }) { done.countDown() }
        val deadline = System.currentTimeMillis() + 5000
        while (done.count > 0 && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(0L, done.count)
        return error to true
    }

    @Test fun secondAsyncInflateWithSameKeyDoesNotReparse() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val engine = MorphoEngine()
        val json = """{"version":1,"root":{"type":"TextView","attributes":{"text":"cached"}}}"""

        val first = FrameLayout(ctx)
        val (error1, _) = inflate(engine, first, json.byteInputStream())
        assertEquals(null, error1)
        assertEquals("cached", (first.getChildAt(0) as TextView).text.toString())

        val second = FrameLayout(ctx)
        val (error2, _) = inflate(engine, second, PoisonedStream())
        assertEquals(null, error2)
        assertEquals("cached", (second.getChildAt(0) as TextView).text.toString())
    }

    private class ClosingStream(bytes: ByteArray) : java.io.ByteArrayInputStream(bytes) {
        var closed = false
        override fun close() { closed = true; super.close() }
    }

    @Test fun cacheHitStillClosesTheStream() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val engine = MorphoEngine()
        val json = """{"version":1,"root":{"type":"TextView","attributes":{"text":"cached"}}}""".toByteArray()
        inflate(engine, FrameLayout(ctx), ClosingStream(json))
        val second = ClosingStream(json)
        inflate(engine, FrameLayout(ctx), second)
        assertEquals(true, second.closed)
    }

    @Test fun clearCacheMakesTheNextAsyncInflateReadTheNewLayout() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val engine = MorphoEngine()
        val old = """{"version":1,"root":{"type":"TextView","attributes":{"text":"old"}}}"""
        val new = """{"version":1,"root":{"type":"TextView","attributes":{"text":"new"}}}"""
        inflate(engine, FrameLayout(ctx), old.byteInputStream())
        engine.clearCache()
        val c = FrameLayout(ctx)
        inflate(engine, c, new.byteInputStream())
        assertEquals("new", (c.getChildAt(0) as TextView).text.toString())
    }
}
