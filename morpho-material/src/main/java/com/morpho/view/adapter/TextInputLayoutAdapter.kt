package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.textfield.TextInputLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr
import com.morpho.core.render.MorphoResources

@com.morpho.annot.MorphoInternalApi public class TextInputLayoutAdapter : ViewAdapter<TextInputLayout> {
    override fun createView(context: Context): TextInputLayout = TextInputLayout(context)

    override fun applyAttributes(
        view: TextInputLayout,
        frame: ViewFrame,
    ) {
        var boxCTS = 0
        var boxCTE = 0
        var boxCBS = 0
        var boxCBE = 0
        var hasBoxRadii = false
        ViewPropertyApplier.applyAll(
            view,
            frame,
            AttrHandler { v, attrId, value, _ ->
                val til = v as TextInputLayout
                when (attrId) {
                    Attr.COUNTER_ENABLED -> til.isCounterEnabled = value == 1
                    Attr.COUNTER_MAX_LENGTH -> til.counterMaxLength = value
                    Attr.BOX_BACKGROUND_MODE -> til.boxBackgroundMode = value
                    Attr.BOX_BACKGROUND_COLOR -> til.boxBackgroundColor = value
                    Attr.BOX_STROKE_COLOR -> til.boxStrokeColor = value
                    Attr.BOX_STROKE_WIDTH -> til.boxStrokeWidth = value
                    Attr.BOX_STROKE_WIDTH_FOCUSED -> til.boxStrokeWidthFocused = value
                    Attr.BOX_CORNER_RADIUS_TOP_START -> {
                        boxCTS = value
                        hasBoxRadii = true
                    }
                    Attr.BOX_CORNER_RADIUS_TOP_END -> {
                        boxCTE = value
                        hasBoxRadii = true
                    }
                    Attr.BOX_CORNER_RADIUS_BOTTOM_START -> {
                        boxCBS = value
                        hasBoxRadii = true
                    }
                    Attr.BOX_CORNER_RADIUS_BOTTOM_END -> {
                        boxCBE = value
                        hasBoxRadii = true
                    }
                    Attr.HINT_ENABLED -> til.isHintEnabled = value == 1
                    Attr.HINT_ANIMATION_ENABLED -> til.isHintAnimationEnabled = value == 1
                }
            },
        )
        if (hasBoxRadii) view.setBoxCornerRadii(boxCTS.toFloat(), boxCTE.toFloat(), boxCBS.toFloat(), boxCBE.toFloat())
        frame.string(Attr.START_ICON_DRAWABLE)?.let { ref ->
            MorphoResources.drawable(view.context, ref)?.let {
                view.startIconDrawable =
                    it
            }
        }
        frame.string(Attr.END_ICON_MODE)?.trim()?.lowercase()?.let { m ->
            when (m) {
                "password_toggle" -> com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE
                "clear_text" -> com.google.android.material.textfield.TextInputLayout.END_ICON_CLEAR_TEXT
                "dropdown_menu" -> com.google.android.material.textfield.TextInputLayout.END_ICON_DROPDOWN_MENU
                "custom" -> com.google.android.material.textfield.TextInputLayout.END_ICON_CUSTOM
                "none" -> com.google.android.material.textfield.TextInputLayout.END_ICON_NONE
                else -> null
            }?.let { view.endIconMode = it }
        }
        frame.string(Attr.END_ICON_DRAWABLE)?.let { ref ->
            MorphoResources.drawable(view.context, ref)?.let { view.endIconDrawable = it }
        }
        frame.getStringAttr(Attr.HINT)?.let { view.hint = it }
        frame.getStringAttr(Attr.ERROR_TEXT)?.let { view.error = it }
        frame.getStringAttr(Attr.HELPER_TEXT)?.let { view.helperText = it }
        frame.getStringAttr(Attr.PLACEHOLDER_TEXT)?.let { view.placeholderText = it }
        frame.getStringAttr(Attr.PREFIX_TEXT)?.let { view.prefixText = it }
        frame.getStringAttr(Attr.SUFFIX_TEXT)?.let { view.suffixText = it }
    }

    /**
     * A TextInputLayout is not a TextView, so the pool's text defaults never reach it: without this a recycled
     * field kept the previous screen's hint, error, helper, placeholder, prefix and suffix text.
     */
    override fun resetForPool(view: TextInputLayout) {
        if (view.hint != null) view.hint = null
        if (view.error != null) view.error = null
        if (view.helperText != null) view.helperText = null
        if (view.isCounterEnabled) view.isCounterEnabled = false
        if (view.placeholderText != null) view.placeholderText = null
        if (view.prefixText != null) view.prefixText = null
        if (view.suffixText != null) view.suffixText = null
    }
}
