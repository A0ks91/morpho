package com.morpho.view.adapter

import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Text attributes shared by TextView, Button, EditText, CheckBox, Switch and the
 * other TextView subclasses. Only attributes present in the blueprint are applied.
 */
@com.morpho.annot.MorphoInternalApi public object TextAttributes {
    public fun apply(
        view: TextView,
        bp: ViewBlueprint,
    ) {
        // First: setInputType resets single-line state, so maxLines/singleLine must come after it.
        if (bp.hasAttr(Attr.INPUT_TYPE)) {
            val type = bp.string(Attr.INPUT_TYPE)?.let(::parseInputType) ?: bp.getIntAttr(Attr.INPUT_TYPE)
            view.inputType = type
        }
        bp.string(Attr.HINT)?.let { view.hint = it }
        bp.intOrNull(Attr.TEXT_COLOR_HINT)?.let { view.setHintTextColor(it) }
        bp.intOrNull(Attr.MAX_LINES)?.let { view.maxLines = it }
        bp.flag(Attr.SINGLE_LINE)?.let { view.isSingleLine = it }
        // editable=false makes a read-only field: no key input, no caret (EditText only).
        if (view is android.widget.EditText && bp.flag(Attr.EDITABLE) == false) {
            view.keyListener = null
            view.isCursorVisible = false
        }
        bp.flag(Attr.TEXT_ALL_CAPS)?.let { view.isAllCaps = it }
        bp.floatOrNull(Attr.LETTER_SPACING)?.let { view.letterSpacing = it }
        bp.floatOrNull(Attr.TEXT_SCALE_X)?.let { view.textScaleX = it }
        if (bp.hasAttr(Attr.LINE_SPACING_EXTRA) || bp.hasAttr(Attr.LINE_SPACING_MULTIPLIER)) {
            view.setLineSpacing(
                bp.floatOrNull(Attr.LINE_SPACING_EXTRA) ?: view.lineSpacingExtra,
                bp.floatOrNull(Attr.LINE_SPACING_MULTIPLIER) ?: view.lineSpacingMultiplier,
            )
        }
        bp.string(Attr.TEXT_STYLE)?.let { view.setTypeface(view.typeface, parseStyle(it)) }
        bp.string(Attr.FONT_FAMILY)?.let { view.typeface = Typeface.create(it, view.typeface?.style ?: Typeface.NORMAL) }
        if (bp.hasAttr(Attr.SHADOW_RADIUS) || bp.hasAttr(Attr.SHADOW_COLOR)) {
            view.setShadowLayer(
                bp.floatOrNull(Attr.SHADOW_RADIUS) ?: 0f,
                bp.floatOrNull(Attr.SHADOW_DX) ?: 0f,
                bp.floatOrNull(Attr.SHADOW_DY) ?: 0f,
                bp.intOrNull(Attr.SHADOW_COLOR) ?: 0,
            )
        }
        bp.intOrNull(Attr.MAX_LENGTH)?.let { max ->
            view.filters = view.filters.filterNot { it is InputFilter.LengthFilter }.toTypedArray() +
                InputFilter.LengthFilter(max)
        }
        bp.flag(Attr.CURSOR_VISIBLE)?.let { view.isCursorVisible = it }
        bp.string(Attr.IME_OPTIONS)?.let { v ->
            var o = 0
            for (p in v.split('|')) {
                o = o or
                    when (p.trim()) {
                        "actionNone" -> android.view.inputmethod.EditorInfo.IME_ACTION_NONE
                        "actionGo" -> android.view.inputmethod.EditorInfo.IME_ACTION_GO
                        "actionSearch" -> android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                        "actionSend" -> android.view.inputmethod.EditorInfo.IME_ACTION_SEND
                        "actionNext" -> android.view.inputmethod.EditorInfo.IME_ACTION_NEXT
                        "actionDone" -> android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                        "flagNoExtractUi" -> android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
                        "flagNoFullscreen" -> android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN
                        else -> 0
                    }
            }
            if (o != 0) view.imeOptions = o
        }
        bp.string(Attr.ELLIPSIZE)?.trim()?.lowercase()?.let { name ->
            when (name) {
                "end" -> android.text.TextUtils.TruncateAt.END
                "start" -> android.text.TextUtils.TruncateAt.START
                "middle" -> android.text.TextUtils.TruncateAt.MIDDLE
                "marquee" -> android.text.TextUtils.TruncateAt.MARQUEE
                else -> null
            }?.let { view.ellipsize = it }
        }
        bp.intOrNull(Attr.MIN_LINES)?.let { view.minLines = it }
        bp.intOrNull(Attr.LINES)?.let { view.setLines(it) }
        bp.string(Attr.AUTO_LINK)?.let { v ->
            var mask = 0
            for (p in v.split('|')) {
                mask = mask or
                    when (p.trim().lowercase()) {
                        "web" -> android.text.util.Linkify.WEB_URLS
                        "email" -> android.text.util.Linkify.EMAIL_ADDRESSES
                        "phone" -> android.text.util.Linkify.PHONE_NUMBERS
                        "map" -> LINKIFY_MAP
                        "all" -> LINKIFY_ALL
                        else -> 0
                    }
            }
            if (mask != 0) view.autoLinkMask = mask
        }
        bp.flag(Attr.TEXT_IS_SELECTABLE)?.let { view.setTextIsSelectable(it) }
        bp.floatOrNull(Attr.LINE_HEIGHT)?.let { if (android.os.Build.VERSION.SDK_INT >= 28) view.lineHeight = it.toInt() }
    }

    public fun parseStyle(s: String): Int {
        var style = Typeface.NORMAL
        for (part in s.split('|')) {
            when (part.trim().lowercase()) {
                "bold" -> style = style or Typeface.BOLD
                "italic" -> style = style or Typeface.ITALIC
            }
        }
        return style
    }

    /** Accepts XML names joined by `|`, for example `textEmailAddress` or `number|numberDecimal`. */
    public fun parseInputType(s: String): Int? {
        var type = 0
        var known = false
        for (part in s.split('|')) {
            val v =
                when (part.trim()) {
                    "text" -> InputType.TYPE_CLASS_TEXT
                    "textEmailAddress" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                    "textPassword" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    "textCapCharacters" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                    "textCapWords" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
                    "textCapSentences" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    "textAutoCorrect" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
                    "textAutoComplete" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE
                    "textNoSuggestions" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    "textVisiblePassword" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    "textPostalAddress" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
                    "textWebEmailAddress" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                    "textWebPassword" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                    "date" -> InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE
                    "time" -> InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME
                    "textMultiLine" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    "textPersonName" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                    "textUri" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                    "number" -> InputType.TYPE_CLASS_NUMBER
                    "numberDecimal" -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                    "numberSigned" -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED
                    "numberPassword" -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
                    "phone" -> InputType.TYPE_CLASS_PHONE
                    "datetime" -> InputType.TYPE_CLASS_DATETIME
                    "none" -> InputType.TYPE_NULL
                    else -> continue
                }
            known = true
            type = type or v
        }
        return if (known) type else null
    }
}

// Linkify.MAP_ADDRESSES and ALL are deprecated (API 28) in favour of TextClassifier, which has no flag-based equivalent for a layout attribute.
// They stay as the fallback, isolated here so the suppression covers these two constants only.
@Suppress("DEPRECATION")
private const val LINKIFY_MAP: Int = android.text.util.Linkify.MAP_ADDRESSES

@Suppress("DEPRECATION")
private const val LINKIFY_ALL: Int = android.text.util.Linkify.ALL
