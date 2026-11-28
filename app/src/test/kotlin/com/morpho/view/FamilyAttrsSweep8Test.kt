package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FamilyAttrsSweep8Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s8_0_itemMinHeight_NavigationRailView() { val v = inflate("NavigationRailView", "\"itemMinHeight\":70") as com.google.android.material.navigationrail.NavigationRailView; assertTrue("itemMinHeight", v.itemMinimumHeight == 70) }
    @Test fun s8_1_collapsedItemMinHeight_NavigationRailView() { val v = inflate("NavigationRailView", "\"collapsedItemMinHeight\":71") as com.google.android.material.navigationrail.NavigationRailView; assertTrue("collapsedItemMinHeight", v.collapsedItemMinimumHeight == 71) }
    @Test fun s8_2_expandedItemMinHeight_NavigationRailView() { val v = inflate("NavigationRailView", "\"expandedItemMinHeight\":72") as com.google.android.material.navigationrail.NavigationRailView; assertTrue("expandedItemMinHeight", v.expandedItemMinimumHeight == 72) }
    @Test fun s8_3_fabCradleVerticalOffset_BottomAppBar() { val v = inflate("BottomAppBar", "\"fabCradleVerticalOffset\":9.0") as com.google.android.material.bottomappbar.BottomAppBar; assertTrue("fabCradleVerticalOffset", v.cradleVerticalOffset == 9.0f) }
}
