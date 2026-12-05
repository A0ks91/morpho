package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import com.google.android.material.chip.Chip
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** chipCornerRadius is deprecated; the shape model is the supported way to round a Chip. */
private fun Chip.setCornerRadius(radius: Float) {
    shapeAppearanceModel =
        shapeAppearanceModel
            .toBuilder()
            .setAllCorners(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
            .build()
}

@com.morpho.annot.MorphoInternalApi public class ChipAdapter : ViewAdapter<Chip> {
    override fun createView(context: Context): Chip = Chip(context)

    override fun applyAttributes(
        view: Chip,
        blueprint: ViewBlueprint,
    ) {
        var hasChipIcon = false
        var chipIconRes = 0
        var chipIconEnabled = -1
        var hasCloseIcon = false
        var closeIconRes = 0
        var closeIconEnabled = -1
        var hasCheckedIcon = false
        var checkedIconRes = 0
        var checkedIconVisible = -1
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val c = v as Chip
                when (attrId) {
                    Attr.TEXT_SIZE -> c.textSize = Float.fromBits(value)
                    Attr.TEXT_COLOR -> c.setTextColor(value)
                    Attr.CHECKED -> c.isChecked = value == 1
                    Attr.CLICKABLE -> c.isCheckable = value == 1
                    Attr.CHIP_BACKGROUND_COLOR -> c.chipBackgroundColor = ColorStateList.valueOf(value)
                    Attr.CHIP_STROKE_COLOR -> c.chipStrokeColor = ColorStateList.valueOf(value)
                    Attr.CHIP_STROKE_WIDTH -> c.chipStrokeWidth = Float.fromBits(value)
                    Attr.CHIP_CORNER_RADIUS -> c.setCornerRadius(Float.fromBits(value))
                    Attr.CHIP_MIN_HEIGHT -> c.chipMinHeight = Float.fromBits(value)
                    Attr.CHIP_ICON -> {
                        hasChipIcon = true
                        chipIconRes = value
                    }
                    Attr.CHIP_ICON_ENABLED -> chipIconEnabled = value
                    Attr.CLOSE_ICON -> {
                        hasCloseIcon = true
                        closeIconRes = value
                    }
                    Attr.CLOSE_ICON_ENABLED -> closeIconEnabled = value
                    Attr.CLOSE_ICON_SIZE -> c.closeIconSize = Float.fromBits(value)
                    Attr.CLOSE_ICON_START_PADDING -> c.closeIconStartPadding = Float.fromBits(value)
                    Attr.CLOSE_ICON_END_PADDING -> c.closeIconEndPadding = Float.fromBits(value)
                    Attr.CHECKED_ICON -> {
                        hasCheckedIcon = true
                        checkedIconRes = value
                    }
                    Attr.CHECKED_ICON_VISIBLE -> checkedIconVisible = value
                }
            },
        )
        if (hasChipIcon && chipIconRes != 0) {
            view.chipIcon =
                androidx.core.content.ContextCompat
                    .getDrawable(view.context, chipIconRes)
            view.isChipIconVisible = chipIconEnabled != 0
        }
        if (hasCloseIcon && closeIconRes != 0) {
            view.closeIcon =
                androidx.core.content.ContextCompat
                    .getDrawable(view.context, closeIconRes)
            view.isCloseIconVisible = closeIconEnabled != 0
        }
        if (hasCheckedIcon && checkedIconRes != 0) {
            view.checkedIcon =
                androidx.core.content.ContextCompat
                    .getDrawable(view.context, checkedIconRes)
            view.isCheckedIconVisible = checkedIconVisible != 0
        }
        blueprint.colorStateList(Attr.CHIP_ICON_TINT)?.let { view.chipIconTint = it }
        blueprint.floatOrNull(Attr.CHIP_START_PADDING)?.let { view.chipStartPadding = it }
        blueprint.floatOrNull(Attr.CHIP_END_PADDING)?.let { view.chipEndPadding = it }
        blueprint.floatOrNull(Attr.TEXT_START_PADDING)?.let { view.textStartPadding = it }
        blueprint.floatOrNull(Attr.TEXT_END_PADDING)?.let { view.textEndPadding = it }
        blueprint.colorStateList(Attr.CHECKED_ICON_TINT)?.let { view.checkedIconTint = it }
        blueprint.colorStateList(Attr.CHIP_BACKGROUND_COLOR)?.let { view.chipBackgroundColor = it }
        blueprint.colorStateList(Attr.S8_CHIP_SURFACE_COLOR)?.let { ChipSurface.apply(view, it) }
        blueprint.colorStateList(Attr.CHIP_STROKE_COLOR)?.let { view.chipStrokeColor = it }
        blueprint.flag(Attr.ENSURE_MIN_TOUCH_TARGET_SIZE)?.let { view.setEnsureMinTouchTargetSize(it) }
        blueprint.typedAttrs?.let { it.getString(Attr.CHIP_TEXT)?.let { t -> view.text = t } }
    }

    override fun captureDefaults(view: Chip) {
        CreatedDefaults.capture(view, CreatedDefaults.Checkable(view.isCheckable))
    }

    /** The three icons and the checkable flag are set only when a layout names them, so a recycled chip kept them. */
    override fun resetForPool(view: Chip) {
        view.chipIcon = null
        view.closeIcon = null
        view.checkedIcon = null
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Checkable ?: return
        if (view.isCheckable != created.value) view.isCheckable = created.value
    }
}
