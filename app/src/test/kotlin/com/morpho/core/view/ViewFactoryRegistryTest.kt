package com.morpho.core.view

import android.content.Context
import android.widget.TextView
import com.morpho.view.adapter.ViewAdapter
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ViewFactoryRegistryTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
    }

    private fun fakeAdapter(): ViewAdapter<TextView> = object : ViewAdapter<TextView> {
        override fun createView(context: Context): TextView = TextView(context)
    }

    @Test fun reRegisteringATypeIsVisibleThroughClassLookup() {
        val view = TextView(context)
        val a = fakeAdapter()
        val b = fakeAdapter()
        try {
            ViewFactoryRegistry.register("TextView", a)
            assertSame(a, ViewFactoryRegistry.getAdapterByView(view))
            // Re-registration must drop the cached per-class resolution.
            ViewFactoryRegistry.register("TextView", b)
            assertSame(b, ViewFactoryRegistry.getAdapterByView(view))
        } finally {
            BuiltinAdapters.registerAll(context)
        }
    }

    @Test fun clearDropsCachedClassLookups() {
        val view = TextView(context)
        val a = fakeAdapter()
        try {
            ViewFactoryRegistry.register("TextView", a)
            assertSame(a, ViewFactoryRegistry.getAdapterByView(view))
            ViewFactoryRegistry.clear()
            val b = fakeAdapter()
            ViewFactoryRegistry.register("TextView", b)
            assertSame(b, ViewFactoryRegistry.getAdapterByView(view))
        } finally {
            BuiltinAdapters.registerAll(context)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
class ViewFactoryRegistryUnknownClassTest {
    private class Plain(c: Context) : android.view.View(c)

    @Test fun aViewWithNoAdapterGivesNullTwiceAndNeverCrashes() {
        ViewFactoryRegistry.clear()
        val ctx = RuntimeEnvironment.getApplication()
        org.junit.Assert.assertNull(ViewFactoryRegistry.getAdapterByView(Plain(ctx)))
        org.junit.Assert.assertNull(ViewFactoryRegistry.getAdapterByView(Plain(ctx)))
        BuiltinAdapters.registerAll(ctx)
    }
}
