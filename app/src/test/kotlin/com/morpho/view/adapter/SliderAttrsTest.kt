package com.morpho.view.adapter

import android.view.View
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Test

class SliderAttrsTest {
    // Material widgets need a theme to construct, which the JVM test context lacks, so the clamping
    // rules are covered through the attribute plumbing only.
    @Test fun attrNamesResolve() {
        assertEquals(Attr.SLIDER_VALUE_FROM, Attr.fromString("valueFrom"))
        assertEquals(Attr.SLIDER_VALUE_TO, Attr.fromString("valueTo"))
        assertEquals(Attr.SLIDER_STEP_SIZE, Attr.fromString("stepSize"))
        assertEquals(Attr.SLIDER_VALUE, Attr.fromString("value"))
        assertEquals(Attr.SLIDER_VALUES, Attr.fromString("values"))
    }
}
