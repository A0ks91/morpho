package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import com.google.android.material.tabs.TabLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class TabLayoutTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun tabs(attrs: String, children: String = ""): TabLayout {
        val json = """{"version":1,"root":{"type":"TabLayout","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"},"children":[$children]}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as TabLayout
    }

    @Test fun tabItemChildrenBecomeTabs() {
        val tl = tabs("", """{"type":"TabItem","attributes":{"text":"Home"}},{"type":"TabItem","attributes":{"text":"Search"}},{"type":"TabItem","attributes":{"text":"Me","contentDescription":"profile"}}""")
        assertEquals(3, tl.tabCount)
        assertEquals("Home", tl.getTabAt(0)!!.text.toString()); assertEquals("Me", tl.getTabAt(2)!!.text.toString())
        assertEquals("profile", tl.getTabAt(2)!!.contentDescription.toString())
        assertEquals(0, tl.selectedTabPosition)
    }

    @Test fun tabsAttrAndSelectedTab() {
        val tl = tabs("\"tabs\":\"One, Two ,Three\",\"selectedTab\":2")
        assertEquals(3, tl.tabCount); assertEquals("Two", tl.getTabAt(1)!!.text.toString())
        assertEquals(2, tl.selectedTabPosition)
    }

    @Test fun selectedFlagOnATabItem() {
        val tl = tabs("", """{"type":"TabItem","attributes":{"text":"A"}},{"type":"TabItem","attributes":{"text":"B","selected":true}}""")
        assertEquals(1, tl.selectedTabPosition)
    }

    @Test fun modeAndGravityStillApply() {
        val tl = tabs("\"tabMode\":\"scrollable\",\"tabGravity\":\"fill\"", """{"type":"TabItem","attributes":{"text":"A"}}""")
        assertEquals(TabLayout.MODE_SCROLLABLE, tl.tabMode); assertEquals(TabLayout.GRAVITY_FILL, tl.tabGravity)
    }

    @Test fun nonTabChildrenAndBadValuesDoNotCrash() {
        val tl = tabs("\"selectedTab\":99,\"tabs\":\",,\"", """{"type":"TextView","attributes":{"text":"stray"}},{"type":"TabItem"},{"type":"Whatever"}""")
        assertEquals(1, tl.tabCount); assertNotNull(tl)
    }
}
