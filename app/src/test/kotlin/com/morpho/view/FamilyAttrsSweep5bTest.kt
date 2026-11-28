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
class FamilyAttrsSweep5bTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s5_0_weightSum_LinearLayoutCompat() { val v = inflate("LinearLayoutCompat", "\"weightSum\":3.0") as androidx.appcompat.widget.LinearLayoutCompat; assertTrue("weightSum", v.weightSum == 3.0f) }
    @Test fun s5_1_baselineAligned_LinearLayoutCompat() { val v = inflate("LinearLayoutCompat", "\"baselineAligned\":false") as androidx.appcompat.widget.LinearLayoutCompat; assertTrue("baselineAligned", !v.isBaselineAligned) }
    @Test fun s5_2_measureWithLargestChild_LinearLayoutCompat() { val v = inflate("LinearLayoutCompat", "\"measureWithLargestChild\":true") as androidx.appcompat.widget.LinearLayoutCompat; assertTrue("measureWithLargestChild", v.isMeasureWithLargestChildEnabled) }
    @Test fun s5_3_dividerPadding_LinearLayoutCompat() { val v = inflate("LinearLayoutCompat", "\"dividerPadding\":5") as androidx.appcompat.widget.LinearLayoutCompat; assertTrue("dividerPadding", v.dividerPadding == 5) }
    @Test fun s5_4_showDividers_LinearLayoutCompat() { val v = inflate("LinearLayoutCompat", "\"showDividers\":\"middle\"") as androidx.appcompat.widget.LinearLayoutCompat; assertTrue("showDividers", v.showDividers == 2) }
}
