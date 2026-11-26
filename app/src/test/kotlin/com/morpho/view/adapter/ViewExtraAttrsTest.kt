package com.morpho.view.adapter

import android.widget.FrameLayout
import android.widget.GridView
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
class ViewExtraAttrsTest {
    private fun inflate(type: String, attrs: Map<String, Any>): android.view.View {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = type, attributes = attrs)))
    }

    @Test fun cropToPadding() = assertTrue((inflate("ImageView", mapOf("cropToPadding" to true)) as ImageView).cropToPadding)

    @Test fun measureAllChildren() = assertTrue((inflate("FrameLayout", mapOf("measureAllChildren" to true)) as FrameLayout).measureAllChildren)

    @Test fun gridColumnWidth() {
        val g = inflate("GridView", mapOf("columnWidth" to 90)) as GridView
        val f = GridView::class.java.getDeclaredField("mRequestedColumnWidth").apply { isAccessible = true }
        assertEquals(90, f.getInt(g))
    }
}
