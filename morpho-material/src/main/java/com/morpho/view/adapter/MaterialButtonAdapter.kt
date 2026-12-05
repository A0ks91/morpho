package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.button.MaterialButton
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class MaterialButtonAdapter : ViewAdapter<MaterialButton> {
    /** The corner radius, stroke and icon a button was created with; each is set only when a layout names it. */
    private class ButtonDefaults(
        val cornerRadius: Int,
        val strokeWidth: Int,
        val icon: android.graphics.drawable.Drawable?,
    )

    override fun createView(context: Context): MaterialButton = MaterialButton(context)

    override fun captureDefaults(view: MaterialButton) {
        CreatedDefaults.capture(view, ButtonDefaults(view.cornerRadius, view.strokeWidth, view.icon))
    }

    override fun resetForPool(view: MaterialButton) {
        val created = CreatedDefaults.get(view) as? ButtonDefaults ?: return
        if (view.cornerRadius != created.cornerRadius) view.cornerRadius = created.cornerRadius
        if (view.strokeWidth != created.strokeWidth) view.strokeWidth = created.strokeWidth
        if (view.icon !== created.icon) view.icon = created.icon
    }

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
}
