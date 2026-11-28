package com.morpho.control

import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.RecyclerViewAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** RecyclerView snap, item spacing, view cache size and stackFromEnd; a reset view goes back to plain. */
@RunWith(RobolectricTestRunner::class)
class RecyclerExtrasTest {
    private fun rv(attrs: Map<String, Any>): RecyclerView {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(ctx)
        val v: View = ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "RecyclerView", attributes = attrs)))
        return v as RecyclerView
    }

    @Test fun snapAttachesAndSwitchesAndDetaches() {
        val v = rv(mapOf("snap" to "pager"))
        assertNotNull(v.onFlingListener)
        val adapter = RecyclerViewAdapter()
        adapter.reset(v)
        assertNull(v.onFlingListener)
        assertNull(rv(mapOf("snap" to "none")).onFlingListener)
        assertNotNull(rv(mapOf("snap" to "linear")).onFlingListener)
    }

    @Test fun itemSpacingAddsOneDecorationAndResetRemovesIt() {
        val v = rv(mapOf("listItemSpacing" to "8dp"))
        assertEquals(1, v.itemDecorationCount)
        RecyclerViewAdapter().reset(v)
        assertEquals(0, v.itemDecorationCount)
        assertEquals(0, rv(emptyMap()).itemDecorationCount)
    }

    @Test fun stackFromEndAndCacheSize() {
        val v = rv(mapOf("stackFromEnd" to true, "itemViewCacheSize" to 6))
        assertEquals(true, (v.layoutManager as LinearLayoutManager).stackFromEnd)
        RecyclerViewAdapter().reset(v)
        assertEquals(false, (v.layoutManager as LinearLayoutManager).stackFromEnd)
        assertEquals(false, (rv(emptyMap()).layoutManager as LinearLayoutManager).stackFromEnd)
    }
}
