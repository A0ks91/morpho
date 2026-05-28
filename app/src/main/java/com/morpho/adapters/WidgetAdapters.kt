package com.morpho.adapters

import android.content.Context
import android.widget.NumberPicker
import android.widget.TimePicker
import android.widget.DatePicker
import android.widget.FrameLayout
import android.view.ViewGroup
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import com.morpho.view.adapter.ViewAdapter

class NumberPickerAdapter : ViewAdapter<NumberPicker> {
    override fun createView(context: Context): NumberPicker {
        return NumberPicker(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    override fun applyAttributes(view: NumberPicker, blueprint: ViewBlueprint) {
        blueprint.getAttr(Attr.forName("minValue"))?.let { view.minValue = (it as? Number)?.toInt() ?: 0 }
        blueprint.getAttr(Attr.forName("maxValue"))?.let { view.maxValue = (it as? Number)?.toInt() ?: 100 }
    }
}

class TimePickerAdapter : ViewAdapter<TimePicker> {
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

class DatePickerAdapter : ViewAdapter<DatePicker> {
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

class FrameLayoutAdapter : ViewAdapter<FrameLayout> {
    override fun createView(context: Context): FrameLayout = FrameLayout(context)

    override fun applyAttributes(view: FrameLayout, blueprint: ViewBlueprint) {
        // Basic attributes
    }
}