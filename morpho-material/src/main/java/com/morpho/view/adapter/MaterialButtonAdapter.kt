package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class MaterialButtonAdapter : ViewAdapter<MaterialButton> {
    override fun createView(context: Context): MaterialButton = MaterialButton(context)

    override fun applyAttributes(
        view: MaterialButton,
        blueprint: ViewBlueprint,
    ) {
        var hasStroke = false
        var strokeColor = 0
        var strokeWidth = 0
        var hasIcon = false
        var iconRes = 0
        var iconGravity = MaterialButton.ICON_GRAVITY_START
        var iconSize = 0
        var iconTint = 0
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val btn = v as MaterialButton
                when (attrId) {
                    Attr.TEXT_SIZE -> btn.textSize = Float.fromBits(value)
                    Attr.TEXT_COLOR -> btn.setTextColor(value)
                    Attr.CORNER_RADIUS -> btn.cornerRadius = value
                    Attr.RIPPLE_COLOR -> btn.rippleColor = ColorStateList.valueOf(value)
                    Attr.BACKGROUND_TINT -> btn.backgroundTintList = ColorStateList.valueOf(value)
                    Attr.STROKE_COLOR -> {
                        hasStroke = true
                        strokeColor = value
                    }
                    Attr.STROKE_WIDTH -> {
                        strokeWidth = value
                        if (!hasStroke) btn.strokeWidth = value
                    }
                    Attr.ICON -> {
                        hasIcon = true
                        iconRes = value
                    }
                    Attr.ICON_GRAVITY -> iconGravity = value
                    Attr.ICON_SIZE -> iconSize = value
                    Attr.ICON_TINT -> iconTint = value
                }
            },
        )
        if (hasStroke) {
            view.strokeColor = ColorStateList.valueOf(strokeColor)
            if (strokeWidth != 0) view.strokeWidth = strokeWidth
        }
        if (hasIcon && iconRes != 0) {
            view.setIconResource(iconRes)
            view.iconGravity = iconGravity
            if (iconSize != 0) view.iconSize = iconSize
            if (iconTint != 0) view.iconTint = ColorStateList.valueOf(iconTint)
        }
        blueprint.colorStateList(Attr.BACKGROUND_TINT_LIST)?.let { view.backgroundTintList = it }
        blueprint.colorStateList(Attr.STROKE_TINT)?.let { view.strokeColor = it }
        blueprint.colorStateList(Attr.ICON_TINT_LIST)?.let { view.iconTint = it }
        blueprint.typedAttrs?.let { typed ->
            view.text = typed.getString(Attr.TEXT) ?: ""
            typed.getString(Attr.HINT)?.let { view.hint = it }
        }
    }

    override fun resetForPool(view: MaterialButton) {
        view.icon = null
        view.strokeWidth = 0
    }

    override fun reset(view: MaterialButton) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.text = ""
        view.icon = null
        view.cornerRadius = 0
        view.strokeWidth = 0
    }
}
