package com.morpho.control

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.list.MorphoListAdapter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
class ControlAndListTest {
    private fun inflate(node: LayoutNode): View {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    }

    @Test fun findSetGetAndListeners() {
        val root = inflate(LayoutNode(type = "SwipeRefreshLayout", id = "swipe", children = listOf(
            LayoutNode(type = "TextView", id = "title", attributes = mapOf("text" to "a")))))
        assertTrue(MorphoView.find(root, "swipe") === root)
        val tv = MorphoView.findAs<TextView>(root, "title")!!
        assertEquals("a", MorphoView.get(tv, "text"))
        assertTrue(MorphoView.set(tv, "text", "b"))
        assertEquals("b", tv.text.toString()); assertEquals("b", MorphoView.get(tv, "text"))
        assertFalse(MorphoView.set(tv, "noSuchAttribute", 1))
        assertNull(MorphoView.find(root, "missing"))
        var refreshed = false
        assertTrue(MorphoView.onRefresh(root, "swipe") { refreshed = true })
        assertTrue(MorphoView.setRefreshing(root, "swipe", true)); assertTrue((root as SwipeRefreshLayout).isRefreshing)
        var seen = ""
        assertTrue(MorphoView.onTextChanged(root, "title") { seen = it.toString() })
        tv.text = "zz"; assertEquals("zz", seen)
        assertEquals(1, MorphoView.findAllOfType(root, "TextView").size)
        assertFalse(refreshed)
    }

    @Test fun recyclerLayoutManagers() {
        fun rv(attrs: Map<String, Any>) = inflate(LayoutNode(type = "RecyclerView", attributes = attrs)) as RecyclerView
        assertTrue(rv(emptyMap()).layoutManager is LinearLayoutManager)
        val g = rv(mapOf("layoutManager" to "grid", "spanCount" to 3, "orientation" to "horizontal")).layoutManager as GridLayoutManager
        assertEquals(3, g.spanCount); assertEquals(RecyclerView.HORIZONTAL, g.orientation)
        val s = rv(mapOf("layoutManager" to "staggered", "spanCount" to 2)).layoutManager as StaggeredGridLayoutManager
        assertEquals(2, s.spanCount)
        val l = rv(mapOf("reverseLayout" to true)).layoutManager as LinearLayoutManager
        assertTrue(l.reverseLayout)
    }

    @Test fun recyclerCarouselLayoutManagers() {
        fun rv(attrs: Map<String, Any>) = inflate(LayoutNode(type = "RecyclerView", attributes = attrs)) as RecyclerView
        val c = rv(mapOf("layoutManager" to "carousel")).layoutManager as com.google.android.material.carousel.CarouselLayoutManager
        assertEquals(RecyclerView.VERTICAL, c.orientation)
        val h = rv(mapOf("layoutManager" to "hero", "orientation" to "horizontal")).layoutManager
        assertTrue(h is com.google.android.material.carousel.CarouselLayoutManager)
        assertEquals(RecyclerView.HORIZONTAL, (h as com.google.android.material.carousel.CarouselLayoutManager).orientation)
        for (name in listOf("multibrowse", "uncontained", "fullscreen")) {
            assertTrue(rv(mapOf("layoutManager" to name)).layoutManager is com.google.android.material.carousel.CarouselLayoutManager)
        }
        // A patch with the same kind and orientation keeps the manager, so scroll state survives.
        val list = rv(mapOf("layoutManager" to "carousel"))
        val first = list.layoutManager
        assertTrue(com.morpho.view.adapter.ListLayoutManagers.resolve("carousel", list.context, RecyclerView.VERTICAL, false, 2, first) === first)
    }

    @Test fun listAdapterBindsClicksHeadersAndDiff() {
        val ctx = RuntimeEnvironment.getApplication()
        data class Row(val id: Int, val name: String)
        val adapter = MorphoListAdapter<Row>(
            sameItem = { a, b -> a.id == b.id },
            createItemView = { p, _ -> TextView(p.context) },
            bindItem = { v, item, _ -> (v as TextView).text = item.name },
        )
        var clicked: Row? = null
        adapter.onItemClick = { item, _, _ -> clicked = item }
        val header = View(ctx)
        adapter.addHeader(header)
        val rv = RecyclerView(ctx).apply { layoutManager = LinearLayoutManager(ctx); this.adapter = adapter }
        adapter.submitList(listOf(Row(1, "one"), Row(2, "two")))
        settleUntil { adapter.itemCount == 3 }
        assertEquals(3, adapter.itemCount)
        rv.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY))
        rv.layout(0, 0, 500, 500)
        val holderView = rv.findViewHolderForAdapterPosition(1)!!.itemView as TextView
        assertEquals("one", holderView.text.toString())
        holderView.performClick(); assertEquals(Row(1, "one"), clicked)
        adapter.submitList(listOf(Row(2, "TWO")))
        settleUntil { adapter.itemCount == 2 }
        assertEquals(2, adapter.itemCount); assertEquals("TWO", adapter.itemAt(0)!!.name)
    }

    /** The list diff runs on a background executor: idle the main looper until the condition holds instead of sleeping a fixed time. */
    private fun settleUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!condition() && System.nanoTime() < end) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
        ShadowLooper.idleMainLooper()
    }
}
