package com.morpho.view.adapter

import android.view.View
import android.view.ViewGroup
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import com.morpho.core.inflate.ViewInflator
import java.util.WeakHashMap

/**
 * Links a TabLayout to a ViewPager2 by node id (`viewPager` attr on the TabLayout) with Material's own
 * [TabLayoutMediator]. The mediator needs a pager adapter, which the app usually sets after inflate, so it is attached
 * on the first layout pass that finds one. Until then a light listener keeps the tabs and the pager in step.
 * Tab titles come from the layout's `tabs` or TabItem children, then "Tab N". `tabsAutoRefresh` (default true) makes
 * the tab count follow the adapter; `tabsSmoothScroll` (default true) animates the pager on tab click.
 * Missing or wrong targets are ignored.
 */
@com.morpho.annot.MorphoInternalApi public object TabPagerLink {
    private class Target(
        val id: String,
        val autoRefresh: Boolean,
        val smoothScroll: Boolean,
    )

    private val targets = WeakHashMap<TabLayout, Target>()
    // Values must not point back at their key: a WeakHashMap value that holds its key is never collected.
    private val linked = WeakHashMap<TabLayout, java.lang.ref.WeakReference<ViewPager2>>()
    private val attached = WeakHashMap<TabLayout, Boolean>()

    public fun remember(
        tl: TabLayout,
        id: String?,
        autoRefresh: Boolean = true,
        smoothScroll: Boolean = true,
    ) {
        if (id.isNullOrBlank()) targets.remove(tl) else targets[tl] = Target(id.trim(), autoRefresh, smoothScroll)
    }

    public fun linkAll(root: View) {
        if (targets.isEmpty()) return
        val tabs = ArrayList<TabLayout>()
        collect(root, tabs)
        for (tl in tabs) {
            val target = targets[tl] ?: continue
            val pager = root.findViewById<View>(ViewInflator.stableViewId(target.id)) as? ViewPager2 ?: continue
            if (linked[tl]?.get() === pager) continue
            linked[tl] = java.lang.ref.WeakReference(pager)
            link(tl, pager, target)
        }
    }

    private fun link(
        tl: TabLayout,
        pager: ViewPager2,
        target: Target,
    ) {
        val titles = (0 until tl.tabCount).map { tl.getTabAt(it)?.text }
        val icons = (0 until tl.tabCount).map { tl.getTabAt(it)?.icon }
        val provisional =
            object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    if (pager.currentItem !=
                        tab.position
                    ) {
                        pager.setCurrentItem(tab.position, true)
                    }
                }

                override fun onTabUnselected(tab: TabLayout.Tab) {}

                override fun onTabReselected(tab: TabLayout.Tab) {}
            }
        val syncFromPager =
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    if (position < tl.tabCount &&
                        tl.selectedTabPosition != position
                    ) {
                        tl.selectTab(tl.getTabAt(position))
                    }
                }
            }
        tl.addOnTabSelectedListener(provisional)
        pager.registerOnPageChangeCallback(syncFromPager)

        fun tryAttach(): Boolean {
            if (attached.containsKey(tl) || pager.adapter == null) return attached.containsKey(tl)
            val ok =
                runCatching {
                    val m =
                        TabLayoutMediator(tl, pager, target.autoRefresh, target.smoothScroll) { tab, pos ->
                            tab.text = titles.getOrNull(pos) ?: "Tab ${pos + 1}"
                            icons.getOrNull(pos)?.let { tab.icon = it }
                        }
                    tl.removeOnTabSelectedListener(provisional)
                    pager.unregisterOnPageChangeCallback(syncFromPager)
                    m.attach()
                    attached[tl] = true
                }.isSuccess
            return ok
        }
        if (!tryAttach()) {
            pager.addOnLayoutChangeListener(
                object : View.OnLayoutChangeListener {
                    override fun onLayoutChange(
                        v: View?,
                        l: Int,
                        t: Int,
                        r: Int,
                        b: Int,
                        ol: Int,
                        ot: Int,
                        or: Int,
                        ob: Int,
                    ) {
                        if (tryAttach()) pager.removeOnLayoutChangeListener(this)
                    }
                },
            )
        }
    }

    private fun collect(
        v: View,
        out: MutableList<TabLayout>,
    ) {
        if (v is TabLayout) out += v
        if (v is ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i), out)
    }
}
