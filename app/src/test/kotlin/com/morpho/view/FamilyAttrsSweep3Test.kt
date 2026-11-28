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
class FamilyAttrsSweep3Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s3_0_thumbIconSize_MaterialSwitch() { val v = inflate("MaterialSwitch", "\"thumbIconSize\":12") as com.google.android.material.materialswitch.MaterialSwitch; assertTrue("thumbIconSize", v.thumbIconSize == 12) }
    @Test fun s3_1_thumbIconTint_MaterialSwitch() { val v = inflate("MaterialSwitch", "\"thumbIconTint\":\"#FF112233\"") as com.google.android.material.materialswitch.MaterialSwitch; assertTrue("thumbIconTint", v.thumbIconTintList?.defaultColor == 0xFF112233.toInt()) }
    @Test fun s3_2_trackDecorationTint_MaterialSwitch() { val v = inflate("MaterialSwitch", "\"trackDecorationTint\":\"#FF223344\"") as com.google.android.material.materialswitch.MaterialSwitch; assertTrue("trackDecorationTint", v.trackDecorationTintList?.defaultColor == 0xFF223344.toInt()) }
    @Test fun s3_3_errorShown_MaterialCheckBox() { val v = inflate("MaterialCheckBox", "\"errorShown\":true") as com.google.android.material.checkbox.MaterialCheckBox; assertTrue("errorShown", v.isErrorShown) }
    @Test fun s3_4_errorAccessibilityLabel_MaterialCheckBox() { val v = inflate("MaterialCheckBox", "\"errorAccessibilityLabel\":\"bad\"") as com.google.android.material.checkbox.MaterialCheckBox; assertTrue("errorAccessibilityLabel", v.errorAccessibilityLabel == "bad") }
    @Test fun s3_5_buttonIconTint_MaterialCheckBox() { val v = inflate("MaterialCheckBox", "\"buttonIconTint\":\"#FF334455\"") as com.google.android.material.checkbox.MaterialCheckBox; assertTrue("buttonIconTint", v.buttonIconTintList?.defaultColor == 0xFF334455.toInt()) }
    @Test fun s3_6_expandedTitleMarginStart_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleMarginStart\":3") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleMarginStart", v.expandedTitleMarginStart == 3) }
    @Test fun s3_7_expandedTitleMarginTop_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleMarginTop\":4") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleMarginTop", v.expandedTitleMarginTop == 4) }
    @Test fun s3_8_expandedTitleMarginEnd_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleMarginEnd\":5") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleMarginEnd", v.expandedTitleMarginEnd == 5) }
    @Test fun s3_9_expandedTitleMarginBottom_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleMarginBottom\":6") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleMarginBottom", v.expandedTitleMarginBottom == 6) }
    @Test fun s3_10_expandedTitleSpacing_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"expandedTitleSpacing\":7") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("expandedTitleSpacing", v.expandedTitleSpacing == 7) }
    @Test fun s3_11_titleMaxLines_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"titleMaxLines\":2") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("titleMaxLines", v.maxLines == 2) }
    @Test fun s3_12_extraMultilineHeightEnabled_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"extraMultilineHeightEnabled\":true") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("extraMultilineHeightEnabled", v.isExtraMultilineHeightEnabled) }
    @Test fun s3_13_forceApplySystemWindowInsetTop_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"forceApplySystemWindowInsetTop\":true") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("forceApplySystemWindowInsetTop", v.isForceApplySystemWindowInsetTop) }
    @Test fun s3_14_scrimVisibleHeightTrigger_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"scrimVisibleHeightTrigger\":40") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("scrimVisibleHeightTrigger", v.scrimVisibleHeightTrigger == 40) }
    @Test fun s3_15_scrimAnimationDuration_CollapsingToolbarLayout() { val v = inflate("CollapsingToolbarLayout", "\"scrimAnimationDuration\":250") as com.google.android.material.appbar.CollapsingToolbarLayout; assertTrue("scrimAnimationDuration", v.scrimAnimationDuration == 250L) }
    @Test fun s3_16_minEms_TextInputLayout() { val v = inflate("TextInputLayout", "\"minEms\":4") as com.google.android.material.textfield.TextInputLayout; assertTrue("minEms", v.minEms == 4) }
    @Test fun s3_17_maxEms_TextInputLayout() { val v = inflate("TextInputLayout", "\"maxEms\":9") as com.google.android.material.textfield.TextInputLayout; assertTrue("maxEms", v.maxEms == 9) }
    @Test fun s3_18_hintMaxLines_TextInputLayout() { val v = inflate("TextInputLayout", "\"hintMaxLines\":2") as com.google.android.material.textfield.TextInputLayout; assertTrue("hintMaxLines", v.hintMaxLines == 2) }
    @Test fun s3_19_errorEnabled_TextInputLayout() { val v = inflate("TextInputLayout", "\"errorEnabled\":true") as com.google.android.material.textfield.TextInputLayout; assertTrue("errorEnabled", v.isErrorEnabled) }
    @Test fun s3_20_helperTextEnabled_TextInputLayout() { val v = inflate("TextInputLayout", "\"helperTextEnabled\":true") as com.google.android.material.textfield.TextInputLayout; assertTrue("helperTextEnabled", v.isHelperTextEnabled) }
    @Test fun s3_21_startIconMinSize_TextInputLayout() { val v = inflate("TextInputLayout", "\"startIconMinSize\":48") as com.google.android.material.textfield.TextInputLayout; assertTrue("startIconMinSize", v.startIconMinSize == 48) }
    @Test fun s3_22_endIconMinSize_TextInputLayout() { val v = inflate("TextInputLayout", "\"endIconMinSize\":52") as com.google.android.material.textfield.TextInputLayout; assertTrue("endIconMinSize", v.endIconMinSize == 52) }
    @Test fun s3_23_titleMarginStart_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"titleMarginStart\":3") as androidx.appcompat.widget.Toolbar; assertTrue("titleMarginStart", v.titleMarginStart == 3) }
    @Test fun s3_24_titleMarginTop_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"titleMarginTop\":4") as androidx.appcompat.widget.Toolbar; assertTrue("titleMarginTop", v.titleMarginTop == 4) }
    @Test fun s3_25_titleMarginEnd_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"titleMarginEnd\":5") as androidx.appcompat.widget.Toolbar; assertTrue("titleMarginEnd", v.titleMarginEnd == 5) }
    @Test fun s3_26_titleMarginBottom_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"titleMarginBottom\":6") as androidx.appcompat.widget.Toolbar; assertTrue("titleMarginBottom", v.titleMarginBottom == 6) }
    @Test fun s3_27_logoDescription_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"logoDescription\":\"logo\"") as androidx.appcompat.widget.Toolbar; assertTrue("logoDescription", v.logoDescription == "logo") }
    @Test fun s3_28_collapseContentDescription_MaterialToolbar() { val v = inflate("MaterialToolbar", "\"collapseContentDescription\":\"collapse\"") as androidx.appcompat.widget.Toolbar; assertTrue("collapseContentDescription", v.collapseContentDescription == "collapse") }
    @Test fun s3_29_simpleItemSelectedColor_MaterialAutoCompleteTextView() { val v = inflate("MaterialAutoCompleteTextView", "\"simpleItemSelectedColor\":-65536") as com.google.android.material.textfield.MaterialAutoCompleteTextView; assertTrue("simpleItemSelectedColor", v.simpleItemSelectedColor == -65536) }
}
