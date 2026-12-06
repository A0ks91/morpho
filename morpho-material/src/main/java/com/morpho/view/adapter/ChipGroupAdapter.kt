package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.chip.ChipGroup
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ChipGroupAdapter : ViewAdapter<ChipGroup> {
    /** The selection settings a group was created with; each is set only when a layout names it. */
    private class GroupDefaults(
        val singleSelection: Boolean,
        val selectionRequired: Boolean,
        val singleLine: Boolean,
    )

    override fun createView(context: Context): ChipGroup = ChipGroup(context)

    override fun captureDefaults(view: ChipGroup) {
        CreatedDefaults.capture(view, GroupDefaults(view.isSingleSelection, view.isSelectionRequired, view.isSingleLine))
    }

    override fun resetForPool(view: ChipGroup) {
        val created = CreatedDefaults.get(view) as? GroupDefaults ?: return
        if (view.isSingleSelection != created.singleSelection) view.isSingleSelection = created.singleSelection
        if (view.isSelectionRequired != created.selectionRequired) view.isSelectionRequired = created.selectionRequired
        if (view.isSingleLine != created.singleLine) view.isSingleLine = created.singleLine
    }

    override fun applyAttributes(
        view: ChipGroup,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            frame,
            AttrHandler { v, attrId, value, _ ->
                val cg = v as ChipGroup
                when (attrId) {
                    Attr.CHIP_SPACING -> {
                        // One value sets both axes, and setChipSpacing only reaches one of them.
                        cg.setChipSpacingHorizontal(value)
                        cg.setChipSpacingVertical(value)
                    }
                    Attr.CHIP_SPACING_HORIZONTAL -> cg.setChipSpacingHorizontal(value)
                    Attr.CHIP_SPACING_VERTICAL -> cg.setChipSpacingVertical(value)
                    Attr.SINGLE_SELECTION -> cg.setSingleSelection(value == 1)
                    Attr.SELECTION_REQUIRED -> cg.setSelectionRequired(value == 1)
                    Attr.CHIP_GROUP_SINGLE_LINE -> cg.setSingleLine(value == 1)
                }
            },
        )
    }
}
