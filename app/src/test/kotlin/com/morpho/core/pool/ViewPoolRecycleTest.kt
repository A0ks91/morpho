package com.morpho.core.pool

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViewPoolRecycleTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    @Test fun releasedViewIsReusedAndReset() {
        val view = ViewPool.acquire(context, "TextView") as TextView
        view.text = "stale"
        view.setOnClickListener { }
        ViewPool.release("TextView", view)

        val again = ViewPool.acquire(context, "TextView")
        assertSame(view, again)
        assertNull("listeners must be cleared on recycle", getListenerInfo(again))
    }

    @Test fun releaseDetachesFromParent() {
        val parent = FrameLayout(context)
        val view = ViewPool.acquire(context, "TextView")
        parent.addView(view)
        ViewPool.release("TextView", view)
        assertNull(view.parent)
    }

    @Test fun unknownTypeFailsLoudly() {
        val result = runCatching { ViewPool.acquire(context, "NoSuchWidget") }
        assertNotNull(result.exceptionOrNull())
    }

    /** True click listener presence via the public API: performClick on a reset view has no handler. */
    private fun getListenerInfo(v: View): Any? = if (v.hasOnClickListeners()) Any() else null
}
