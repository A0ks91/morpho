package com.morpho.view.adapter

import android.graphics.drawable.ColorDrawable
import androidx.cardview.widget.CardView
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.drawerlayout.widget.DrawerLayout
import androidx.viewpager2.widget.ViewPager2
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The androidx views in morpho-extras: padding that composes, orientation read one way, and no stale state on reuse. */
@RunWith(RobolectricTestRunner::class)
class ExtrasAttrRestoreTest {
    private val ctx = RuntimeEnvironment.getApplication()

    private fun compiled(
        type: String,
        vararg attrs: Pair<String, Any>,
    ): ViewBlueprint = BlueprintCompiler().compile(LayoutNode(type = type, id = "v", attributes = attrs.toMap()))

    /** The sparse store is the path a compiled blueprint's int attributes take too: getIntAttr reads it. */
    private fun sparse(
        type: String,
        vararg attrs: Pair<Int, Any>,
    ): ViewBlueprint {
        val bp = ViewBlueprint(type = type, id = "v")
        for ((key, value) in attrs) bp.setAttr(key, value)
        return bp
    }

    @Test fun `a uniform card padding is the base and one side overrides only itself`() {
        val view = CardView(ctx)
        CardViewAdapter().applyAttributes(
            view,
            sparse("CardView", Attr.CONTENT_PADDING to 8, Attr.CONTENT_PADDING_TOP to 20),
        )
        assertEquals(8, view.contentPaddingLeft)
        assertEquals(20, view.contentPaddingTop)
        assertEquals(8, view.contentPaddingRight)
        assertEquals(8, view.contentPaddingBottom)
    }

    @Test fun `a card side padding alone leaves the other sides at zero`() {
        val view = CardView(ctx)
        CardViewAdapter().applyAttributes(view, sparse("CardView", Attr.CONTENT_PADDING_START to 12))
        assertEquals(12, view.contentPaddingLeft)
        assertEquals(0, view.contentPaddingTop)
        assertEquals(0, view.contentPaddingRight)
        assertEquals(0, view.contentPaddingBottom)
    }

    @Test fun `a recycled card goes back to the values it was created with`() {
        val adapter = CardViewAdapter()
        val view = adapter.createView(ctx) as CardView
        adapter.captureDefaults(view)
        val createdRadius = view.radius
        val createdLeft = view.contentPaddingLeft
        val createdElevation = view.cardElevation

        view.radius = 12f
        view.cardElevation = 6f
        view.setContentPadding(5, 5, 5, 5)
        adapter.resetForPool(view)

        assertEquals(createdRadius, view.radius, 0f)
        assertEquals(createdElevation, view.cardElevation, 0f)
        assertEquals(createdLeft, view.contentPaddingLeft)
    }

    @Test fun `a view pager reads orientation the same way as a layout`() {
        val view = ViewPager2Adapter().createView(ctx) as ViewPager2
        ViewPager2Adapter().applyAttributes(view, compiled("ViewPager2", "orientation" to "vertical"))
        assertEquals(ViewPager2.ORIENTATION_VERTICAL, view.orientation)

        ViewPager2Adapter().applyAttributes(view, compiled("ViewPager2"))
        assertEquals(ViewPager2.ORIENTATION_HORIZONTAL, view.orientation)
    }

    @Test fun `a coordinator layout clears only the status bar background it set`() {
        val adapter = CoordinatorLayoutAdapter()

        val withOurs = adapter.createView(ctx) as CoordinatorLayout
        adapter.applyAttributes(withOurs, sparse("CoordinatorLayout", Attr.STATUS_BAR_BACKGROUND to android.R.color.black))
        assertNotNull(withOurs.statusBarBackground)
        adapter.resetForPool(withOurs)
        assertNull("the background this adapter set must go", withOurs.statusBarBackground)

        val themeOwn = adapter.createView(ctx) as CoordinatorLayout
        themeOwn.setStatusBarBackground(ColorDrawable(0xFF00FF00.toInt()))
        adapter.resetForPool(themeOwn)
        assertNotNull("a background the adapter did not set must stay", themeOwn.statusBarBackground)
    }

    @Test fun `a drawer that took a lock mode is not pooled`() {
        val adapter = DrawerLayoutAdapter()
        val view = adapter.createView(ctx) as DrawerLayout
        adapter.applyAttributes(view, compiled("DrawerLayout", "drawerLockMode" to "locked_closed"))
        assertTrue(PostChildrenAttrs.isUnpoolable(view))
    }

    @Test fun `a drawer with only an elevation stays poolable`() {
        val adapter = DrawerLayoutAdapter()
        val view = adapter.createView(ctx) as DrawerLayout
        adapter.captureDefaults(view)
        val created = view.drawerElevation

        adapter.applyAttributes(view, compiled("DrawerLayout", "drawerElevation" to "8dp"))
        assertFalse(PostChildrenAttrs.isUnpoolable(view))

        view.setDrawerElevation(created + 4f)
        adapter.resetForPool(view)
        assertEquals(created, view.drawerElevation, 0.001f)
    }
}
