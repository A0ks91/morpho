package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.chip.ChipGroup
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ChipGroupAdapter : ViewAdapter<ChipGroup> {
    override fun createView(context: Context): ChipGroup = ChipGroup(context)

    override fun applyAttributes(
        view: ChipGroup,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val cg = v as ChipGroup
                when (attrId) {
                    Attr.CHIP_SPACING -> {
                        // Set both horizontal and vertical spacing to the same value
                        cg.setChipSpacing(value)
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

    override fun reset(view: ChipGroup) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.isSingleSelection = false
        view.isSelectionRequired = false
        view.isSingleLine = false
        view.removeAllViews()
    }
}
