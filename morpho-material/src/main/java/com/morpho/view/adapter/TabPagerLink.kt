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
    private data class Target(
        val id: String,
        val autoRefresh: Boolean,
        val smoothScroll: Boolean,
    )

    /**
     * What one tab layout is currently wired to, so a screen change can tear the old wiring down. Every entry is weak:
     * a value that reached its key strongly would keep the tab layout from ever being collected.
     */
    private class Link {
        var pager: java.lang.ref.WeakReference<ViewPager2>? = null
        var mediator: java.lang.ref.WeakReference<TabLayoutMediator>? = null
        var provisional: java.lang.ref.WeakReference<TabLayout.OnTabSelectedListener>? = null
        var sync: java.lang.ref.WeakReference<ViewPager2.OnPageChangeCallback>? = null

        fun attached(): Boolean = mediator?.get() != null

        fun detach(tl: TabLayout) {
            mediator?.get()?.detach()
            mediator = null
            provisional?.get()?.let { tl.removeOnTabSelectedListener(it) }
            provisional = null
            sync?.get()?.let { cb -> pager?.get()?.unregisterOnPageChangeCallback(cb) }
            sync = null
            pager = null
        }
    }

    private val targets = WeakHashMap<TabLayout, Target>()
    // Values must not point back at their key: a WeakHashMap value that holds its key is never collected.
    private val linked = WeakHashMap<TabLayout, java.lang.ref.WeakReference<ViewPager2>>()
    private val links = WeakHashMap<TabLayout, Link>()

    public fun remember(
        tl: TabLayout,
        id: String?,
        autoRefresh: Boolean = true,
        smoothScroll: Boolean = true,
    ) {
        val next = id?.trim()?.takeIf { it.isNotEmpty() }?.let { Target(it, autoRefresh, smoothScroll) }
        if (targets[tl] == next) return
        // A different target belongs to a different screen: the old mediator and link go with it.
        targets.remove(tl)
        links.remove(tl)?.detach(tl)
        linked.remove(tl)
        if (next != null) targets[tl] = next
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
            // A recycled tab layout carries the mediator and listeners of the pager it came from: drop them first,
            // otherwise selecting a tab still moves the previous screen's pager.
            links.remove(tl)?.detach(tl)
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
        val link = Link()
        link.pager = java.lang.ref.WeakReference(pager)
        link.provisional = java.lang.ref.WeakReference(provisional)
        link.sync = java.lang.ref.WeakReference(syncFromPager)
        links[tl] = link
        tl.addOnTabSelectedListener(provisional)
        pager.registerOnPageChangeCallback(syncFromPager)

        fun tryAttach(): Boolean {
            if (link.attached()) return true
            if (pager.adapter == null) return false
            return runCatching {
                val m =
                    TabLayoutMediator(tl, pager, target.autoRefresh, target.smoothScroll) { tab, pos ->
                        tab.text = titles.getOrNull(pos) ?: "Tab ${pos + 1}"
                        icons.getOrNull(pos)?.let { tab.icon = it }
                    }
                tl.removeOnTabSelectedListener(provisional)
                link.provisional = null
                pager.unregisterOnPageChangeCallback(syncFromPager)
                link.sync = null
                m.attach()
                link.mediator = java.lang.ref.WeakReference(m)
            }.isSuccess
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
