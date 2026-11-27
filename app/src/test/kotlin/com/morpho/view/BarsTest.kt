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
}
