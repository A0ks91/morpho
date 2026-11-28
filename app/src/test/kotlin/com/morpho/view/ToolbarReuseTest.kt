package com.morpho.view

import androidx.appcompat.widget.Toolbar
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.view.adapter.ToolbarAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ToolbarReuseTest {
    private val ctx: android.content.Context = android.view.ContextThemeWrapper(RuntimeEnvironment.getApplication(), androidx.appcompat.R.style.Theme_AppCompat)

    private fun bp(attrs: Map<String, Any>) = BlueprintCompiler().compile(LayoutNode(type = "Toolbar", id = "t", attributes = attrs))

    @Test fun aReusedToolbarDropsTheOldTitleSubtitleAndMenu() {
        val adapter = ToolbarAdapter()
        val v = adapter.createView(ctx) as Toolbar
        adapter.applyAttributes(v, bp(mapOf("title" to "Inbox", "subtitle" to "3 new", "menuItems" to "Search,Sort")))
        assertEquals("Inbox", v.title.toString())
        assertEquals(2, v.menu.size())
        adapter.applyAttributes(v, bp(emptyMap()))
        assertNull(v.title)
        assertNull(v.subtitle)
        assertEquals(0, v.menu.size())
    }
}
