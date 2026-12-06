package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ExtendedFloatingActionButtonAdapter : ViewAdapter<ExtendedFloatingActionButton> {
    /** The icon and size a button was created with; both are set only when a layout names them. */
    private class FabDefaults(
        val icon: android.graphics.drawable.Drawable?,
        val extended: Boolean,
    )

    override fun createView(context: Context): ExtendedFloatingActionButton = ExtendedFloatingActionButton(context)

    override fun captureDefaults(view: ExtendedFloatingActionButton) {
        CreatedDefaults.capture(view, FabDefaults(view.icon, view.isExtended))
    }

    override fun resetForPool(view: ExtendedFloatingActionButton) {
        val created = CreatedDefaults.get(view) as? FabDefaults ?: return
        if (view.icon !== created.icon) view.icon = created.icon
        if (view.isExtended != created.extended) {
            if (created.extended) view.extend() else view.shrink()
        }
    }

    override fun applyAttributes(
        view: ExtendedFloatingActionButton,
        frame: ViewFrame,
    ) {
        var hasIcon = false
        var iconRes = 0
        ViewPropertyApplier.applyAll(
            view,
            frame,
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
        frame.getStringAttr(Attr.TEXT)?.let { t -> view.text = t }
    }
}
