package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.button.MaterialButtonToggleGroup
import com.morpho.core.parser.ViewBlueprint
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

    override fun attrTableIds(): IntArray = (linear as? com.morpho.view.adapter.TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)

    override fun createView(context: Context): T = create(context)

    override fun applyAttributes(
        view: T,
        blueprint: ViewBlueprint,
    ) {
        linear.applyAttributes(view, blueprint)
        if (view is MaterialButtonToggleGroup) {
            blueprint.flag(Attr.SINGLE_SELECTION)?.let { view.isSingleSelection = it }
            blueprint.flag(Attr.SELECTION_REQUIRED)?.let { view.isSelectionRequired = it }
        }
    }

    override fun reset(view: T) {
        if (view is MaterialButtonToggleGroup) {
            view.isSingleSelection = false
            view.isSelectionRequired = false
            view.clearChecked()
        }
    }
}
