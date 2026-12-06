package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.button.MaterialButtonToggleGroup
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/**
 * Bound to LinearLayout, not MaterialButtonGroup: that class exists only from Material 1.13, and a bound on it made the adapter
 * fail to load (`NoClassDefFoundError`) on 1.12, taking `MaterialButtonToggleGroup` down with it. Both groups are LinearLayouts.
 *
 * `MaterialButtonGroup` and `MaterialButtonToggleGroup`: orientation, plus singleSelection and selectionRequired on the toggle group. */
@com.morpho.annot.MorphoInternalApi public class ButtonGroupAdapter<T : android.widget.LinearLayout>(
    private val create: (Context) -> T,
) : ViewAdapter<T>, com.morpho.view.adapter.TableDrivenAdapter {
    private val linear = LinearLayoutAdapter()

    /** The selection settings a toggle group was created with. */
    private class ToggleDefaults(
        val singleSelection: Boolean,
        val selectionRequired: Boolean,
    )

    override fun attrTableIds(): IntArray = (linear as? com.morpho.view.adapter.TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)

    override fun createView(context: Context): T = create(context)

    override fun captureDefaults(view: T) {
        if (view is MaterialButtonToggleGroup) {
            CreatedDefaults.capture(view, ToggleDefaults(view.isSingleSelection, view.isSelectionRequired))
        }
    }

    override fun resetForPool(view: T) {
        if (view is MaterialButtonToggleGroup) {
            val created = CreatedDefaults.get(view) as? ToggleDefaults ?: return
            if (view.isSingleSelection != created.singleSelection) view.isSingleSelection = created.singleSelection
            if (view.isSelectionRequired != created.selectionRequired) view.isSelectionRequired = created.selectionRequired
        }
    }

    override fun applyAttributes(
        view: T,
        frame: ViewFrame,
    ) {
        linear.applyAttributes(view, frame)
        if (view is MaterialButtonToggleGroup) {
            frame.flag(Attr.SINGLE_SELECTION)?.let { view.isSingleSelection = it }
            frame.flag(Attr.SELECTION_REQUIRED)?.let { view.isSelectionRequired = it }
        }
    }
}
