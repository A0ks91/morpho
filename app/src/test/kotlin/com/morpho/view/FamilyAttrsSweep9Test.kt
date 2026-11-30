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
class FamilyAttrsSweep9Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s9_trackIconActiveStart_Slider() { val v = inflate("Slider", "\"trackIconActiveStart\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.Slider; assertTrue("trackIconActiveStart", v.trackIconActiveStart != null) }
    @Test fun s9_trackIconActiveEnd_Slider() { val v = inflate("Slider", "\"trackIconActiveEnd\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.Slider; assertTrue("trackIconActiveEnd", v.trackIconActiveEnd != null) }
    @Test fun s9_trackIconInactiveStart_Slider() { val v = inflate("Slider", "\"trackIconInactiveStart\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.Slider; assertTrue("trackIconInactiveStart", v.trackIconInactiveStart != null) }
    @Test fun s9_trackIconInactiveEnd_Slider() { val v = inflate("Slider", "\"trackIconInactiveEnd\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.Slider; assertTrue("trackIconInactiveEnd", v.trackIconInactiveEnd != null) }
    @Test fun s9_trackIconActiveStart_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconActiveStart\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconActiveStart", v.trackIconActiveStart != null) }
    @Test fun s9_trackIconActiveEnd_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconActiveEnd\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconActiveEnd", v.trackIconActiveEnd != null) }
    @Test fun s9_trackIconInactiveStart_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconInactiveStart\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconInactiveStart", v.trackIconInactiveStart != null) }
    @Test fun s9_trackIconInactiveEnd_RangeSlider() { val v = inflate("RangeSlider", "\"trackIconInactiveEnd\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.slider.RangeSlider; assertTrue("trackIconInactiveEnd", v.trackIconInactiveEnd != null) }
    @Test fun s9_compatPressedTranslationZ_Fab() { val v = inflate("FloatingActionButton", "\"compatPressedTranslationZ\":7.0") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("p", v.compatPressedTranslationZ == 7.0f) }
    @Test fun s9_compatHoveredFocusedTranslationZ_Fab() { val v = inflate("FloatingActionButton", "\"compatHoveredFocusedTranslationZ\":5.0") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("h", v.compatHoveredFocusedTranslationZ == 5.0f) }
    @Test fun s9_showMotionSpec_FloatingActionButton() { val v = inflate("FloatingActionButton", "\"showMotionSpec\":\"@animator/design_fab_show_motion_spec\"") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("showMotionSpec", v.showMotionSpec != null) }
    @Test fun s9_hideMotionSpec_FloatingActionButton() { val v = inflate("FloatingActionButton", "\"hideMotionSpec\":\"@animator/design_fab_hide_motion_spec\"") as com.google.android.material.floatingactionbutton.FloatingActionButton; assertTrue("hideMotionSpec", v.hideMotionSpec != null) }
    @Test fun s9_showMotionSpec_Chip() { val v = inflate("Chip", "\"showMotionSpec\":\"@animator/design_fab_show_motion_spec\"") as com.google.android.material.chip.Chip; assertTrue("showMotionSpec", v.showMotionSpec != null) }
    @Test fun s9_hideMotionSpec_Chip() { val v = inflate("Chip", "\"hideMotionSpec\":\"@animator/design_fab_hide_motion_spec\"") as com.google.android.material.chip.Chip; assertTrue("hideMotionSpec", v.hideMotionSpec != null) }
    @Test fun s9_tabMaxWidth_TabLayout() {
        val v = inflate("TabLayout", "\"tabMaxWidth\":120") as com.google.android.material.tabs.TabLayout
        assertTrue("tabMaxWidth", (v as com.google.android.material.tabs.MorphoTabLayout).maxTabWidthPx == 120)
        // Material's own getter now returns the cap, which is what each tab view measures against.
        val m = com.google.android.material.tabs.TabLayout::class.java.getDeclaredMethod("getTabMaxWidth").apply { isAccessible = true }
        assertTrue("getTabMaxWidth", m.invoke(v) == 120)
    }

    @Test fun s9_chipSurfaceColor_Chip() {
        val v = inflate("Chip", "\"chipBackgroundColor\":\"#80FF0000\",\"chipSurfaceColor\":\"#FF0000FF\"") as com.google.android.material.chip.Chip
        val want = com.google.android.material.color.MaterialColors.layer(0xFF0000FF.toInt(), 0x80FF0000.toInt())
        assertTrue("surface layered under background", v.chipBackgroundColor!!.defaultColor == want)
        assertTrue("opaque result", (want ushr 24) == 255 && want != 0x80FF0000.toInt())
    }
}
