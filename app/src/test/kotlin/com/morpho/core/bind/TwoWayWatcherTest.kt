package com.morpho.core.bind

import android.content.Context
import android.widget.EditText
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Two-way text binding must not accumulate TextWatchers across re-binds, and
 * the pool reset must strip the watcher a binding installed (review round 4 F9).
 */
@RunWith(RobolectricTestRunner::class)
class TwoWayWatcherTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    private class CountingBindable : Bindable {
        var writes = 0
        override fun get(propId: Int): Any? = null
        override fun set(propId: Int, value: Any?) { writes++ }
    }

    private fun twoWayTextDecl() = BindingDeclaration(
        com.morpho.core.render.Attr.TEXT,
        ExpressionParser.parse("name"),
        isTwoWay = true
    )

    @Test
    fun rebindingReplacesTheInverseWatcher() {
        val binder = ViewDataBinder()
        val counting = CountingBindable()
        binder.bindViewModel(counting)
        val view = EditText(context)

        binder.bind(view, listOf(twoWayTextDecl()))
        binder.bind(view, listOf(twoWayTextDecl()))

        val before = counting.writes
        view.setText("x")
        assertEquals("one edit must write back exactly once", 1, counting.writes - before)
    }

    @Test
    fun poolResetStripsTheInverseWatcher() {
        val binder = ViewDataBinder()
        val counting = CountingBindable()
        binder.bindViewModel(counting)
        val view = EditText(context)
        binder.bind(view, listOf(twoWayTextDecl()))

        com.morpho.core.pool.ViewPool.reset(view)

        val before = counting.writes
        view.setText("y")
        assertEquals("a pooled view must not write into the old binder", 0, counting.writes - before)
    }

    @Test
    fun aSecondBinderStealsTheViewCleanly() {
        val first = ViewDataBinder()
        val firstCounting = CountingBindable()
        first.bindViewModel(firstCounting)
        val second = ViewDataBinder()
        val secondCounting = CountingBindable()
        second.bindViewModel(secondCounting)
        val view = EditText(context)

        first.bind(view, listOf(twoWayTextDecl()))
        second.bind(view, listOf(twoWayTextDecl()))

        val beforeFirst = firstCounting.writes
        val beforeSecond = secondCounting.writes
        view.setText("z")
        assertEquals(0, firstCounting.writes - beforeFirst)
        assertEquals(1, secondCounting.writes - beforeSecond)
    }
}
