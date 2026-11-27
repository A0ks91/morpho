package com.morpho.view.adapter

import android.view.View
import android.widget.DatePicker
import android.widget.FrameLayout
import android.widget.NumberPicker
import android.widget.TimePicker
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * NumberPicker, TimePicker and DatePicker dropped every common attribute
 * (visibility, background, alpha, enabled...) because their adapters never
 * applied the shared common-attribute pass (full review F7).
 */
@RunWith(RobolectricTestRunner::class)
class PickerAdaptersTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    private fun inflate(type: String, attrs: String): View {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs}}}"""
        val container = FrameLayout(ctx)
        return com.morpho.api.MorphoEngine().inflateSync(container, json.byteInputStream()).getOrThrow()
    }

    @Test fun timePickerAppliesCommonAttributes() {
        val view = inflate("TimePicker", """"visibility":"gone","alpha":0.5""")
        assertEquals(View.GONE, (view as TimePicker).visibility)
        assertEquals(0.5f, view.alpha)
    }

    @Test fun datePickerAppliesCommonAttributes() {
        val view = inflate("DatePicker", """"visibility":"invisible","enabled":false""")
        assertEquals(View.INVISIBLE, view.visibility)
        assertEquals(false, view.isEnabled)
    }

    @Test fun numberPickerAppliesCommonAttributesAndRange() {
        val view = inflate("NumberPicker", """"minValue":200,"maxValue":300,"visibility":"gone"""")
        val picker = view as NumberPicker
        assertEquals(200, picker.minValue)
        assertEquals(300, picker.maxValue)
        assertEquals(View.GONE, picker.visibility)
    }
    @Test fun recycledPickerKeepsInternalChildren() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
        val engine = com.morpho.api.MorphoEngine()
        val container = FrameLayout(ctx)
        val pickerJson = """{"version":1,"root":{"type":"TimePicker","attributes":{"visibility":"gone"}}}"""
        val otherJson = """{"version":1,"root":{"type":"LinearLayout","children":[{"type":"TextView","attributes":{"text":"t"}}]}}"""

        engine.inflateSync(container, pickerJson.byteInputStream()).getOrThrow()
        // Rebuild with another layout: the picker goes back to the pool.
        engine.inflateSync(container, otherJson.byteInputStream()).getOrThrow()
        // Inflate the picker layout again: a recycled picker must still work.
        val view = engine.inflateSync(container, pickerJson.byteInputStream()).getOrThrow() as TimePicker
        assertEquals(View.GONE, view.visibility)
        assert(view.childCount > 0) { "recycled TimePicker lost its internal children" }
    }
}
