package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class InsetPaddingTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(attrs: String): View {
        val json = """{"version":1,"root":{"type":"NavigationRailView","attributes":{$attrs},"layoutParams":{"width":"wrap_content","height":"match_parent"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    private fun dispatch(v: View, top: Int, bottom: Int) {
        val ins = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.systemBars(), Insets.of(0, top, 0, bottom)).build()
        ViewCompat.dispatchApplyWindowInsets(v, ins)
    }

    @Test fun topAndBottomInsetsAddToPaddingWithoutStacking() {
        val v = inflate("\"paddingTopSystemWindowInsets\":true,\"paddingBottomSystemWindowInsets\":true,\"paddingTop\":4")
        dispatch(v, 30, 20); dispatch(v, 30, 20)
        assertEquals(4 + 30, v.paddingTop)
        assertEquals(20, v.paddingBottom)
    }

    @Test fun unflaggedSideIsUntouched() {
        val v = inflate("\"paddingTopSystemWindowInsets\":true")
        dispatch(v, 30, 20)
        assertEquals(0, v.paddingBottom)
    }

    @Test fun poolReleaseRestoresPaddingAndStopsListening() {
        com.morpho.core.pool.ViewPool.reset()
        val v = com.morpho.core.pool.ViewPool.acquire(ctx, "NavigationRailView") as View
        val bp = BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"NavigationRailView","attributes":{"paddingTopSystemWindowInsets":true}}}""".byteInputStream()))
        @Suppress("UNCHECKED_CAST") val a = com.morpho.core.view.ViewFactoryRegistry.getAdapterOrFallback("NavigationRailView")!! as com.morpho.view.adapter.ViewAdapter<View>
        a.applyAttributes(v, bp); dispatch(v, 30, 0)
        com.morpho.core.pool.ViewPool.release("NavigationRailView", v)
        val again = com.morpho.core.pool.ViewPool.acquire(ctx, "NavigationRailView") as View
        dispatch(again, 50, 0)
        val control = inflate("\"text\":\"x\"")
        dispatch(control, 50, 0)
        assertEquals(control.paddingTop, again.paddingTop)
    }
}
