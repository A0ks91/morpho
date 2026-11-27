package com.morpho.view.adapter

import android.content.Context
import android.view.View
import android.widget.CheckBox
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.ImageButton
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Space
import android.widget.TextView
import android.widget.ToggleButton
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * One class for the widgets that need only a factory and the shared text handling.
 * Registered by [com.morpho.core.view.BuiltinAdapters].
 */
internal open class TextWidgetAdapter<T : TextView>(private val create: (Context) -> T) : ViewAdapter<T> {
    override fun createView(context: Context): T = create(context)
    override fun applyAttributes(view: T, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        TextViewAdapter.applyText(view, blueprint)
        if (view is CompoundButton) blueprint.flag(Attr.CHECKED)?.let { view.isChecked = it }
    }
    override fun reset(view: T) {
        view.text = ""
        if (view is CompoundButton) view.isChecked = false
    }
}

internal fun editTextAdapter() = TextWidgetAdapter(::EditText)
internal fun checkBoxAdapter() = TextWidgetAdapter(::CheckBox)
internal fun radioButtonAdapter() = TextWidgetAdapter(::RadioButton)
internal fun toggleButtonAdapter() = TextWidgetAdapter(::ToggleButton)

/** Plain View, Space and other attribute-only views. */
internal class SimpleViewAdapter<T : View>(private val create: (Context) -> T) : ViewAdapter<T> {
    override fun createView(context: Context): T = create(context)
    override fun applyAttributes(view: T, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }
}

internal fun plainViewAdapter() = SimpleViewAdapter(::View)
internal fun spaceAdapter() = SimpleViewAdapter(::Space)

internal class ImageButtonAdapter : ViewAdapter<ImageButton> {
    private val image = ImageViewAdapter()
    override fun createView(context: Context) = ImageButton(context)
    override fun applyAttributes(view: ImageButton, blueprint: ViewBlueprint) = image.applyAttributes(view, blueprint)
}

internal class RadioGroupAdapter : ViewAdapter<RadioGroup> {
    override fun createView(context: Context) = RadioGroup(context)
    override fun applyAttributes(view: RadioGroup, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.intOrNull(Attr.ORIENTATION)?.let { view.orientation = it }
    }
}

internal class SeekBarAdapter : ViewAdapter<SeekBar> {
    override fun createView(context: Context) = SeekBar(context)
    override fun applyAttributes(view: SeekBar, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.intOrNull(Attr.PROGRESS_MAX)?.let { view.max = it }
        blueprint.intOrNull(Attr.PROGRESS)?.let { view.progress = it }
    }
}

/** Reuses the adapter of a base class for a subclass that only needs a different factory. */
internal class SubclassAdapter<B : View, T : B>(
    private val create: (Context) -> T,
    private val base: ViewAdapter<B>
) : ViewAdapter<T> {
    override fun createView(context: Context): T = create(context)
    override fun applyAttributes(view: T, blueprint: ViewBlueprint) = base.applyAttributes(view, blueprint)
    override fun reset(view: T) = base.reset(view)
}

internal fun guidelineAdapter() = SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Guideline(c) }

/** `Barrier`: `barrierDirection` (start, end, left, right, top, bottom) and `referencedIds` (comma-separated node ids). */
internal class BarrierAdapter : ViewAdapter<androidx.constraintlayout.widget.Barrier> {
    override fun createView(context: Context) = androidx.constraintlayout.widget.Barrier(context)
    override fun applyAttributes(view: androidx.constraintlayout.widget.Barrier, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.string(Attr.BARRIER_DIRECTION)?.let { name ->
            val d = when (name.trim().lowercase()) {
                "left" -> androidx.constraintlayout.widget.Barrier.LEFT; "right" -> androidx.constraintlayout.widget.Barrier.RIGHT
                "top" -> androidx.constraintlayout.widget.Barrier.TOP; "bottom" -> androidx.constraintlayout.widget.Barrier.BOTTOM
                "start" -> androidx.constraintlayout.widget.Barrier.START; "end" -> androidx.constraintlayout.widget.Barrier.END
                else -> null
            }
            if (d != null) view.type = d
        }
        blueprint.string(Attr.REFERENCED_IDS)?.let { list ->
            val ids = list.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { com.morpho.core.inflate.ViewInflator.stableViewId(it) }
            view.referencedIds = ids.toIntArray()
        }
    }
}
