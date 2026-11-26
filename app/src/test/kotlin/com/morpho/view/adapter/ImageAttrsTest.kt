package com.morpho.view.adapter

import android.widget.ImageView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class ImageAttrsTest {
    @Test fun scaleTypeAndBoundsAreApplied() {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        val node = LayoutNode(type = "ImageView", attributes = mapOf(
            "scaleType" to "centerCrop", "adjustViewBounds" to true, "maxWidth" to 120, "maxHeight" to 80))
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(node)) as ImageView
        assertEquals(ImageView.ScaleType.CENTER_CROP, v.scaleType)
        assertTrue(v.adjustViewBounds)
        assertEquals(120, v.maxWidth); assertEquals(80, v.maxHeight)
    }
}
