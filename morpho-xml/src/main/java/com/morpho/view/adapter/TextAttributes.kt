package com.morpho.view.adapter

import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/**
 * Text attributes shared by TextView, Button, EditText, CheckBox, Switch and the
 * other TextView subclasses. Only attributes present in the blueprint are applied.
 */
@com.morpho.annot.MorphoInternalApi public object TextAttributes {
    /** Built on first use of a text view, cached; a racing build writes the same content. */
    @Volatile private var table: Array<AttrRow?>? = null

    /** The shared text table, so every text type dispatches through one indexed lookup per present attr. */
    public fun table(): Array<AttrRow?> {
        table?.let { return it }
        val t = buildTable()
        table = t
        return t
    }

    private fun buildTable(): Array<AttrRow?> {
        val tv = { v: android.view.View -> v as TextView }
        return AttrTable.build(
            // setInputType resets single-line state, so every row that single-line state can undo
            // applies the input type itself first; the table is keyed by id, not by call order.
            Attr.INPUT_TYPE to AttrRow { v, bp -> applyInputType(tv(v), bp) },
            Attr.HINT to AttrRow { v, bp -> bp.string(Attr.HINT)?.let { tv(v).hint = it } },
            Attr.TEXT_COLOR_HINT to AttrRow { v, bp -> bp.intOrNull(Attr.TEXT_COLOR_HINT)?.let { tv(v).setHintTextColor(it) } },
            Attr.MAX_LINES to AttrRow { v, bp ->
                val view = tv(v)
                applyInputType(view, bp)
                applyLines(view, bp)
            },
            Attr.SINGLE_LINE to AttrRow { v, bp ->
                val view = tv(v)
                applyInputType(view, bp)
                bp.flag(Attr.SINGLE_LINE)?.let { view.isSingleLine = it }
            },
            Attr.TEXT_ALL_CAPS to AttrRow { v, bp -> bp.flag(Attr.TEXT_ALL_CAPS)?.let { tv(v).isAllCaps = it } },
            Attr.LETTER_SPACING to AttrRow { v, bp -> bp.floatOrNull(Attr.LETTER_SPACING)?.let { tv(v).letterSpacing = it } },
            Attr.TEXT_SCALE_X to AttrRow { v, bp -> bp.floatOrNull(Attr.TEXT_SCALE_X)?.let { tv(v).textScaleX = it } },
            Attr.LINE_SPACING_EXTRA to AttrRow { v, bp -> applyLineSpacing(tv(v), bp) },
            Attr.LINE_SPACING_MULTIPLIER to AttrRow { v, bp -> applyLineSpacing(tv(v), bp) },
            // The family row applies the text style before these, so the font only has to read it.
            Attr.TEXT_STYLE to AttrRow { v, bp ->
                val view = tv(v)
                bp.string(Attr.TEXT_STYLE)?.let { view.setTypeface(view.typeface, parseStyle(it)) }
            },
            Attr.FONT_FAMILY to AttrRow { v, bp ->
                val view = tv(v)
                bp.string(Attr.FONT_FAMILY)?.let { view.typeface = Typeface.create(it, view.typeface?.style ?: Typeface.NORMAL) }
            },
            Attr.SHADOW_RADIUS to AttrRow { v, bp -> applyShadow(tv(v), bp) },
            Attr.SHADOW_COLOR to AttrRow { v, bp -> applyShadow(tv(v), bp) },
            Attr.MAX_LENGTH to AttrRow { v, bp ->
                val view = tv(v)
                bp.intOrNull(Attr.MAX_LENGTH)?.let { max ->
                    view.filters = view.filters.filterNot { it is InputFilter.LengthFilter }.toTypedArray() +
                        InputFilter.LengthFilter(max)
                }
            },
            Attr.CURSOR_VISIBLE to AttrRow { v, bp -> bp.flag(Attr.CURSOR_VISIBLE)?.let { tv(v).isCursorVisible = it } },
            Attr.IME_OPTIONS to AttrRow { v, bp ->
                bp.string(Attr.IME_OPTIONS)?.let { applyImeOptions(tv(v), it) }
            },
            Attr.ELLIPSIZE to AttrRow { v, bp -> bp.string(Attr.ELLIPSIZE)?.let { applyEllipsize(tv(v), it) } },
            Attr.MIN_LINES to AttrRow { v, bp -> applyLines(tv(v), bp) },
            Attr.LINES to AttrRow { v, bp -> applyLines(tv(v), bp) },
            Attr.AUTO_LINK to AttrRow { v, bp -> bp.string(Attr.AUTO_LINK)?.let { applyAutoLink(tv(v), it) } },
            Attr.TEXT_IS_SELECTABLE to AttrRow { v, bp -> bp.flag(Attr.TEXT_IS_SELECTABLE)?.let { tv(v).setTextIsSelectable(it) } },
            Attr.LINE_HEIGHT to AttrRow { v, bp ->
                bp.floatOrNull(Attr.LINE_HEIGHT)?.let {
                    if (android.os.Build.VERSION.SDK_INT >= 28) tv(v).lineHeight = it.toInt()
                }
            },
        )
    }

    /** The shared text table plus `editable`, for the types that are edit fields. */
    @Volatile private var editTable: Array<AttrRow?>? = null

    public fun editTable(): Array<AttrRow?> {
        editTable?.let { return it }
        val t = table().copyOf()
        // editable=false makes a read-only field: no key input, no caret (EditText only).
        t[Attr.EDITABLE] = AttrRow { v, bp ->
            val view = v as android.widget.EditText
            if (bp.flag(Attr.EDITABLE) == false) {
                view.keyListener = null
                view.isCursorVisible = false
            }
        }
        editTable = t
        return t
    }

    /** The ids the shared text table holds. */
    public fun ids(): IntArray = AttrTable.idsOf(table())

    /** The ids the edit-text table holds. */
    public fun editIds(): IntArray = AttrTable.idsOf(editTable())

    /** Applies the text attributes plus `editable`, for edit fields. */
    public fun applyToEditText(
        view: TextView,
        bp: ViewFrame,
    ) {
        AttrTable.apply(editTable(), view, bp)
    }

    /** Applies every text attribute the blueprint holds, one indexed lookup per present attribute. */
    public fun apply(
        view: TextView,
        bp: ViewFrame,
    ) {
        AttrTable.apply(table(), view, bp)
    }

    private fun applyInputType(
        view: TextView,
        bp: ViewFrame,
    ) {
        if (!bp.hasAttr(Attr.INPUT_TYPE)) return
        // An unknown name or no value leaves the field alone rather than clearing it to TYPE_NULL.
        val type = bp.string(Attr.INPUT_TYPE)?.let(::parseInputType) ?: bp.intOrNull(Attr.INPUT_TYPE) ?: return
        view.inputType = type
    }

    /**
     * `lines` is a shorthand for both bounds, and the specific bound wins: setLines after maxLines
     * would clobber it. All three attrs compute here, so their firing order does not matter.
     */
    private fun applyLines(
        view: TextView,
        bp: ViewFrame,
    ) {
        val lines = bp.intOrNull(Attr.LINES)
        val min = bp.intOrNull(Attr.MIN_LINES) ?: lines
        val max = bp.intOrNull(Attr.MAX_LINES) ?: lines
        if (min != null) view.minLines = min
        if (max != null) view.maxLines = max
    }

    private fun applyLineSpacing(
        view: TextView,
        bp: ViewFrame,
    ) {
        if (!bp.hasAttr(Attr.LINE_SPACING_EXTRA) && !bp.hasAttr(Attr.LINE_SPACING_MULTIPLIER)) return
        view.setLineSpacing(
            bp.floatOrNull(Attr.LINE_SPACING_EXTRA) ?: view.lineSpacingExtra,
            bp.floatOrNull(Attr.LINE_SPACING_MULTIPLIER) ?: view.lineSpacingMultiplier,
        )
    }

    private fun applyShadow(
        view: TextView,
        bp: ViewFrame,
    ) {
        if (!bp.hasAttr(Attr.SHADOW_RADIUS) && !bp.hasAttr(Attr.SHADOW_COLOR)) return
        view.setShadowLayer(
            bp.floatOrNull(Attr.SHADOW_RADIUS) ?: 0f,
            bp.floatOrNull(Attr.SHADOW_DX) ?: 0f,
            bp.floatOrNull(Attr.SHADOW_DY) ?: 0f,
            bp.intOrNull(Attr.SHADOW_COLOR) ?: 0,
        )
    }

    private fun applyImeOptions(
        view: TextView,
        v: String,
    ) {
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

    private fun applyEllipsize(
        view: TextView,
        raw: String,
    ) {
        val name = raw.trim().lowercase()
        val at =
            when (name) {
                "end" -> android.text.TextUtils.TruncateAt.END
                "start" -> android.text.TextUtils.TruncateAt.START
                "middle" -> android.text.TextUtils.TruncateAt.MIDDLE
                "marquee" -> android.text.TextUtils.TruncateAt.MARQUEE
                else -> null
            }
        if (at != null) view.ellipsize = at
    }

    private fun applyAutoLink(
        view: TextView,
        v: String,
    ) {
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
