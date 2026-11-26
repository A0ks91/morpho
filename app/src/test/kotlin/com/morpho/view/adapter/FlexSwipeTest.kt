package com.morpho.view.adapter

import android.view.View
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.JustifyContent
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
class FlexSwipeTest {
    private fun inflate(node: LayoutNode): View {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    }

    @Test fun flexContainerAndChildParams() {
        val child = LayoutNode(type = "View", layoutParams = mapOf("width" to 10, "height" to 10, "flexGrow" to 2, "order" to 3, "alignSelf" to "center"))
        val f = inflate(LayoutNode(type = "FlexboxLayout", attributes = mapOf(
            "flexDirection" to "column_reverse", "flexWrap" to "wrap", "justifyContent" to "space_between", "alignItems" to "center"),
            children = listOf(child))) as FlexboxLayout
        assertEquals(FlexDirection.COLUMN_REVERSE, f.flexDirection)
        assertEquals(FlexWrap.WRAP, f.flexWrap)
        assertEquals(JustifyContent.SPACE_BETWEEN, f.justifyContent)
        assertEquals(AlignItems.CENTER, f.alignItems)
        val lp = f.getChildAt(0).layoutParams as FlexboxLayout.LayoutParams
        assertEquals(2f, lp.flexGrow, 0f); assertEquals(3, lp.order); assertEquals(AlignItems.CENTER, lp.alignSelf)
    }

    @Test fun swipeRefreshAttrs() {
        val s = inflate(LayoutNode(type = "SwipeRefreshLayout", attributes = mapOf(
            "refreshing" to true, "colorScheme" to listOf("#FF0000", "#00FF00"), "distanceToTrigger" to 200))) as SwipeRefreshLayout
        assertTrue(s.isRefreshing)
    }
}
