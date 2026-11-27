package com.morpho.view.adapter

import android.view.View
import android.view.ViewGroup
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.morpho.core.inflate.ViewInflator
import java.util.WeakHashMap

/**
 * Links a TabLayout to a ViewPager2 by node id (`viewPager` attr on the TabLayout). Works without a pager adapter:
 * selecting a tab moves the pager, and swiping the pager selects the tab, so it keeps working when the app attaches
 * its own adapter later. Missing or wrong targets are ignored.
 */
internal object TabPagerLink {
    private val targets = WeakHashMap<TabLayout, String>()
    private val linked = WeakHashMap<TabLayout, ViewPager2>()

    fun remember(tl: TabLayout, id: String?) { if (id.isNullOrBlank()) targets.remove(tl) else targets[tl] = id.trim() }

    fun linkAll(root: View) {
        if (targets.isEmpty()) return
        val tabs = ArrayList<TabLayout>()
        collect(root, tabs)
        for (tl in tabs) {
            val id = targets[tl] ?: continue
            val pager = root.findViewById<View>(ViewInflator.stableViewId(id)) as? ViewPager2 ?: continue
            if (linked[tl] === pager) continue
            linked[tl] = pager
            tl.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) { if (pager.currentItem != tab.position) pager.setCurrentItem(tab.position, true) }
                override fun onTabUnselected(tab: TabLayout.Tab) {}
                override fun onTabReselected(tab: TabLayout.Tab) {}
            })
            pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) { if (position < tl.tabCount && tl.selectedTabPosition != position) tl.selectTab(tl.getTabAt(position)) }
            })
        }
    }

    private fun collect(v: View, out: MutableList<TabLayout>) {
        if (v is TabLayout) out += v
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), out)
    }
}
