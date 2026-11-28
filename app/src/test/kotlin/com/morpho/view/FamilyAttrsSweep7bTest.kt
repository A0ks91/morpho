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
class FamilyAttrsSweep7bTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun s7_0_thumb_SwitchCompat() { val v = inflate("SwitchCompat", "\"thumb\":\"@android:drawable/ic_menu_add\"") as androidx.appcompat.widget.SwitchCompat; assertTrue("thumb", v.thumbDrawable != null) }
    @Test fun s7_1_track_SwitchCompat() { val v = inflate("SwitchCompat", "\"track\":\"@android:drawable/ic_menu_add\"") as androidx.appcompat.widget.SwitchCompat; assertTrue("track", v.trackDrawable != null) }
}
