package com.morpho.adapters

import android.content.Context
import android.view.ViewGroup
import android.widget.DatePicker
import android.widget.NumberPicker
import android.widget.TimePicker
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewAdapter
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class NumberPickerAdapter : ViewAdapter<NumberPicker> {
    override fun createView(context: Context): NumberPicker = NumberPicker(context)

    public companion object {
        private val MIN_VALUE = Attr.registerCustomAttr("minValue")
        private val MAX_VALUE = Attr.registerCustomAttr("maxValue")
    }

    override fun applyAttributes(
        view: NumberPicker,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        val min = blueprint.getIntAttr(MIN_VALUE, view.minValue)
        val max = blueprint.getIntAttr(MAX_VALUE, view.maxValue)
        // Order the writes so the intermediate range is never inverted
        // (same rule as SliderRules for Material sliders).
        if (min > view.maxValue) {
            view.maxValue = max
            view.minValue = min
        } else {
            view.minValue = min
            view.maxValue = max
        }
    }
}

@com.morpho.annot.MorphoInternalApi public class TimePickerAdapter : ViewAdapter<TimePicker> {
    override fun createView(context: Context): TimePicker =
        TimePicker(context).apply {
            layoutParams =
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
        }

    override fun applyAttributes(
        view: TimePicker,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }
}

@com.morpho.annot.MorphoInternalApi public class DatePickerAdapter : ViewAdapter<DatePicker> {
    override fun createView(context: Context): DatePicker =
        DatePicker(context).apply {
            layoutParams =
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
        }

    override fun applyAttributes(
        view: DatePicker,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }
}
