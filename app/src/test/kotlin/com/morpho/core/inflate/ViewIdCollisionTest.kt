package com.morpho.core.inflate

import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ViewIdCollisionTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx); ViewPool.reset()
    }

    private fun tree(a: String, b: String) = LayoutNode(
        type = "LinearLayout", id = "root",
        children = listOf(LayoutNode(type = "TextView", id = a), LayoutNode(type = "TextView", id = b)),
    )

    @Test fun twoDifferentIdsWithTheSameHashFailWithAClearError() {
        // "Aa" and "BB" have the same String.hashCode.
        assertEquals("Aa".hashCode(), "BB".hashCode())
        assertEquals(ViewInflator.stableViewId("Aa"), ViewInflator.stableViewId("BB"))
        try {
            ViewInflator(ctx).inflate(BlueprintCompiler().compile(tree("Aa", "BB")))
            fail("expected a collision error")
        } catch (e: com.morpho.core.error.MorphoInflateException) {
            assertTrue(e.message!!.contains("\"Aa\"") && e.message!!.contains("\"BB\""))
        }
    }

    @Test fun uniqueIdsInflateAndKeepDistinctViewIds() {
        val root = ViewInflator(ctx).inflate(BlueprintCompiler().compile(tree("one", "two"))) as android.view.ViewGroup
        assertNotEquals(root.getChildAt(0).id, root.getChildAt(1).id)
        assertEquals(ViewInflator.stableViewId("one"), root.getChildAt(0).id)
    }

    @Test fun reusedPooledViewsKeepTheirOwnUniqueIds() {
        fun release(v: android.view.View) {
            if (v is android.view.ViewGroup) { for (i in v.childCount - 1 downTo 0) release(v.getChildAt(i)); v.removeAllViews() }
            MorphoTags.getViewType(v)?.let { ViewPool.release(it, v) }
        }
        release(ViewInflator(ctx).inflate(BlueprintCompiler().compile(tree("x1", "x2"))))
        val root = ViewInflator(ctx).inflate(BlueprintCompiler().compile(tree("y1", "y2"))) as android.view.ViewGroup
        val ids = (0 until root.childCount).map { root.getChildAt(it).id }
        assertEquals(listOf(ViewInflator.stableViewId("y1"), ViewInflator.stableViewId("y2")), ids)
    }

    @Test fun sameIdTwiceIsNotACollision() {
        ViewInflator(ctx).inflate(BlueprintCompiler().compile(tree("dup", "dup")))
    }
}
