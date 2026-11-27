package com.morpho.core.interaction

import android.widget.Button
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Review round 4 F14: binding a second event must not drop the first. */
@RunWith(RobolectricTestRunner::class)
class BindDirectMergeTest {
    @Test fun secondEventKeepsFirst() {
        val v = Button(RuntimeEnvironment.getApplication())
        InteractionController.Companion.bindDirect(v, Attr.ON_CLICK, "tap")
        InteractionController.Companion.bindDirect(v, Attr.ON_LONG_CLICK, "hold")
        val tag = MorphoTags.getInteractionData(v) as InteractionTag
        assertEquals("tap", tag.get(Attr.ON_CLICK)?.action)
        assertEquals("hold", tag.get(Attr.ON_LONG_CLICK)?.action)
    }
}
