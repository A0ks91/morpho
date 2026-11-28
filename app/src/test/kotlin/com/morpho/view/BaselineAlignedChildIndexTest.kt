package com.morpho.view

import android.view.ContextThemeWrapper
import android.widget.LinearLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BaselineAlignedChildIndexTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(attrs: String, kids: Int): LinearLayout {
        val children = (1..kids).joinToString(",") { """{"type":"TextView","attributes":{"text":"c$it"}}""" }
        val json = """{"version":1,"root":{"type":"LinearLayout","attributes":{$attrs},"children":[$children]}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as LinearLayout
    }

    @Test fun theIndexIsAppliedOnceTheChildrenExist() {
        assertEquals(2, inflate("\"baselineAlignedChildIndex\":2", 3).baselineAlignedChildIndex)
    }

    @Test fun anIndexWithNoChildBehindItIsSkippedWithoutThrowing() {
        assertEquals(-1, inflate("\"baselineAlignedChildIndex\":5", 2).baselineAlignedChildIndex)
        assertEquals(-1, inflate("\"baselineAlignedChildIndex\":-3", 2).baselineAlignedChildIndex)
    }

    private fun compat(attrs: String, kids: Int): androidx.appcompat.widget.LinearLayoutCompat {
        val children = (1..kids).joinToString(",") { """{"type":"TextView","attributes":{"text":"c$it"}}""" }
        val json = """{"version":1,"root":{"type":"LinearLayoutCompat","attributes":{$attrs},"children":[$children]}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as androidx.appcompat.widget.LinearLayoutCompat
    }

    @Test fun linearLayoutCompatTakesTheIndexToo() {
        assertEquals(1, compat("\"baselineAlignedChildIndex\":1", 3).baselineAlignedChildIndex)
        assertEquals(-1, compat("\"baselineAlignedChildIndex\":9", 2).baselineAlignedChildIndex)
    }

    @Test fun aViewThatTookTheIndexNeverReachesALayoutWithoutOne() {
        ViewPool.reset()
        val withIndex = inflate("\"baselineAlignedChildIndex\":1", 2)
        ViewPool.release("LinearLayout", withIndex)
        val next = ViewPool.acquire(ctx, "LinearLayout", null, false)
        assertNotSame(withIndex, next)
        assertEquals(-1, (next as LinearLayout).baselineAlignedChildIndex)
        val plain = inflate("\"orientation\":\"vertical\"", 1)
        ViewPool.release("LinearLayout", plain)
        assertSame(plain, ViewPool.acquire(ctx, "LinearLayout", null, false))
    }

    @Test fun aViewThatTookTheIndexIsReusedOnlyForALayoutWithTheSameIndex() {
        ViewPool.reset()
        val first = inflate("\"baselineAlignedChildIndex\":1", 2)
        ViewPool.release("LinearLayout", first)
        val second = inflate("\"baselineAlignedChildIndex\":1", 3)
        assertSame(first, second)
        assertEquals(1, second.baselineAlignedChildIndex)
        assertEquals(3, second.childCount)
    }

    @Test fun aViewHoldingADifferentIndexIsNeverReusedForAnother() {
        ViewPool.reset()
        val first = inflate("\"baselineAlignedChildIndex\":1", 2)
        ViewPool.release("LinearLayout", first)
        val second = inflate("\"baselineAlignedChildIndex\":0", 2)
        assertNotSame(first, second)
        assertEquals(0, second.baselineAlignedChildIndex)
        // the first one is still waiting for a layout that wants index 1
        assertSame(first, inflate("\"baselineAlignedChildIndex\":1", 2))
    }

    @Test fun aReusedViewWithTooFewChildrenForItsHeldIndexIsNotPooledAgain() {
        ViewPool.reset()
        val v = inflate("\"baselineAlignedChildIndex\":1", 2)
        v.removeAllViews()
        val bp = BlueprintCompiler().compile(MoshiStreamingParser().parse("""{"version":1,"root":{"type":"LinearLayout","attributes":{"baselineAlignedChildIndex":1},"children":[{"type":"TextView"},{"type":"TextView"}]}}""".byteInputStream()))
        com.morpho.view.adapter.PostChildrenAttrs.apply(v, bp)
        ViewPool.release("LinearLayout", v)
        assertNotSame(v, inflate("\"baselineAlignedChildIndex\":1", 2))
    }

    @Test fun linearLayoutCompatIsPooledAndReusedTheSameWay() {
        ViewPool.reset()
        val first = compat("\"baselineAlignedChildIndex\":1", 2)
        ViewPool.release("LinearLayoutCompat", first)
        assertSame(first, compat("\"baselineAlignedChildIndex\":1", 2))
    }
}
