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
@com.morpho.annot.MorphoInternalApi public open class TextWidgetAdapter<T : TextView>(
    private val create: (Context) -> T,
    private val editField: Boolean = false,
) : ViewAdapter<T>, TableDrivenAdapter {
    override fun createView(context: Context): T = create(context)

    override fun attrTableIds(): IntArray = if (editField) TextAttributes.editIds() else TextAttributes.ids()

    override fun applyAttributes(
        view: T,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        TextViewAdapter.applyText(view, blueprint)
        if (view is CompoundButton) blueprint.flag(Attr.CHECKED)?.let { view.isChecked = it }
    }

    override fun reset(view: T) {
        view.text = ""
        if (view is CompoundButton) view.isChecked = false
    }
}

@com.morpho.annot.MorphoInternalApi public fun editTextAdapter(): TextWidgetAdapter<EditText> = TextWidgetAdapter(::EditText, editField = true)

@com.morpho.annot.MorphoInternalApi public fun checkBoxAdapter(): TextWidgetAdapter<CheckBox> = TextWidgetAdapter(::CheckBox)

@com.morpho.annot.MorphoInternalApi public fun radioButtonAdapter(): TextWidgetAdapter<RadioButton> = TextWidgetAdapter(::RadioButton)

@com.morpho.annot.MorphoInternalApi public fun toggleButtonAdapter(): TextWidgetAdapter<ToggleButton> = TextWidgetAdapter(::ToggleButton)

/** Plain View, Space and other attribute-only views. */
@com.morpho.annot.MorphoInternalApi public class SimpleViewAdapter<T : View>(
    private val create: (Context) -> T,
) : ViewAdapter<T> {
    override fun createView(context: Context): T = create(context)

    override fun applyAttributes(
        view: T,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
    }
}

@com.morpho.annot.MorphoInternalApi public fun plainViewAdapter(): SimpleViewAdapter<View> = SimpleViewAdapter(::View)

@com.morpho.annot.MorphoInternalApi public fun spaceAdapter(): SimpleViewAdapter<Space> = SimpleViewAdapter(::Space)

@com.morpho.annot.MorphoInternalApi public class ImageButtonAdapter : ViewAdapter<ImageButton>, TableDrivenAdapter {
    private val image = ImageViewAdapter()

    override fun createView(context: Context): ImageButton = ImageButton(context)

    override fun applyAttributes(
        view: ImageButton,
        blueprint: ViewBlueprint,
    ): Unit = image.applyAttributes(view, blueprint)

    /** The image adapter's table covers an image button too. */
    override fun attrTableIds(): IntArray = image.attrTableIds()
}

@com.morpho.annot.MorphoInternalApi public class RadioGroupAdapter : ViewAdapter<RadioGroup> {
    override fun createView(context: Context): RadioGroup = RadioGroup(context)

    override fun captureDefaults(view: RadioGroup) {
        CreatedDefaults.capture(view, CreatedDefaults.Orientation(view.orientation))
    }

    override fun resetForPool(view: RadioGroup) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Orientation ?: return
        if (view.orientation != created.value) view.orientation = created.value
    }

    override fun applyAttributes(
        view: RadioGroup,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        // Read through the shared reader: reading the name as an int returned the int default, so a group
        // written orientation="vertical" was set horizontal.
        LayoutAttrParsing.orientationOrNull(blueprint)?.let { view.orientation = it }
    }
}

@com.morpho.annot.MorphoInternalApi public class SeekBarAdapter : ViewAdapter<SeekBar> {
    override fun createView(context: Context): SeekBar = SeekBar(context)

    override fun applyAttributes(
        view: SeekBar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.intOrNull(Attr.PROGRESS_MAX)?.let { view.max = it }
        blueprint.intOrNull(Attr.PROGRESS)?.let { view.progress = it }
    }
}

/** Reuses the adapter of a base class for a subclass that only needs a different factory. */
@com.morpho.annot.MorphoInternalApi public class SubclassAdapter<B : View, T : B>(
    private val create: (Context) -> T,
    private val base: ViewAdapter<B>,
    private val overlay: ((ViewBlueprint) -> Int)? = null,
) : ViewAdapter<T>, TableDrivenAdapter {
    override fun createView(context: Context): T = create(context)

    override fun constructionOverlay(blueprint: ViewBlueprint): Int = overlay?.invoke(blueprint) ?: 0

    override fun applyAttributes(
        view: T,
        blueprint: ViewBlueprint,
    ): Unit = base.applyAttributes(view, blueprint)

    override fun reset(view: T): Unit = base.reset(view)

    override fun captureDefaults(view: T): Unit = base.captureDefaults(view)

    override fun resetForPool(view: T): Unit = base.resetForPool(view)

    /** The base adapter's table covers this subclass too; empty when the base is not table-driven. */
    override fun attrTableIds(): IntArray = (base as? TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)
}
