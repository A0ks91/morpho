package com.morpho.core.inflate

import android.widget.FrameLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import android.util.SparseArray
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** setLayerType exists since API 11, so cacheLayer must work on every supported API, not only 29+. */
@RunWith(RobolectricTestRunner::class)
class RenderNodeFastPathTest {
    @Test @Config(sdk = [28]) fun cacheLayerAppliesBelowApi29() {
        val v = FrameLayout(RuntimeEnvironment.getApplication())
        val attrs = SparseArray<Any?>().apply { put(Attr.CACHE_LAYER, true) }
        RenderNodeFastPath.applyIfMarked(v, ViewBlueprint(type = "FrameLayout", id = null, attrs = attrs))
        assertEquals(android.view.View.LAYER_TYPE_HARDWARE, v.layerType)
    }
}
