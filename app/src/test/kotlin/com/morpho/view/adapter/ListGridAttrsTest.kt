package com.morpho.view.adapter

import android.view.View
import android.widget.GridView
import android.widget.ListView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ListGridAttrsTest {
    private fun inflate(node: LayoutNode): View {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    }

    @Test fun gridViewAttrs() {
        val g = inflate(LayoutNode(type = "GridView", attributes = mapOf(
            "numColumns" to 3, "horizontalSpacing" to 7, "verticalSpacing" to 9, "columnWidth" to 120))) as GridView
        // GridView getters report layout-time values, so read the requested fields.
        fun req(name: String) = GridView::class.java.getDeclaredField(name).apply { isAccessible = true }.getInt(g)
        assertEquals(3, req("mRequestedNumColumns")); assertEquals(7, req("mRequestedHorizontalSpacing"))
        assertEquals(9, req("mVerticalSpacing")); assertEquals(120, req("mRequestedColumnWidth"))
    }

    @Test fun listViewAttrs() {
        val l = inflate(LayoutNode(type = "ListView", attributes = mapOf(
            "dividerHeight" to 5, "choiceMode" to "multiple", "fastScrollEnabled" to true, "stackFromBottom" to true))) as ListView
        assertEquals(5, l.dividerHeight); assertEquals(ListView.CHOICE_MODE_MULTIPLE, l.choiceMode)
        assertTrue("stack", l.isStackFromBottom)
    }
}
