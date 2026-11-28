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
class FamilyAttrsSweep5Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s5_0_weightSum_LinearLayout() { val v = inflate("LinearLayout", "\"weightSum\":3.0") as android.widget.LinearLayout; assertTrue("weightSum", v.weightSum == 3.0f) }
    @Test fun s5_1_baselineAligned_LinearLayout() { val v = inflate("LinearLayout", "\"baselineAligned\":false") as android.widget.LinearLayout; assertTrue("baselineAligned", !v.isBaselineAligned) }
    @Test fun s5_3_measureWithLargestChild_LinearLayout() { val v = inflate("LinearLayout", "\"measureWithLargestChild\":true") as android.widget.LinearLayout; assertTrue("measureWithLargestChild", v.isMeasureWithLargestChildEnabled) }
    @Test fun s5_4_dividerPadding_LinearLayout() { val v = inflate("LinearLayout", "\"dividerPadding\":5") as android.widget.LinearLayout; assertTrue("dividerPadding", v.dividerPadding == 5) }
    @Test fun s5_5_showDividers_LinearLayout() { val v = inflate("LinearLayout", "\"showDividers\":\"beginning|end\"") as android.widget.LinearLayout; assertTrue("showDividers", v.showDividers == 5) }
    @Test fun s5_6_autoSizeTextType_TextView() { val v = inflate("TextView", "\"autoSizeTextType\":\"uniform\"") as android.widget.TextView; assertTrue("autoSizeTextType", v.autoSizeTextType == 1) }
    @Test fun s5_7_autoSizeMinTextSize_TextView() { val v = inflate("TextView", "\"autoSizeMinTextSize\":9") as android.widget.TextView; assertTrue("autoSizeMinTextSize", v.autoSizeMinTextSize == 9 && v.autoSizeTextType == 1) }
    @Test fun s5_8_autoSizeMaxTextSize_TextView() { val v = inflate("TextView", "\"autoSizeMaxTextSize\":60") as android.widget.TextView; assertTrue("autoSizeMaxTextSize", v.autoSizeMaxTextSize == 60) }
    @Test fun s5_9_autoSizeStepGranularity_TextView() { val v = inflate("TextView", "\"autoSizeStepGranularity\":2") as android.widget.TextView; assertTrue("autoSizeStepGranularity", v.autoSizeStepGranularity == 2) }
    @Test fun s5_10_firstBaselineToTopHeight_TextView() { val v = inflate("TextView", "\"firstBaselineToTopHeight\":300") as android.widget.TextView; assertTrue("firstBaselineToTopHeight", v.firstBaselineToTopHeight == 300) }
    @Test fun s5_11_lastBaselineToBottomHeight_TextView() { val v = inflate("TextView", "\"lastBaselineToBottomHeight\":31") as android.widget.TextView; assertTrue("lastBaselineToBottomHeight", v.lastBaselineToBottomHeight == 31) }
    @Test fun s5_12_textLocale_TextView() { val v = inflate("TextView", "\"textLocale\":\"ar-EG\"") as android.widget.TextView; assertTrue("textLocale", v.textLocale.toLanguageTag() == "ar-EG") }

    @Test fun s9_autoSizePresetSizes_isAnInlineSpListAndAppliesUniformAutoSize() {
        val v = inflate("TextView", "\"autoSizePresetSizes\":\"20, 12,16, 16, x, -3\"") as android.widget.TextView
        assertTrue(v.autoSizeTextType == android.widget.TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM)
        val sp = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f, v.resources.displayMetrics)
        assertTrue(v.autoSizeTextAvailableSizes.toList() == listOf(12, 16, 20).map { (it * sp).toInt() })
        val none = inflate("TextView", "\"autoSizePresetSizes\":\"x,0\"") as android.widget.TextView
        assertTrue(none.autoSizeTextType == android.widget.TextView.AUTO_SIZE_TEXT_TYPE_NONE)
    }
}
