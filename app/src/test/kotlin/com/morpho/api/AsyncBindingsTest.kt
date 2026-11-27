package com.morpho.api

import android.widget.FrameLayout
import android.widget.TextView
import com.morpho.core.vm.MorphoViewModel
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** inflateAsync applies bindings and re-renders when the view model changes. */
@RunWith(RobolectricTestRunner::class)
class AsyncBindingsTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun asyncInflateBindsAndReactsToViewModel() {
        val json = """{"version":1,"root":{"type":"TextView","attributes":{"text":"@{greeting}"}}}"""
        val vm = MorphoViewModel().apply { setValue("greeting", "hello") }
        com.morpho.core.view.ViewFactoryRegistry.clear(); com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val container = FrameLayout(ctx)
        val done = CountDownLatch(1)
        var error: Exception? = null
        Morpho.inflateAsync(container, json.byteInputStream(), "k1", vm, onError = { error = it; done.countDown() }) { done.countDown() }
        // Pump the main looper while the background parse finishes (blocking await would starve it).
        val deadline = System.currentTimeMillis() + 5000
        while (done.count > 0 && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(0L, done.count)
        assertEquals(null, error)
        val tv = container.getChildAt(0) as TextView
        assertEquals("hello", tv.text.toString())
        vm.setValue("greeting", "world")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("world", tv.text.toString())
    }
}
