package com.morpho.view.adapter

import com.google.android.material.tabs.TabLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Builds the tabs of a [TabLayout] from the blueprint: `TabItem` children (`text`, `icon`, `contentDescription`,
 * `selected`) and/or a `tabs` attr ("Home,Search,Profile"), then applies `selectedTab`. Other child types are
 * ignored, since TabLayout throws on anything but a TabItem.
 */
@com.morpho.annot.MorphoInternalApi public object TabChildren {
    // Resolved once: the registry lookup used to run for every TabItem on every build.
    private val selectedAttr: Int by lazy { Attr.registerCustomAttr("selected") }

    public fun populate(
        tl: TabLayout,
        bp: ViewBlueprint,
    ) {
        tl.removeAllTabs()
        var selected = -1
        bp.string(Attr.TAB_TITLES)?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach {
            tl.addTab(tl.newTab().setText(it), false)
        }
        for (child in bp.children) {
            if (child.type != "TabItem") continue
            val tab = tl.newTab()
            child.string(Attr.TEXT)?.let { tab.setText(it) }
            child.string(Attr.ICON)?.let { name ->
                runCatching {
                    com.morpho.core.render.MorphoResources
                        .drawable(tl.context, name)
                }.getOrNull()?.let { tab.setIcon(it) }
            }
            child.string(Attr.CONTENT_DESCRIPTION)?.let { tab.setContentDescription(it) }
            val isSelected = child.flag(Attr.registerCustomAttr("selected")) == true
            tl.addTab(tab, false)
            if (isSelected) selected = tl.tabCount - 1
        }
        bp.intOrNull(Attr.SELECTED_TAB)?.let { selected = it }
        if (selected !in 0 until tl.tabCount) selected = 0
        if (tl.tabCount > 0) tl.getTabAt(selected)?.select()
        TabSizing.apply(tl)
    }
}
