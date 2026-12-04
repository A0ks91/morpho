package com.morpho.core.pool

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test fun unknownTypeFallsBackToAContainer() {
        val view = ViewPool.acquire(context, "NoSuchWidget")
        assertTrue(view is android.view.ViewGroup)
    }

    @Test fun recycledSeekBarDropsChangeListener() {
        val view = ViewPool.acquire(context, "SeekBar") as android.widget.SeekBar
        val fired = java.util.concurrent.atomic.AtomicBoolean(false)
        view.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: android.widget.SeekBar, p: Int, u: Boolean) { fired.set(true) }
            override fun onStartTrackingTouch(s: android.widget.SeekBar) {}
            override fun onStopTrackingTouch(s: android.widget.SeekBar) {}
        })
        ViewPool.release("SeekBar", view)

        val again = ViewPool.acquire(context, "SeekBar") as android.widget.SeekBar
        assertSame(view, again)
        again.progress = 33
        assertFalse("recycled SeekBar must not keep its old listener", fired.get())
    }

    @Test fun recycledRatingBarDropsChangeListener() {
        val view = ViewPool.acquire(context, "RatingBar") as android.widget.RatingBar
        val fired = java.util.concurrent.atomic.AtomicBoolean(false)
        view.setOnRatingBarChangeListener { _, _, _ -> fired.set(true) }
        ViewPool.release("RatingBar", view)

        val again = ViewPool.acquire(context, "RatingBar") as android.widget.RatingBar
        assertSame(view, again)
        again.rating = 4f
        assertFalse("recycled RatingBar must not keep its old listener", fired.get())
    }

    /** True click listener presence via the public API: performClick on a reset view has no handler. */
    private fun getListenerInfo(v: View): Any? = if (v.hasOnClickListeners()) Any() else null

    @Test fun recycledViewCarriesNoMorphoTags() {
        val view = ViewPool.acquire(context, "TextView") as TextView
        com.morpho.core.inflate.MorphoTags.setBlueprintId(view, "gone")
        com.morpho.core.inflate.MorphoTags.setViewType(view, "TextView")
        com.morpho.core.inflate.MorphoTags.setInteractionData(view, Any())
        com.morpho.core.inflate.MorphoTags.setAppliedBlueprint(view, com.morpho.core.parser.ViewBlueprint("TextView", "t"))
        ViewPool.release("TextView", view)

        assertNull(com.morpho.core.inflate.MorphoTags.getBlueprintId(view))
        assertNull(com.morpho.core.inflate.MorphoTags.getViewType(view))
        assertNull(com.morpho.core.inflate.MorphoTags.getInteractionData(view))
        assertNull(com.morpho.core.inflate.MorphoTags.getAppliedBlueprint(view))
    }
}
