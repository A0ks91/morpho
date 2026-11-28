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
class FamilyAttrsSweep2Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s2_0_submenuDividersEnabled_NavigationRailView() { val v = inflate("NavigationRailView", "\"submenuDividersEnabled\":true") as com.google.android.material.navigationrail.NavigationRailView; assertTrue("submenuDividersEnabled", v.submenuDividersEnabled) }
    @Test fun s2_1_itemSpacing_NavigationRailView() { val v = inflate("NavigationRailView", "\"itemSpacing\":9") as com.google.android.material.navigationrail.NavigationRailView; assertTrue("itemSpacing", v.itemSpacing == 9) }
    @Test fun s2_2_fabCradleMargin_BottomAppBar() { val v = inflate("BottomAppBar", "\"fabCradleMargin\":6.0") as com.google.android.material.bottomappbar.BottomAppBar; assertTrue("fabCradleMargin", v.fabCradleMargin == 6.0f) }
    @Test fun s2_3_fabCradleRoundedCornerRadius_BottomAppBar() { val v = inflate("BottomAppBar", "\"fabCradleRoundedCornerRadius\":7.0") as com.google.android.material.bottomappbar.BottomAppBar; assertTrue("fabCradleRoundedCornerRadius", v.fabCradleRoundedCornerRadius == 7.0f) }
    @Test fun s2_4_fabAlignmentModeEndMargin_BottomAppBar() { val v = inflate("BottomAppBar", "\"fabAlignmentModeEndMargin\":11") as com.google.android.material.bottomappbar.BottomAppBar; assertTrue("fabAlignmentModeEndMargin", v.fabAlignmentModeEndMargin == 11) }
    @Test fun s2_5_hideOnScroll_BottomAppBar() { val v = inflate("BottomAppBar", "\"hideOnScroll\":true") as com.google.android.material.bottomappbar.BottomAppBar; assertTrue("hideOnScroll", v.hideOnScroll) }
    @Test fun s2_6_cardForegroundColor_MaterialCardView() { val v = inflate("MaterialCardView", "\"cardForegroundColor\":\"#FF00FF00\"") as com.google.android.material.card.MaterialCardView; assertTrue("cardForegroundColor", v.cardForegroundColor?.defaultColor == 0xFF00FF00.toInt()) }
    @Test fun s2_7_checkedIconSize_MaterialCardView() { val v = inflate("MaterialCardView", "\"checkedIconSize\":30") as com.google.android.material.card.MaterialCardView; assertTrue("checkedIconSize", v.checkedIconSize == 30) }
    @Test fun s2_8_checkedIconMargin_MaterialCardView() { val v = inflate("MaterialCardView", "\"checkedIconMargin\":5") as com.google.android.material.card.MaterialCardView; assertTrue("checkedIconMargin", v.checkedIconMargin == 5) }
    @Test fun s2_9_itemPaddingTop_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"itemPaddingTop\":4") as com.google.android.material.bottomnavigation.BottomNavigationView; assertTrue("itemPaddingTop", v.itemPaddingTop == 4) }
    @Test fun s2_10_itemPaddingBottom_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"itemPaddingBottom\":5") as com.google.android.material.bottomnavigation.BottomNavigationView; assertTrue("itemPaddingBottom", v.itemPaddingBottom == 5) }
    @Test fun s2_11_labelMaxLines_BottomNavigationView() {
        val v = inflate("BottomNavigationView", "\"labelMaxLines\":2") as com.google.android.material.bottomnavigation.BottomNavigationView
        // NavigationBarView has no usable getter, but its menu view does.
        assertTrue("labelMaxLines", (v.menuView as com.google.android.material.navigation.NavigationBarMenuView).labelMaxLines == 2)
    }
    @Test fun s2_12_labelFontScalingEnabled_BottomNavigationView() {
        // Material has no getter for this flag anywhere, so the test reads the menu view's private field.
        fun flag(v: View): Boolean {
            val menu = (v as com.google.android.material.bottomnavigation.BottomNavigationView).menuView as com.google.android.material.navigation.NavigationBarMenuView
            val f = com.google.android.material.navigation.NavigationBarMenuView::class.java.getDeclaredField("scaleLabelWithFont")
            f.isAccessible = true
            return f.getBoolean(menu)
        }
        assertTrue("default is on", flag(inflate("BottomNavigationView", "\"labelFontScalingEnabled\":true")))
        assertTrue("turned off", !flag(inflate("BottomNavigationView", "\"labelFontScalingEnabled\":false")))
    }
    @Test fun s2_13_activeIndicatorLabelPadding_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"activeIndicatorLabelPadding\":3") as com.google.android.material.bottomnavigation.BottomNavigationView; assertTrue("activeIndicatorLabelPadding", v.activeIndicatorLabelPadding == 3) }
    @Test fun s2_14_iconLabelHorizontalSpacing_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"iconLabelHorizontalSpacing\":8") as com.google.android.material.bottomnavigation.BottomNavigationView; assertTrue("iconLabelHorizontalSpacing", v.iconLabelHorizontalSpacing == 8) }
}
