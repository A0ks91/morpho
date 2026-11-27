package com.morpho.view

import android.os.Looper
import android.view.ContextThemeWrapper
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.DelayedCircularProgress
import com.morpho.view.adapter.DelayedLinearProgress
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

    @Test fun plainSetVisibilityIsDelayedToo() {
        val v = DelayedCircularProgress(ctx)
        v.delayer.showDelay = 100; v.delayer.minHideDelay = 300
        v.visibility = android.view.View.GONE; advance(10)
        v.visibility = android.view.View.VISIBLE
        assertEquals(android.view.View.GONE, v.visibility); advance(50); assertEquals(android.view.View.GONE, v.visibility)
        advance(60); assertEquals(android.view.View.VISIBLE, v.visibility)
        v.visibility = android.view.View.GONE
        assertEquals(android.view.View.VISIBLE, v.visibility)
        advance(200); assertEquals(android.view.View.VISIBLE, v.visibility)
        advance(150); assertEquals(android.view.View.GONE, v.visibility)
    }

    @Test fun hideBeforeShowDelayNeverShows() {
        val v = DelayedLinearProgress(ctx)
        v.delayer.showDelay = 100
        v.visibility = android.view.View.GONE
        v.visibility = android.view.View.VISIBLE; advance(40)
        v.visibility = android.view.View.GONE; advance(300)
        assertEquals(android.view.View.GONE, v.visibility)
    }

    @Test fun layoutVisibleFromStartWaitsShowDelay() {
        BuiltinAdapters.registerAll(ctx)
        val json = """{"version":1,"root":{"type":"CircularProgressIndicator","attributes":{"showDelay":120},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}"""
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
        assertEquals(android.view.View.INVISIBLE, v.visibility); advance(150); assertEquals(android.view.View.VISIBLE, v.visibility)
    }

    @Test fun explicitShowHideDoNotRecurse() {
        val v = DelayedCircularProgress(ctx); v.delayer.showDelay = 50
        v.show(); advance(80); v.hide(); advance(400)
        assertEquals(true, v.visibility == android.view.View.VISIBLE || v.visibility == android.view.View.INVISIBLE || v.visibility == android.view.View.GONE)
    }

    @Test fun poolResetClearsDelaysAndShows() {
        BuiltinAdapters.registerAll(ctx)
        com.morpho.core.pool.ViewPool.reset()
        val json = """{"version":1,"root":{"type":"CircularProgressIndicator","attributes":{"showDelay":500,"minHideDelay":500},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}"""
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as DelayedCircularProgress
        com.morpho.core.pool.ViewPool.reset(v)
        assertEquals(0, v.delayer.showDelay); assertEquals(android.view.View.VISIBLE, v.visibility)
        advance(600); assertEquals(android.view.View.VISIBLE, v.visibility)
    }

    private fun inflateWith(attrs: String) = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(
        """{"version":1,"root":{"type":"CircularProgressIndicator","attributes":{$attrs},"layoutParams":{"width":"wrap_content","height":"wrap_content"}}}""".byteInputStream())))

    @Test fun attrOrderDoesNotMatter() {
        BuiltinAdapters.registerAll(ctx)
        for (attrs in listOf("\"visibility\":\"visible\",\"showDelay\":120", "\"showDelay\":120,\"visibility\":\"visible\"")) {
            val v = inflateWith(attrs)
            assertEquals(attrs, android.view.View.INVISIBLE, v.visibility)
            advance(150); assertEquals(attrs, android.view.View.VISIBLE, v.visibility)
        }
    }

    @Test fun setVisibilityBeforeDelayAttrIsStillDelayed() {
        val v = DelayedCircularProgress(ctx)
        v.visibility = android.view.View.VISIBLE
        v.delayer.showDelay = 100
        assertEquals(android.view.View.INVISIBLE, v.visibility); advance(120); assertEquals(android.view.View.VISIBLE, v.visibility)
    }

    @Test fun detachDuringShowWaitDoesNotLeaveItInvisible() {
        val v = DelayedCircularProgress(ctx); v.delayer.showDelay = 200
        v.visibility = android.view.View.GONE; v.visibility = android.view.View.VISIBLE
        v.delayer.detach(); advance(500)
        assertEquals(android.view.View.VISIBLE, v.visibility)
    }

    @Test fun detachDuringHideWaitFinishesTheHide() {
        val v = DelayedCircularProgress(ctx); v.delayer.minHideDelay = 300
        v.visibility = android.view.View.VISIBLE; v.delayer.detach()
        v.visibility = android.view.View.GONE; v.delayer.detach(); advance(600)
        assertEquals(android.view.View.GONE, v.visibility)
    }
}
