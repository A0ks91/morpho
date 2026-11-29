package com.morpho.core.pool

import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Releasing a Spinner, ListView or GridView used to throw: AdapterView refuses setOnClickListener, and reset called it. */
@RunWith(RobolectricTestRunner::class)
class ViewPoolAdapterViewResetTest {
    private val ctx = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    @Test fun adapterViewsCanBeReleasedAndReused() {
        for (type in listOf("Spinner", "ListView", "GridView")) {
            val v = ViewPool.acquire(ctx, type)
            ViewPool.release(type, v)
            assertSame("$type comes back from the pool", v, ViewPool.acquire(ctx, type))
        }
    }
}
