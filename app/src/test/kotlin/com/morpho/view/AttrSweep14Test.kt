package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Attr sweep 14: the four attributes added with ids 1982 to 1985 reach the real view. */
@RunWith(RobolectricTestRunner::class)
class AttrSweep14Test {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    private fun inflate(
        type: String,
        attrs: String,
    ): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun stateDescription() {
        assertEquals("On", inflate("View", "\"stateDescription\":\"On\"").stateDescription.toString())
    }

    @Test fun privateImeOptions() {
        assertEquals("com.example.ime", (inflate("TextView", "\"text\":\"x\",\"privateImeOptions\":\"com.example.ime\"") as TextView).privateImeOptions)
    }

    @Test fun lineBreakStyle() {
        assertEquals(3, (inflate("TextView", "\"text\":\"x\",\"lineBreakStyle\":\"balanced\"") as TextView).lineBreakStyle)
    }

    @Test fun lineBreakWordStyle() {
        assertEquals(1, (inflate("TextView", "\"text\":\"x\",\"lineBreakWordStyle\":\"phrase\"") as TextView).lineBreakWordStyle)
    }
}
