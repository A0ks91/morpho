package com.morpho.core.pool

import android.app.Activity
import android.content.Context
import android.widget.FrameLayout
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import org.junit.After
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ViewPoolActivityTest {
    private val type = "ActivityPoolView"

    @Before fun setUp() {
        ViewPool.reset()
        ViewFactoryRegistry.register(type, object : ViewAdapter<FrameLayout> {
            override fun createView(context: Context) = FrameLayout(context)
        })
    }

    @After fun tearDown() { ViewPool.reset() }

    @Test fun viewsOfAnotherActivityAreNotReused() {
        val a = Robolectric.buildActivity(Activity::class.java).create().get()
        val b = Robolectric.buildActivity(Activity::class.java).create().get()
        val v = ViewPool.acquire(a, type)
        ViewPool.release(type, v)
        val w = ViewPool.acquire(b, type)
        assertNotSame(v, w)
        assertSame(b, w.context)
    }

    @Test fun sameActivityStillReusesItsViews() {
        val a = Robolectric.buildActivity(Activity::class.java).create().get()
        val v = ViewPool.acquire(a, type)
        ViewPool.release(type, v)
        assertSame(v, ViewPool.acquire(a, type))
    }

    @Test fun dropViewsOfFreesAnActivitysPooledViews() {
        val a = Robolectric.buildActivity(Activity::class.java).create().get()
        ViewPool.release(type, ViewPool.acquire(a, type))
        assertEquals(1, ViewPool.getStats().totalViews)
        ViewPool.dropViewsOf(a)
        assertEquals(0, ViewPool.getStats().totalViews)
    }

    @Test fun applicationContextViewsStayShareable() {
        val app = RuntimeEnvironment.getApplication()
        val a = Robolectric.buildActivity(Activity::class.java).create().get()
        val v = ViewPool.acquire(app, type)
        ViewPool.release(type, v)
        assertSame(v, ViewPool.acquire(a, type))
    }
}
