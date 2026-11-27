package com.morpho.control

import android.view.View
import android.widget.Button
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FindByTagTest {
    private fun tree(): View {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        val node = LayoutNode(type = "LinearLayout", attributes = mapOf("tag" to "root_tag"), children = listOf(
            LayoutNode(type = "TextView", attributes = mapOf("tag" to "row", "text" to "a")),
            LayoutNode(type = "Button", attributes = mapOf("tag" to "submit")),
            LayoutNode(type = "TextView", attributes = mapOf("tag" to "row", "text" to "b"))))
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    }

    @Test fun findsByTagFirstMatchAndRootItself() {
        val root = tree()
        assertSame(root, MorphoView.findByTag(root, "root_tag"))
        assertEquals("a", (MorphoView.findByTag(root, "row") as TextView).text.toString())
        assertNull(MorphoView.findByTag(root, "missing"))
    }

    @Test fun typedAndAll() {
        val root = tree()
        assertEquals(true, MorphoView.findAsByTag<Button>(root, "submit") != null)
        assertNull(MorphoView.findAsByTag<Button>(root, "row"))
        assertEquals(2, MorphoView.findAllByTag(root, "row").size)
    }
}
