package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.navigationrail.NavigationRailView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Material attrs that are only read in the constructor: the view is built under a theme overlay and pooled per overlay. */
@RunWith(RobolectricTestRunner::class)
class ConstructionOverlayTest {
    private val ctx = ContextThemeWrapper(ApplicationProvider.getApplicationContext(), com.google.android.material.R.style.Theme_Material3_DayNight)

    @Before fun setUp() {
        BuiltinAdapters.registerAll(ctx)
        ViewPool.reset()
    }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    private fun field(o: Any, name: String): Boolean {
        var c: Class<*>? = o.javaClass
        while (c != null) {
            try { return c.getDeclaredField(name).also { it.isAccessible = true }.getBoolean(o) } catch (e: NoSuchFieldException) { c = c.superclass }
        }
        error("no field $name")
    }

    @Test fun bottomAppBarFabElevationIsReadFromTheLayout() {
        assertEquals(false, field(inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false"), "removeEmbeddedFabElevation"))
        assertEquals(true, field(inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":true"), "removeEmbeddedFabElevation"))
        assertEquals(false, field(inflate("BottomAppBar", "\"addElevationShadow\":false,\"removeEmbeddedFabElevation\":false"), "removeEmbeddedFabElevation"))
    }

    @Test fun aPooledViewIsOnlyReusedForTheSameOverlay() {
        val a = inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false")
        ViewPool.release("BottomAppBar", a)
        assertSame(a, inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false"))
        val b = inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false")
        ViewPool.release("BottomAppBar", b)
        val other = inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":true")
        assertNotSame(b, other)
        assertEquals(true, field(other, "removeEmbeddedFabElevation"))
    }

    @Test fun aLayoutWithoutTheAttrKeepsTheNormalPoolAndStyle() {
        val plain = inflate("BottomAppBar", "")
        ViewPool.release("BottomAppBar", plain)
        assertSame(plain, inflate("BottomAppBar", ""))
        assertNotSame(plain, inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false"))
    }

    @Test fun measureBottomPaddingFromLabelBaselineIsSetAndResetOnReuse() {
        val v = inflate("BottomNavigationView", "\"measureBottomPaddingFromLabelBaseline\":true") as com.google.android.material.bottomnavigation.BottomNavigationView
        assertEquals(true, field(v.menuView as Any, "measurePaddingFromLabelBaseline"))
        ViewPool.release("BottomNavigationView", v)
        val again = inflate("BottomNavigationView", "") as com.google.android.material.bottomnavigation.BottomNavigationView
        assertSame(v, again)
        assertEquals(false, field(again.menuView as Any, "measurePaddingFromLabelBaseline"))
    }

    private fun container(rail: NavigationRailView): Any = (rail.menuView as View).parent

    private fun intField(o: Any, name: String): Int = o.javaClass.getDeclaredField(name).also { it.isAccessible = true }.getInt(o)

    @Test fun railContentMarginTopAndScrollingAreSetOnTheContainerLikeTheConstructorDoes() {
        val rail = inflate("NavigationRailView", "\"contentMarginTop\":\"40dp\",\"scrollingEnabled\":true") as NavigationRailView
        assertEquals((40 * ctx.resources.displayMetrics.density).toInt(), intField(container(rail), "paddingTop"))
        assertEquals(true, field(container(rail), "scrollingEnabled"))
    }

    @Test fun railMatchesAViewBuiltFromTheStyleWithTheSameValues() {
        val styleId = ctx.resources.getIdentifier("ThemeOverlay.MorphoTest.RailTop40Scroll", "style", ctx.packageName)
        org.junit.Assume.assumeTrue("rail style is left out for an older Material", styleId != 0)
        val viaStyle = NavigationRailView(ContextThemeWrapper(ctx, styleId))
        val viaAttr = inflate("NavigationRailView", "\"contentMarginTop\":\"40dp\",\"scrollingEnabled\":true") as NavigationRailView
        assertEquals(intField(container(viaStyle), "paddingTop"), intField(container(viaAttr), "paddingTop"))
        assertEquals(field(container(viaStyle), "scrollingEnabled"), field(container(viaAttr), "scrollingEnabled"))
        for (r in listOf(viaStyle, viaAttr)) {
            r.menu.add("a"); r.menu.add("b")
            r.measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY))
            r.layout(0, 0, r.measuredWidth, 600)
        }
        assertEquals((viaStyle.menuView as View).top, (viaAttr.menuView as View).top)
        assertEquals(viaStyle.measuredWidth, viaAttr.measuredWidth)
    }

    @Test fun aReusedRailGoesBackToTheDefaultsWhenTheLayoutDoesNotSetThem() {
        val rail = inflate("NavigationRailView", "\"contentMarginTop\":\"40dp\",\"scrollingEnabled\":true") as NavigationRailView
        ViewPool.release("NavigationRailView", rail)
        val again = inflate("NavigationRailView", "") as NavigationRailView
        assertSame(rail, again)
        assertEquals(false, field(container(again), "scrollingEnabled"))
        assertEquals(ctx.resources.getDimensionPixelSize(com.google.android.material.R.dimen.mtrl_navigation_rail_margin), intField(container(again), "paddingTop"))
    }
}
