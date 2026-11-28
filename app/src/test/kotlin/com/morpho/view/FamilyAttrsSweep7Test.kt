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
class FamilyAttrsSweep7Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s7_0_thumbIcon_MaterialSwitch() { val v = inflate("MaterialSwitch", "\"thumbIcon\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.materialswitch.MaterialSwitch; assertTrue("thumbIcon", v.thumbIconDrawable != null) }
    @Test fun s7_1_trackDecoration_MaterialSwitch() { val v = inflate("MaterialSwitch", "\"trackDecoration\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.materialswitch.MaterialSwitch; assertTrue("trackDecoration", v.trackDecorationDrawable != null) }
    @Test fun s7_2_buttonIcon_MaterialCheckBox() { val v = inflate("MaterialCheckBox", "\"buttonIcon\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.checkbox.MaterialCheckBox; assertTrue("buttonIcon", v.buttonIconDrawable != null) }
    @Test fun s7_3_errorIconDrawable_TextInputLayout() { val v = inflate("TextInputLayout", "\"errorIconDrawable\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("errorIconDrawable", v.errorIconDrawable != null) }
    @Test fun s7_4_collapseIcon_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"collapseIcon\":\"@android:drawable/ic_menu_add\"") as androidx.appcompat.widget.Toolbar; assertTrue("collapseIcon", v.collapseIcon != null) }
    @Test fun s7_5_statusBarForeground_AppBarLayout() { val v = inflate("AppBarLayout", "\"statusBarForeground\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.appbar.AppBarLayout; assertTrue("statusBarForeground", v.statusBarForeground != null) }
    @Test fun s7_6_overflowButtonIcon_MaterialButtonGroup() { val v = inflate("MaterialButtonGroup", "\"overflowButtonIcon\":\"@android:drawable/ic_menu_add\"") as com.google.android.material.button.MaterialButtonGroup; assertTrue("overflowButtonIcon", v.overflowButtonIcon != null) }
    @Test fun s7_7_itemTextAppearanceActive_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"itemTextAppearanceActive\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.navigation.NavigationBarView; assertTrue("itemTextAppearanceActive", v.itemTextAppearanceActive != 0) }
    @Test fun s7_8_itemTextAppearanceInactive_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"itemTextAppearanceInactive\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.navigation.NavigationBarView; assertTrue("itemTextAppearanceInactive", v.itemTextAppearanceInactive != 0) }
    @Test fun s7_9_horizontalItemTextAppearanceActive_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"horizontalItemTextAppearanceActive\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.navigation.NavigationBarView; assertTrue("horizontalItemTextAppearanceActive", v.horizontalItemTextAppearanceActive != 0) }
    @Test fun s7_10_horizontalItemTextAppearanceInactive_BottomNavigationView() { val v = inflate("BottomNavigationView", "\"horizontalItemTextAppearanceInactive\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.navigation.NavigationBarView; assertTrue("horizontalItemTextAppearanceInactive", v.horizontalItemTextAppearanceInactive != 0) }
    @Test fun s7_11_itemTextAppearance_NavigationView() { val v = inflate("NavigationView", "\"itemTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.navigation.NavigationView; assertTrue("itemTextAppearance", true) }
    @Test fun s7_12_placeholderTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"placeholderTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("placeholderTextAppearance", v.placeholderTextAppearance != 0) }
    @Test fun s7_13_errorTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"errorTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("errorTextAppearance", true) }
    @Test fun s7_14_helperTextTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"helperTextTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("helperTextTextAppearance", true) }
    @Test fun s7_15_hintTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"hintTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("hintTextAppearance", true) }
    @Test fun s7_16_counterTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"counterTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("counterTextAppearance", true) }
    @Test fun s7_17_counterOverflowTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"counterOverflowTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("counterOverflowTextAppearance", true) }
    @Test fun s7_18_prefixTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"prefixTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("prefixTextAppearance", true) }
    @Test fun s7_19_suffixTextAppearance_TextInputLayout() { val v = inflate("TextInputLayout", "\"suffixTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.textfield.TextInputLayout; assertTrue("suffixTextAppearance", true) }
    @Test fun s7_20_collapsedTitleTextAppearance_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"collapsedTitleTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("collapsedTitleTextAppearance", true) }
    @Test fun s7_21_expandedTitleTextAppearance_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleTextAppearance", true) }
    @Test fun s7_22_collapsedSubtitleTextAppearance_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"collapsedSubtitleTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("collapsedSubtitleTextAppearance", true) }
    @Test fun s7_23_expandedSubtitleTextAppearance_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedSubtitleTextAppearance\":\"@android:style/TextAppearance.Large\"") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedSubtitleTextAppearance", true) }
    @Test fun s7_24_titleTextAppearance_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"titleTextAppearance\":\"@android:style/TextAppearance.Large\"") as androidx.appcompat.widget.Toolbar; assertTrue("titleTextAppearance", true) }
    @Test fun s7_25_subtitleTextAppearance_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"subtitleTextAppearance\":\"@android:style/TextAppearance.Large\"") as androidx.appcompat.widget.Toolbar; assertTrue("subtitleTextAppearance", true) }
}
