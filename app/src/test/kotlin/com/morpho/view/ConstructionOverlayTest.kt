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

    @Test fun railScrollingEnabledIsReadFromTheLayout() {
        assertEquals(false, field(inflate("NavigationRailView", "\"scrollingEnabled\":false"), "scrollingEnabled"))
        assertEquals(true, field(inflate("NavigationRailView", "\"scrollingEnabled\":true"), "scrollingEnabled"))
    }

    @Test fun bottomAppBarFabElevationIsReadFromTheLayout() {
        assertEquals(false, field(inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":false"), "removeEmbeddedFabElevation"))
        assertEquals(true, field(inflate("BottomAppBar", "\"removeEmbeddedFabElevation\":true"), "removeEmbeddedFabElevation"))
        assertEquals(false, field(inflate("BottomAppBar", "\"addElevationShadow\":false,\"removeEmbeddedFabElevation\":false"), "removeEmbeddedFabElevation"))
    }

    @Test fun aPooledViewIsOnlyReusedForTheSameOverlay() {
        val a = inflate("NavigationRailView", "\"scrollingEnabled\":false")
        ViewPool.release("NavigationRailView", a)
        assertSame(a, inflate("NavigationRailView", "\"scrollingEnabled\":false"))
        val b = inflate("NavigationRailView", "\"scrollingEnabled\":false")
        ViewPool.release("NavigationRailView", b)
        val other = inflate("NavigationRailView", "\"scrollingEnabled\":true")
        assertNotSame(b, other)
        assertEquals(true, field(other, "scrollingEnabled"))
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
}
