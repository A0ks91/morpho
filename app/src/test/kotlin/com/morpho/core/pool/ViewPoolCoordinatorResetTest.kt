package com.morpho.core.pool

import android.view.ContextThemeWrapper
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A status bar background set by a layout must not reach the next screen that reuses the CoordinatorLayout. */
@RunWith(RobolectricTestRunner::class)
class ViewPoolCoordinatorResetTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    @Test fun statusBarBackgroundIsCleared() {
        val v = ViewPool.acquire(ctx, "CoordinatorLayout") as CoordinatorLayout
        val before = v.statusBarBackground
        val adapter = ViewFactoryRegistry.getAdapterByView(v)!!
        @Suppress("UNCHECKED_CAST")
        (adapter as com.morpho.view.adapter.ViewAdapter<android.view.View>).applyAttributes(
            v,
            BlueprintCompiler().compile(com.morpho.core.parser.LayoutNode(type = "CoordinatorLayout", id = "c", attributes = mapOf("statusBarBackground" to "#FF0000"))),
        )
        assertNotNull(v.statusBarBackground)
        ViewPool.release("CoordinatorLayout", v)
        val again = ViewPool.acquire(ctx, "CoordinatorLayout") as CoordinatorLayout
        org.junit.Assert.assertEquals(before, again.statusBarBackground)
    }
}
