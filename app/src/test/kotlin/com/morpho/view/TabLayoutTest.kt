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

    @Test fun tabLayoutLinksToViewPager2ById() {
        val json = """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
          {"type":"TabLayout","attributes":{"tabs":"A,B,C","viewPager":"pager"},"layoutParams":{"width":"match_parent","height":"wrap_content"}},
          {"type":"ViewPager2","id":"pager","layoutParams":{"width":"match_parent","height":"100px"}}]}}"""
        val root = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as android.view.ViewGroup
        val tl = root.getChildAt(0) as TabLayout
        val pager = root.getChildAt(1) as androidx.viewpager2.widget.ViewPager2
        pager.adapter = object : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(p: android.view.ViewGroup, t: Int) = object : androidx.recyclerview.widget.RecyclerView.ViewHolder(android.view.View(p.context).apply { layoutParams = android.view.ViewGroup.LayoutParams(-1, -1) }) {}
            override fun onBindViewHolder(h: androidx.recyclerview.widget.RecyclerView.ViewHolder, i: Int) {}
            override fun getItemCount() = 3
        }
        tl.selectTab(tl.getTabAt(2))
        assertEquals(2, pager.currentItem)
        pager.setCurrentItem(1, false)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(1, tl.selectedTabPosition)
    }

    @Test fun missingPagerTargetIsIgnored() {
        val tl = tabs("\"tabs\":\"A,B\",\"viewPager\":\"nope\"")
        assertEquals(2, tl.tabCount)
    }

    @Test fun tabsFollowThePagerAdapterCount() {
        val json = """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
          {"type":"TabLayout","attributes":{"tabs":"One","viewPager":"pg"},"layoutParams":{"width":"match_parent","height":"wrap_content"}},
          {"type":"ViewPager2","id":"pg","layoutParams":{"width":"match_parent","height":"100px"}}]}}"""
        val root = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as android.view.ViewGroup
        val tl = root.getChildAt(0) as TabLayout; val pager = root.getChildAt(1) as androidx.viewpager2.widget.ViewPager2
        assertEquals(1, tl.tabCount)
        class A(var n: Int) : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
            override fun onCreateViewHolder(p: android.view.ViewGroup, t: Int) = object : androidx.recyclerview.widget.RecyclerView.ViewHolder(android.view.View(p.context).apply { layoutParams = android.view.ViewGroup.LayoutParams(-1, -1) }) {}
            override fun onBindViewHolder(h: androidx.recyclerview.widget.RecyclerView.ViewHolder, i: Int) {}
            override fun getItemCount() = n
        }
        pager.adapter = A(4)
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(400, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 300, 400)
        assertEquals(4, tl.tabCount); assertEquals("One", tl.getTabAt(0)!!.text.toString()); assertEquals("Tab 4", tl.getTabAt(3)!!.text.toString())
    }

    private class Pg(var n: Int) : androidx.recyclerview.widget.RecyclerView.Adapter<androidx.recyclerview.widget.RecyclerView.ViewHolder>() {
        override fun onCreateViewHolder(p: android.view.ViewGroup, t: Int) = object : androidx.recyclerview.widget.RecyclerView.ViewHolder(android.view.View(p.context).apply { layoutParams = android.view.ViewGroup.LayoutParams(-1, -1) }) {}
        override fun onBindViewHolder(h: androidx.recyclerview.widget.RecyclerView.ViewHolder, i: Int) {}
        override fun getItemCount() = n
    }

    private fun mediatorRoot(extra: String): Triple<android.view.ViewGroup, TabLayout, androidx.viewpager2.widget.ViewPager2> {
        val json = """{"version":1,"root":{"type":"LinearLayout","attributes":{"orientation":"vertical"},"layoutParams":{"width":"match_parent","height":"match_parent"},"children":[
          {"type":"TabLayout","attributes":{"tabs":"One,Two","viewPager":"pg"$extra},"layoutParams":{"width":"match_parent","height":"wrap_content"}},
          {"type":"ViewPager2","id":"pg","layoutParams":{"width":"match_parent","height":"100px"}}]}}"""
        val root = ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream()))) as android.view.ViewGroup
        return Triple(root, root.getChildAt(0) as TabLayout, root.getChildAt(1) as androidx.viewpager2.widget.ViewPager2)
    }

    private fun layout(root: android.view.View) {
        root.measure(android.view.View.MeasureSpec.makeMeasureSpec(300, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(400, android.view.View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 300, 400)
    }

    @Test fun usesTheRealTabLayoutMediatorAndItFollowsAdapterChanges() {
        val (root, tl, pager) = mediatorRoot("")
        val a = Pg(2); pager.adapter = a; layout(root)
        a.n = 5; a.notifyDataSetChanged()
        assertEquals(5, tl.tabCount); assertEquals("One", tl.getTabAt(0)!!.text.toString()); assertEquals("Tab 5", tl.getTabAt(4)!!.text.toString())
        pager.setCurrentItem(3, false); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(3, tl.selectedTabPosition)
        tl.selectTab(tl.getTabAt(1)); assertEquals(1, pager.currentItem)
    }

    @Test fun tabsAutoRefreshFalseKeepsTheTabCount() {
        val (root, tl, pager) = mediatorRoot(",\"tabsAutoRefresh\":false,\"tabsSmoothScroll\":false")
        val a = Pg(2); pager.adapter = a; layout(root)
        a.n = 5; a.notifyDataSetChanged()
        assertEquals(2, tl.tabCount)
    }
}
