package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BarsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun toolbarMenuTitleSubtitle() {
        val tb = inflate("Toolbar", "\"title\":\"T\",\"subtitle\":\"S\",\"menuItems\":\"Search, Share\"") as androidx.appcompat.widget.Toolbar
        assertEquals("T", tb.title.toString()); assertEquals("S", tb.subtitle.toString())
        assertEquals(2, tb.menu.size()); assertEquals("Share", tb.menu.getItem(1).title.toString())
    }

    @Test fun bottomNavigationMenuAndSelection() {
        val bn = inflate("BottomNavigationView", "\"menuItems\":\"Home,Search,Me\",\"selectedItem\":2") as BottomNavigationView
        assertEquals(3, bn.menu.size()); assertEquals(2, bn.selectedItemId)
    }

    @Test fun bottomNavigationNeverCrashesOnTooManyOrBadItems() {
        val bn = inflate("BottomNavigationView", "\"menuItems\":\"a,b,c,d,e,f,g\",\"selectedItem\":99") as BottomNavigationView
        assertEquals(5, bn.menu.size())
        val one = inflate("BottomNavigationView", "\"menuItems\":\",,\"") as BottomNavigationView
        assertEquals(0, one.menu.size())
    }

    @Test fun navigationViewMenu() {
        val nv = inflate("NavigationView", "\"menuItems\":\"Inbox,Sent,Trash\",\"selectedItem\":1") as com.google.android.material.navigation.NavigationView
        assertEquals(3, nv.menu.size()); assertEquals("Sent", nv.menu.getItem(1).title.toString()); assertEquals(true, nv.menu.getItem(1).isChecked)
    }

    @Test fun navigationRailMenuAndNeverCrash() {
        val nr = inflate("NavigationRailView", "\"menuItems\":\"A,B,C,D\",\"selectedItem\":3") as com.google.android.material.navigationrail.NavigationRailView
        assertEquals(4, nr.menu.size()); assertEquals(3, nr.selectedItemId)
        val many = inflate("NavigationRailView", "\"menuItems\":\"a,b,c,d,e,f,g,h,i\",\"selectedItem\":-4") as com.google.android.material.navigationrail.NavigationRailView
        assertEquals(9, many.menu.size())
    }

    @Test fun drawerLayoutWithNavigationViewChild() {
        val json = """{"version":1,"root":{"type":"DrawerLayout","layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
          {"type":"FrameLayout","layoutParams":{"width":"match_parent","height":"match_parent"}},
          {"type":"NavigationView","attributes":{"menuItems":"A,B"},"layoutParams":{"width":"200px","height":"match_parent","gravity":"start"}}]}}"""
        val d = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as androidx.drawerlayout.widget.DrawerLayout
        assertEquals(2, d.childCount)
    }

    @Test fun viewPager2OrientationFromString() {
        val v = inflate("ViewPager2", "\"orientation\":\"vertical\"") as androidx.viewpager2.widget.ViewPager2
        assertEquals(androidx.viewpager2.widget.ViewPager2.ORIENTATION_VERTICAL, v.orientation)
        val h = inflate("ViewPager2", "\"orientation\":\"nonsense\"") as androidx.viewpager2.widget.ViewPager2
        assertEquals(androidx.viewpager2.widget.ViewPager2.ORIENTATION_HORIZONTAL, h.orientation)
    }
}
