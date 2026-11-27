package com.morpho.view

import android.os.Looper
import android.view.ContextThemeWrapper
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.DelayedCircularProgress
import com.morpho.view.adapter.ProgressDelayer
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class ProgressDelaysTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Test fun showWaitsAndHideBeforeThatCancels() {
        val v = android.view.View(ctx); var shows = 0; var hides = 0
        val d = ProgressDelayer(v, { shows++ }, { hides++ }); d.showDelay = 100
        d.show(); advance(50); assertEquals(0, shows)
        d.hide(); advance(200); assertEquals(0, shows)
        d.show(); advance(120); assertEquals(1, shows)
    }

    @Test fun hideWaitsForMinimumTime() {
        val v = android.view.View(ctx); var hides = 0
        val d = ProgressDelayer(v, { }, { hides++ }); d.minHideDelay = 300
        d.show(); advance(100); d.hide(); advance(100); assertEquals(0, hides)
        advance(150); assertEquals(1, hides)
    }

    @Test fun noDelaysPassThrough() {
        val v = android.view.View(ctx); var shows = 0; var hides = 0
        val d = ProgressDelayer(v, { shows++ }, { hides++ })
        d.show(); d.hide(); assertEquals(1, shows); assertEquals(1, hides)
    }

    @Test fun attrsReachTheIndicator() {
        BuiltinAdapters.registerAll(ctx)
        val json = """{"version":1,"root":{"type":"CircularProgressIndicator","attributes":{"showDelay":120,"minHideDelay":340},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}"""
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as DelayedCircularProgress
        assertEquals(120, v.delayer.showDelay); assertEquals(340, v.delayer.minHideDelay)
    }
}
