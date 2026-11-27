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
class FamilyAttrsSweep1Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s1_0_centered_Slider() { val v = inflate("Slider", "\"centered\":true") as com.google.android.material.slider.Slider; assertTrue("centered", v.isCentered) }
    @Test fun s1_1_continuousModeTickCount_Slider() { val v = inflate("Slider", "\"continuousModeTickCount\":7") as com.google.android.material.slider.Slider; assertTrue("continuousModeTickCount", v.continuousModeTickCount == 7) }
    @Test fun s1_2_haloColor_Slider() { val v = inflate("Slider", "\"haloColor\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("haloColor", v.haloTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_3_haloRadius_Slider() { val v = inflate("Slider", "\"haloRadius\":20") as com.google.android.material.slider.Slider; assertTrue("haloRadius", v.haloRadius == 20) }
    @Test fun s1_4_thumbElevation_Slider() { val v = inflate("Slider", "\"thumbElevation\":3.0") as com.google.android.material.slider.Slider; assertTrue("thumbElevation", v.thumbElevation == 3.0f) }
    @Test fun s1_5_thumbHeight_Slider() { val v = inflate("Slider", "\"thumbHeight\":30") as com.google.android.material.slider.Slider; assertTrue("thumbHeight", v.thumbHeight == 30) }
    @Test fun s1_6_thumbWidth_Slider() { val v = inflate("Slider", "\"thumbWidth\":12") as com.google.android.material.slider.Slider; assertTrue("thumbWidth", v.thumbWidth == 12) }
    @Test fun s1_7_thumbStrokeColor_Slider() { val v = inflate("Slider", "\"thumbStrokeColor\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("thumbStrokeColor", v.thumbStrokeColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_8_thumbStrokeWidth_Slider() { val v = inflate("Slider", "\"thumbStrokeWidth\":2.0") as com.google.android.material.slider.Slider; assertTrue("thumbStrokeWidth", v.thumbStrokeWidth == 2.0f) }
    @Test fun s1_9_thumbTrackGapSize_Slider() { val v = inflate("Slider", "\"thumbTrackGapSize\":5") as com.google.android.material.slider.Slider; assertTrue("thumbTrackGapSize", v.thumbTrackGapSize == 5) }
    @Test fun s1_10_tickColor_Slider() { val v = inflate("Slider", "\"tickColor\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("tickColor", v.tickTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_11_tickColorActive_Slider() { val v = inflate("Slider", "\"tickColorActive\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("tickColorActive", v.tickActiveTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_12_tickColorInactive_Slider() { val v = inflate("Slider", "\"tickColorInactive\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("tickColorInactive", v.tickInactiveTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_13_tickRadiusActive_Slider() { val v = inflate("Slider", "\"tickRadiusActive\":4") as com.google.android.material.slider.Slider; assertTrue("tickRadiusActive", v.tickActiveRadius == 4) }
    @Test fun s1_14_tickRadiusInactive_Slider() { val v = inflate("Slider", "\"tickRadiusInactive\":3") as com.google.android.material.slider.Slider; assertTrue("tickRadiusInactive", v.tickInactiveRadius == 3) }
    @Test fun s1_15_tickVisible_Slider() { val v = inflate("Slider", "\"tickVisible\":\"f\"") as com.google.android.material.slider.Slider; assertTrue("tickVisible", !v.isTickVisible) }
    @Test fun s1_16_tickVisibilityMode_Slider() { val v = inflate("Slider", "\"tickVisibilityMode\":\"hidden\"") as com.google.android.material.slider.Slider; assertTrue("tickVisibilityMode", v.tickVisibilityMode == 2) }
    @Test fun s1_17_trackCornerSize_Slider() { val v = inflate("Slider", "\"trackCornerSize\":9") as com.google.android.material.slider.Slider; assertTrue("trackCornerSize", v.trackCornerSize == 9) }
    @Test fun s1_18_trackInsideCornerSize_Slider() { val v = inflate("Slider", "\"trackInsideCornerSize\":2") as com.google.android.material.slider.Slider; assertTrue("trackInsideCornerSize", v.trackInsideCornerSize == 2) }
    @Test fun s1_19_trackIconSize_Slider() { val v = inflate("Slider", "\"trackIconSize\":16") as com.google.android.material.slider.Slider; assertTrue("trackIconSize", v.trackIconSize == 16) }
    @Test fun s1_20_trackIconActiveColor_Slider() { val v = inflate("Slider", "\"trackIconActiveColor\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("trackIconActiveColor", v.trackIconActiveColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_21_trackIconInactiveColor_Slider() { val v = inflate("Slider", "\"trackIconInactiveColor\":\"#FFFF0000\"") as com.google.android.material.slider.Slider; assertTrue("trackIconInactiveColor", v.trackIconInactiveColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_22_centered_RangeSlider() { val v = inflate("RangeSlider", "\"centered\":true") as com.google.android.material.slider.RangeSlider; assertTrue("centered", v.isCentered) }
    @Test fun s1_23_continuousModeTickCount_RangeSlider() { val v = inflate("RangeSlider", "\"continuousModeTickCount\":7") as com.google.android.material.slider.RangeSlider; assertTrue("continuousModeTickCount", v.continuousModeTickCount == 7) }
    @Test fun s1_24_haloColor_RangeSlider() { val v = inflate("RangeSlider", "\"haloColor\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("haloColor", v.haloTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_25_haloRadius_RangeSlider() { val v = inflate("RangeSlider", "\"haloRadius\":20") as com.google.android.material.slider.RangeSlider; assertTrue("haloRadius", v.haloRadius == 20) }
    @Test fun s1_26_thumbElevation_RangeSlider() { val v = inflate("RangeSlider", "\"thumbElevation\":3.0") as com.google.android.material.slider.RangeSlider; assertTrue("thumbElevation", v.thumbElevation == 3.0f) }
    @Test fun s1_27_thumbHeight_RangeSlider() { val v = inflate("RangeSlider", "\"thumbHeight\":30") as com.google.android.material.slider.RangeSlider; assertTrue("thumbHeight", v.thumbHeight == 30) }
    @Test fun s1_28_thumbWidth_RangeSlider() { val v = inflate("RangeSlider", "\"thumbWidth\":12") as com.google.android.material.slider.RangeSlider; assertTrue("thumbWidth", v.thumbWidth == 12) }
    @Test fun s1_29_thumbStrokeColor_RangeSlider() { val v = inflate("RangeSlider", "\"thumbStrokeColor\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("thumbStrokeColor", v.thumbStrokeColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_30_thumbStrokeWidth_RangeSlider() { val v = inflate("RangeSlider", "\"thumbStrokeWidth\":2.0") as com.google.android.material.slider.RangeSlider; assertTrue("thumbStrokeWidth", v.thumbStrokeWidth == 2.0f) }
    @Test fun s1_31_thumbTrackGapSize_RangeSlider() { val v = inflate("RangeSlider", "\"thumbTrackGapSize\":5") as com.google.android.material.slider.RangeSlider; assertTrue("thumbTrackGapSize", v.thumbTrackGapSize == 5) }
    @Test fun s1_32_tickColor_RangeSlider() { val v = inflate("RangeSlider", "\"tickColor\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("tickColor", v.tickTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_33_tickColorActive_RangeSlider() { val v = inflate("RangeSlider", "\"tickColorActive\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("tickColorActive", v.tickActiveTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_34_tickColorInactive_RangeSlider() { val v = inflate("RangeSlider", "\"tickColorInactive\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("tickColorInactive", v.tickInactiveTintList?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_35_tickRadiusActive_RangeSlider() { val v = inflate("RangeSlider", "\"tickRadiusActive\":4") as com.google.android.material.slider.RangeSlider; assertTrue("tickRadiusActive", v.tickActiveRadius == 4) }
    @Test fun s1_36_tickRadiusInactive_RangeSlider() { val v = inflate("RangeSlider", "\"tickRadiusInactive\":3") as com.google.android.material.slider.RangeSlider; assertTrue("tickRadiusInactive", v.tickInactiveRadius == 3) }
    @Test fun s1_37_tickVisible_RangeSlider() { val v = inflate("RangeSlider", "\"tickVisible\":\"f\"") as com.google.android.material.slider.RangeSlider; assertTrue("tickVisible", !v.isTickVisible) }
    @Test fun s1_38_tickVisibilityMode_RangeSlider() { val v = inflate("RangeSlider", "\"tickVisibilityMode\":\"hidden\"") as com.google.android.material.slider.RangeSlider; assertTrue("tickVisibilityMode", v.tickVisibilityMode == 2) }
    @Test fun s1_39_trackCornerSize_RangeSlider() { val v = inflate("RangeSlider", "\"trackCornerSize\":9") as com.google.android.material.slider.RangeSlider; assertTrue("trackCornerSize", v.trackCornerSize == 9) }
    @Test fun s1_40_trackInsideCornerSize_RangeSlider() { val v = inflate("RangeSlider", "\"trackInsideCornerSize\":2") as com.google.android.material.slider.RangeSlider; assertTrue("trackInsideCornerSize", v.trackInsideCornerSize == 2) }
    @Test fun s1_41_trackIconSize_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconSize\":16") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconSize", v.trackIconSize == 16) }
    @Test fun s1_42_trackIconActiveColor_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconActiveColor\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconActiveColor", v.trackIconActiveColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_43_trackIconInactiveColor_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconInactiveColor\":\"#FFFF0000\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconInactiveColor", v.trackIconInactiveColor?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_44_chipIconSize_Chip() { val v = inflate("Chip", "\"chipIconSize\":20.0") as com.google.android.material.chip.Chip; assertTrue("chipIconSize", v.chipIconSize == 20.0f) }
    @Test fun s1_45_chipIconVisible_Chip() { val v = inflate("Chip", "\"chipIconVisible\":true") as com.google.android.material.chip.Chip; assertTrue("chipIconVisible", v.isChipIconVisible) }
    @Test fun s1_46_closeIconVisible_Chip() { val v = inflate("Chip", "\"closeIconVisible\":true") as com.google.android.material.chip.Chip; assertTrue("closeIconVisible", v.isCloseIconVisible) }
    @Test fun s1_47_closeIconTint_Chip() { val v = inflate("Chip", "\"closeIconTint\":\"#FFFF0000\"") as com.google.android.material.chip.Chip; assertTrue("closeIconTint", v.closeIconTint?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_48_checkedIconEnabled_Chip() { val v = inflate("Chip", "\"checkedIconEnabled\":\"f\"") as com.google.android.material.chip.Chip; assertTrue("checkedIconEnabled", !v.isCheckedIconEnabled) }
    @Test fun s1_49_iconStartPadding_Chip() { val v = inflate("Chip", "\"iconStartPadding\":6.0") as com.google.android.material.chip.Chip; assertTrue("iconStartPadding", v.iconStartPadding == 6.0f) }
    @Test fun s1_50_iconEndPadding_Chip() { val v = inflate("Chip", "\"iconEndPadding\":7.0") as com.google.android.material.chip.Chip; assertTrue("iconEndPadding", v.iconEndPadding == 7.0f) }
    @Test fun s1_51_useCompatPadding_FloatingActionButton() { val v = inflate("FloatingActionButton", "\"useCompatPadding\":true") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("useCompatPadding", v.useCompatPadding) }
    @Test fun s1_52_fabCustomSize_FloatingActionButton() { val v = inflate("FloatingActionButton", "\"fabCustomSize\":60") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("fabCustomSize", v.customSize == 60) }
    @Test fun s1_53_iconPadding_MaterialButton() { val v = inflate("MaterialButton", "\"iconPadding\":9") as com.google.android.material.button.MaterialButton; assertTrue("iconPadding", v.iconPadding == 9) }
    @Test fun s1_54_opticalCenterEnabled_MaterialButton() { val v = inflate("MaterialButton", "\"opticalCenterEnabled\":true") as com.google.android.material.button.MaterialButton; assertTrue("opticalCenterEnabled", v.isOpticalCenterEnabled) }
    @Test fun s1_55_toggleCheckedStateOnClick_MaterialButton() { val v = inflate("MaterialButton", "\"toggleCheckedStateOnClick\":\"f\"") as com.google.android.material.button.MaterialButton; assertTrue("toggleCheckedStateOnClick", !v.isToggleCheckedStateOnClick) }
    @Test fun s1_56_tabIconTint_TabLayout() { val v = inflate("TabLayout", "\"tabIconTint\":\"#FFFF0000\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabIconTint", v.tabIconTint?.defaultColor == 0xFFFF0000.toInt()) }
    @Test fun s1_57_tabIndicatorAnimationMode_TabLayout() { val v = inflate("TabLayout", "\"tabIndicatorAnimationMode\":\"fade\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabIndicatorAnimationMode", v.tabIndicatorAnimationMode == 2) }
    @Test fun s1_58_tabIndicatorGravity_TabLayout() { val v = inflate("TabLayout", "\"tabIndicatorGravity\":\"stretch\"") as com.google.android.material.tabs.TabLayout; assertTrue("tabIndicatorGravity", v.tabIndicatorGravity == 3) }
}
