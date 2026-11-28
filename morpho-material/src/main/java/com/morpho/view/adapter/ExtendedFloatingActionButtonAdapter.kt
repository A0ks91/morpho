package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ExtendedFloatingActionButtonAdapter : ViewAdapter<ExtendedFloatingActionButton> {
    override fun createView(context: Context): ExtendedFloatingActionButton = ExtendedFloatingActionButton(context)

    override fun applyAttributes(
        view: ExtendedFloatingActionButton,
        blueprint: ViewBlueprint,
    ) {
        var hasIcon = false
        var iconRes = 0
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val fab = v as ExtendedFloatingActionButton
                when (attrId) {
                    Attr.TEXT_SIZE -> fab.textSize = Float.fromBits(value)
                    Attr.TEXT_COLOR -> fab.setTextColor(value)
                    Attr.ICON -> {
                        hasIcon = true
                        iconRes = value
                    }
                    Attr.ICON_SIZE -> fab.iconSize = value
                    Attr.BACKGROUND_TINT -> fab.backgroundTintList = ColorStateList.valueOf(value)
                    Attr.RIPPLE_COLOR -> fab.rippleColor = ColorStateList.valueOf(value)
                    Attr.FAB_SIZE -> if (value == 1) fab.extend() else fab.shrink()
                }
            },
        )
        if (hasIcon && iconRes != 0) view.setIconResource(iconRes)
        blueprint.typedAttrs?.let { it.getString(Attr.TEXT)?.let { t -> view.text = t } }
    }

    override fun reset(view: ExtendedFloatingActionButton) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.text = ""
        view.icon = null
    }
}
