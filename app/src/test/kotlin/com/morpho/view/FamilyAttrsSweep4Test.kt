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
class FamilyAttrsSweep4Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s4_0_trackInnerCornerRadius_LinearProgressIndicator() { val v = inflate("LinearProgressIndicator", "\"trackInnerCornerRadius\":1") as com.google.android.material.progressindicator.LinearProgressIndicator; assertTrue("trackInnerCornerRadius", v.trackInnerCornerRadius == 1) }
    @Test fun s4_1_trackStopIndicatorPadding_LinearProgressIndicator() { val v = inflate("LinearProgressIndicator", "\"trackStopIndicatorPadding\":2") as com.google.android.material.progressindicator.LinearProgressIndicator; assertTrue("trackStopIndicatorPadding", v.trackStopIndicatorPadding == 2) }
    @Test fun s4_2_indicatorInset_CircularProgressIndicator() { val v = inflate("CircularProgressIndicator", "\"indicatorInset\":4") as com.google.android.material.progressindicator.CircularProgressIndicator; assertTrue("indicatorInset", v.indicatorInset == 4) }
    @Test fun s4_3_overflowMode_MaterialButtonGroup() { val v = inflate("MaterialButtonGroup", "\"overflowMode\":\"wrap\"") as com.google.android.material.button.MaterialButtonGroup; assertTrue("overflowMode", v.overflowMode == 2) }
}
