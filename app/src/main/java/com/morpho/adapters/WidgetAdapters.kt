package com.morpho.adapters

import android.content.Context
import android.widget.NumberPicker
import android.widget.TimePicker
import android.widget.DatePicker
import android.view.ViewGroup
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import com.morpho.view.adapter.ViewAdapter

internal class NumberPickerAdapter : ViewAdapter<NumberPicker> {
    override fun createView(context: Context): NumberPicker = NumberPicker(context)

    companion object {
        private val MIN_VALUE = Attr.registerCustomAttr("minValue")
        private val MAX_VALUE = Attr.registerCustomAttr("maxValue")
    }

    override fun applyAttributes(view: NumberPicker, blueprint: ViewBlueprint) {
        view.minValue = blueprint.getIntAttr(MIN_VALUE, 0)
        view.maxValue = blueprint.getIntAttr(MAX_VALUE, 100)
    }
}

internal class TimePickerAdapter : ViewAdapter<TimePicker> {
    override fun createView(context: Context): TimePicker {
        return TimePicker(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    override fun applyAttributes(view: TimePicker, blueprint: ViewBlueprint) {
        // Basic attributes
    }
}

internal class DatePickerAdapter : ViewAdapter<DatePicker> {
    override fun createView(context: Context): DatePicker {
        return DatePicker(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    override fun applyAttributes(view: DatePicker, blueprint: ViewBlueprint) {
        // Basic attributes
    }
}

