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
class FamilyAttrsSweep8bTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s8_0_tabPaddingStart_TabLayout() { val v = inflate("TabLayout", "\"tabPaddingStart\":3,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabPaddingStart", (v.getTabAt(0)?.view?.paddingStart ?: -1) == 3) }
    @Test fun s8_1_tabPaddingTop_TabLayout() { val v = inflate("TabLayout", "\"tabPaddingTop\":4,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabPaddingTop", (v.getTabAt(0)?.view?.paddingTop ?: -1) == 4) }
    @Test fun s8_2_tabPaddingEnd_TabLayout() { val v = inflate("TabLayout", "\"tabPaddingEnd\":5,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabPaddingEnd", (v.getTabAt(0)?.view?.paddingEnd ?: -1) == 5) }
    @Test fun s8_3_tabPaddingBottom_TabLayout() { val v = inflate("TabLayout", "\"tabPaddingBottom\":6,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabPaddingBottom", (v.getTabAt(0)?.view?.paddingBottom ?: -1) == 6) }
    @Test fun s8_4_tabPadding_TabLayout() { val v = inflate("TabLayout", "\"tabPadding\":7,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabPadding", (v.getTabAt(0)?.view?.paddingTop ?: -1) == 7 && (v.getTabAt(0)?.view?.paddingEnd ?: -1) == 7) }
    @Test fun s8_5_tabMinWidth_TabLayout() { val v = inflate("TabLayout", "\"tabMinWidth\":90,\"tabs\":\"A,B\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabMinWidth", (v.getTabAt(0)?.view?.minimumWidth ?: -1) == 90) }
}
