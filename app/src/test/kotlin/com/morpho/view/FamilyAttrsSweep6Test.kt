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
class FamilyAttrsSweep6Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s6_0_itemHorizontalPadding_NavigationView() { val v = inflate("NavigationView", "\"itemHorizontalPadding\":11") as com.google.android.material.navigation.NavigationView; assertTrue("itemHorizontalPadding", v.itemHorizontalPadding == 11) }
    @Test fun s6_1_itemVerticalPadding_NavigationView() { val v = inflate("NavigationView", "\"itemVerticalPadding\":12") as com.google.android.material.navigation.NavigationView; assertTrue("itemVerticalPadding", v.itemVerticalPadding == 12) }
    @Test fun s6_2_itemIconPadding_NavigationView() { val v = inflate("NavigationView", "\"itemIconPadding\":13") as com.google.android.material.navigation.NavigationView; assertTrue("itemIconPadding", v.itemIconPadding == 13) }
    @Test fun s6_3_itemMaxLines_NavigationView() { val v = inflate("NavigationView", "\"itemMaxLines\":3") as com.google.android.material.navigation.NavigationView; assertTrue("itemMaxLines", v.itemMaxLines == 3) }
    @Test fun s6_4_topInsetScrimEnabled_NavigationView() { val v = inflate("NavigationView", "\"topInsetScrimEnabled\":false") as com.google.android.material.navigation.NavigationView; assertTrue("topInsetScrimEnabled", !v.isTopInsetScrimEnabled) }
    @Test fun s6_5_bottomInsetScrimEnabled_NavigationView() { val v = inflate("NavigationView", "\"bottomInsetScrimEnabled\":false") as com.google.android.material.navigation.NavigationView; assertTrue("bottomInsetScrimEnabled", !v.isBottomInsetScrimEnabled) }
    @Test fun s6_6_startInsetScrimEnabled_NavigationView() { val v = inflate("NavigationView", "\"startInsetScrimEnabled\":false") as com.google.android.material.navigation.NavigationView; assertTrue("startInsetScrimEnabled", !v.isStartInsetScrimEnabled) }
    @Test fun s6_7_endInsetScrimEnabled_NavigationView() { val v = inflate("NavigationView", "\"endInsetScrimEnabled\":false") as com.google.android.material.navigation.NavigationView; assertTrue("endInsetScrimEnabled", !v.isEndInsetScrimEnabled) }
    @Test fun s6_8_subheaderInsetStart_NavigationView() { val v = inflate("NavigationView", "\"subheaderInsetStart\":14") as com.google.android.material.navigation.NavigationView; assertTrue("subheaderInsetStart", v.subheaderInsetStart == 14) }
    @Test fun s6_9_subheaderInsetEnd_NavigationView() { val v = inflate("NavigationView", "\"subheaderInsetEnd\":15") as com.google.android.material.navigation.NavigationView; assertTrue("subheaderInsetEnd", v.subheaderInsetEnd == 15) }
}
