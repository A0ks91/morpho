package com.morpho.core.view

import android.view.View
import com.morpho.view.adapter.SimpleViewAdapter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LazyRegistryTest {
    private val types = listOf("LazyProbeA", "LazyProbeB", "LazyProbeC", "LazyProbeD")

    @After fun cleanUp() = types.forEach { ViewFactoryRegistry.unregister(it) }

    @Test fun lazyAdapterIsBuiltOnFirstUseOnlyAndOnce() {
        var built = 0
        ViewFactoryRegistry.registerLazy("LazyProbeA") { built++; SimpleViewAdapter { c -> View(c) } }
        assertEquals("registering builds nothing", 0, built)
        assertTrue(ViewFactoryRegistry.isRegistered("LazyProbeA"))
        val first = ViewFactoryRegistry.getAdapter("LazyProbeA")
        assertNotNull(first)
        assertSame(first, ViewFactoryRegistry.getAdapter("LazyProbeA"))
        assertEquals("built exactly once", 1, built)
    }

    @Test fun anEagerRegistrationReplacesALazyOneAndTheOtherWayRound() {
        var built = 0
        ViewFactoryRegistry.registerLazy("LazyProbeB") { built++; SimpleViewAdapter { c -> View(c) } }
        val eager = SimpleViewAdapter { c -> View(c) }
        ViewFactoryRegistry.register("LazyProbeB", eager)
        assertSame(eager, ViewFactoryRegistry.getAdapter("LazyProbeB"))
        assertEquals(0, built)
        var later = 0
        ViewFactoryRegistry.registerLazy("LazyProbeB") { later++; SimpleViewAdapter { c -> View(c) } }
        assertNotNull(ViewFactoryRegistry.getAdapter("LazyProbeB"))
        assertEquals("the later lazy registration wins", 1, later)
    }

    @Test fun aMissingViewClassLeavesTheTypeUnregisteredInsteadOfThrowing() {
        ViewFactoryRegistry.registerLazy("LazyProbeC") { throw NoClassDefFoundError("not.in.this.Version") }
        assertNull(ViewFactoryRegistry.getAdapter("LazyProbeC"))
        assertTrue("dropped after the failed build", !ViewFactoryRegistry.isRegistered("LazyProbeC"))
    }

    @Test fun anUnknownTypeFallsBackToTheFrameLayoutAdapter() {
        com.morpho.view.widgets.CoreWidgets.register()
        assertNull(ViewFactoryRegistry.getAdapter("LazyProbeD"))
        assertSame(ViewFactoryRegistry.getAdapter("FrameLayout"), ViewFactoryRegistry.getAdapterOrFallback("LazyProbeD"))
    }
}
