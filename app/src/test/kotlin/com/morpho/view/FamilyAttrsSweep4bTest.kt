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
class FamilyAttrsSweep4bTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s4b_0_switchPadding_SwitchCompat() { val v = inflate("SwitchCompat", "\"switchPadding\":6") as androidx.appcompat.widget.SwitchCompat; assertTrue("switchPadding", v.switchPadding == 6) }
    @Test fun s4b_1_switchMinWidth_SwitchCompat() { val v = inflate("SwitchCompat", "\"switchMinWidth\":80") as androidx.appcompat.widget.SwitchCompat; assertTrue("switchMinWidth", v.switchMinWidth == 80) }
    @Test fun s4b_2_thumbTextPadding_SwitchCompat() { val v = inflate("SwitchCompat", "\"thumbTextPadding\":7") as androidx.appcompat.widget.SwitchCompat; assertTrue("thumbTextPadding", v.thumbTextPadding == 7) }
    @Test fun s4b_3_splitTrack_SwitchCompat() { val v = inflate("SwitchCompat", "\"splitTrack\":true") as androidx.appcompat.widget.SwitchCompat; assertTrue("splitTrack", v.splitTrack) }
    @Test fun s4b_4_showText_SwitchCompat() { val v = inflate("SwitchCompat", "\"showText\":true") as androidx.appcompat.widget.SwitchCompat; assertTrue("showText", v.showText) }
}
