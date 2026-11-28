package com.morpho.core.interaction

import android.widget.Button
import com.morpho.core.events.ActionHandler
import com.morpho.core.events.ActionRegistry
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Re-binding a view with a blueprint that declares no events must remove the
 * events the previous blueprint installed; otherwise a patched or recycled
 * view keeps firing stale actions (full review F5).
 */
@RunWith(RobolectricTestRunner::class)
class InteractionStaleEventsTest {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private var fired = 0

    @Before fun registerAction() {
        fired = 0
        ActionRegistry.register("count", object : ActionHandler {
            override fun handle(context: android.content.Context, view: android.view.View, binding: com.morpho.core.parser.ActionBinding) { fired++ }
        })
    }

    private fun bp(withClick: Boolean) = ViewBlueprint(
        type = "Button",
        id = null,
        interactKeys = if (withClick) intArrayOf(Attr.ON_CLICK) else intArrayOf(),
        interactActions = if (withClick) arrayOf(ActionBinding("count")) else emptyArray()
    )

    @Test fun rebindingWithoutEventsClearsStaleOnes() {
        val view = Button(ctx)
        InteractionController().bind(view, bp(withClick = true))
        view.performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(1, fired)

        InteractionController().bind(view, bp(withClick = false))
        // Past the dispatcher's default debounce window so a stale listener would really fire.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(5, java.util.concurrent.TimeUnit.SECONDS)
        view.performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(1, fired)
    }

    @Test fun patchDroppingOneEventRemovesItsListenerAndKeepsTheOther() {
        val view = Button(ctx)
        val both = ViewBlueprint(
            type = "Button", id = null,
            interactKeys = intArrayOf(Attr.ON_CLICK, Attr.ON_LONG_CLICK),
            interactActions = arrayOf(ActionBinding("count"), ActionBinding("count")),
        )
        val longOnly = ViewBlueprint(
            type = "Button", id = null,
            interactKeys = intArrayOf(Attr.ON_LONG_CLICK),
            interactActions = arrayOf(ActionBinding("count")),
        )
        InteractionController().bind(view, both)
        org.junit.Assert.assertTrue(view.hasOnClickListeners())
        InteractionController().bind(view, longOnly)
        org.junit.Assert.assertFalse("dropped onClick must not leave a click listener", view.hasOnClickListeners())
        org.junit.Assert.assertTrue("onLongClick is still declared", view.performLongClick())
    }
}
