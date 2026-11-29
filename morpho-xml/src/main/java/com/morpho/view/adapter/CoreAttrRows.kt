package com.morpho.view.adapter

import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.widget.AbsSeekBar
import android.widget.CheckedTextView
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import com.morpho.core.render.Attr

/** Attr rows for plain framework views. */
@com.morpho.annot.MorphoInternalApi public object CoreAttrRows {
    public val rows: List<FamilyAttr<*, *>> =
        listOf(
        // Plain View attrs. Newer ones are guarded by API level (minSdk is 24).
        row<android.view.View, CharSequence>(Attr.V_TOOLTIP_TEXT, text, { if (android.os.Build.VERSION.SDK_INT >= 26) it.tooltipText else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.tooltipText = x }, { v -> if (android.os.Build.VERSION.SDK_INT >= 26) v.tooltipText = null }),
        row<android.view.View, Boolean>(Attr.V_CLIP_TO_OUTLINE, flag, { it.clipToOutline }, { v, x -> v.clipToOutline = x }),
        row<android.view.View, Float>(Attr.V_PIVOT_X, flt, { it.pivotX }, { v, x -> v.pivotX = x }),
        row<android.view.View, Float>(Attr.V_PIVOT_Y, flt, { it.pivotY }, { v, x -> v.pivotY = x }),
        row<android.view.View, Boolean>(Attr.V_SCREEN_READER_FOCUSABLE, flag, { if (android.os.Build.VERSION.SDK_INT >= 28) it.isScreenReaderFocusable else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.isScreenReaderFocusable = x }),
        row<android.view.View, Boolean>(Attr.V_ACCESSIBILITY_HEADING, flag, { if (android.os.Build.VERSION.SDK_INT >= 28) it.isAccessibilityHeading else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.isAccessibilityHeading = x }),
        row<android.view.View, Boolean>(Attr.V_KEYBOARD_NAV_CLUSTER, flag, { if (android.os.Build.VERSION.SDK_INT >= 26) it.isKeyboardNavigationCluster else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.isKeyboardNavigationCluster = x }),
        row<android.view.View, Boolean>(Attr.V_FOCUSED_BY_DEFAULT, flag, { if (android.os.Build.VERSION.SDK_INT >= 26) it.isFocusedByDefault else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.isFocusedByDefault = x }),
        row<android.view.View, Int>(Attr.V_FOREGROUND_GRAVITY, flags(mapOf("top" to 48, "bottom" to 80, "left" to 3, "right" to 5, "start" to 8388611, "end" to 8388613, "center" to 17, "centervertical" to 16, "centerhorizontal" to 1, "fillvertical" to 112, "fillhorizontal" to 7, "fill" to 119)), { it.foregroundGravity }, { v, x -> v.foregroundGravity = x }),
        row<android.view.View, ColorStateList>(Attr.V_FOREGROUND_TINT, csl, { it.foregroundTintList }, { v, x -> v.foregroundTintList = x }, { v -> v.foregroundTintList = null }),
        row<android.view.View, List<String>>(Attr.V_AUTOFILL_HINTS, entries, { if (android.os.Build.VERSION.SDK_INT >= 26) it.autofillHints?.toList() else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.setAutofillHints(*x.toTypedArray()) }, { v -> if (android.os.Build.VERSION.SDK_INT >= 26) v.setAutofillHints(*emptyArray<String>()) }),
        row<android.view.View, Int>(Attr.V_IMPORTANT_FOR_AUTOFILL, named(mapOf("auto" to 0, "yes" to 1, "no" to 2, "yesexcludedescendants" to 4, "noexcludedescendants" to 8)), { if (android.os.Build.VERSION.SDK_INT >= 26) it.importantForAutofill else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.importantForAutofill = x }),
        row<android.view.View, Int>(Attr.V_SCROLLBARS, flags(mapOf("none" to 0, "horizontal" to 1, "vertical" to 2)), { (if (it.isHorizontalScrollBarEnabled) 1 else 0) or (if (it.isVerticalScrollBarEnabled) 2 else 0) }, { v, x -> v.isHorizontalScrollBarEnabled = x and 1 != 0; v.isVerticalScrollBarEnabled = x and 2 != 0 }),
        row<android.view.View, Boolean>(Attr.V_FADE_SCROLLBARS, flag, { it.isScrollbarFadingEnabled }, { v, x -> v.isScrollbarFadingEnabled = x }),
        row<android.view.View, Int>(Attr.V_SCROLLBAR_SIZE, int, { it.scrollBarSize }, { v, x -> v.scrollBarSize = x }),
        row<android.view.View, Int>(Attr.V_SCROLLBAR_FADE_DELAY, int, { it.scrollBarDefaultDelayBeforeFade }, { v, x -> v.scrollBarDefaultDelayBeforeFade = x }),
        row<android.view.View, Int>(Attr.V_VERTICAL_SCROLLBAR_POSITION, named(mapOf("default" to 0, "left" to 1, "right" to 2)), { it.verticalScrollbarPosition }, { v, x -> v.verticalScrollbarPosition = x }),
        row<android.view.View, Boolean>(Attr.V_FORCE_DARK_ALLOWED, flag, { if (android.os.Build.VERSION.SDK_INT >= 29) it.isForceDarkAllowed else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 29) v.isForceDarkAllowed = x }),
        row<android.view.View, Int>(Attr.V_ACCESSIBILITY_LIVE_REGION, named(mapOf("none" to 0, "polite" to 1, "assertive" to 2)), { it.accessibilityLiveRegion }, { v, x -> v.accessibilityLiveRegion = x }),
        row<android.view.View, Boolean>(Attr.V_SCROLL_CONTAINER, flag, { it.isScrollContainer }, { v, x -> v.isScrollContainer = x }),
        row<android.view.View, Boolean>(Attr.V_DEFAULT_FOCUS_HIGHLIGHT, flag, { if (android.os.Build.VERSION.SDK_INT >= 26) it.defaultFocusHighlightEnabled else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.defaultFocusHighlightEnabled = x }),
        row<android.view.View, Int>(Attr.V_SCROLL_INDICATORS, flags(mapOf("none" to 0, "top" to 1, "bottom" to 2, "left" to 4, "right" to 8, "start" to 16, "end" to 32)), { if (android.os.Build.VERSION.SDK_INT >= 23) it.scrollIndicators else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 23) v.scrollIndicators = x }),
        row<android.view.View, Int>(Attr.V_FADING_EDGE_LENGTH, int, { it.verticalFadingEdgeLength }, { v, x -> v.setFadingEdgeLength(x) }),
        row<android.view.View, Int>(Attr.V_REQUIRES_FADING_EDGE, flags(mapOf("none" to 0, "horizontal" to 4096, "vertical" to 8192)), { (if (it.isHorizontalFadingEdgeEnabled) 4096 else 0) or (if (it.isVerticalFadingEdgeEnabled) 8192 else 0) }, { v, x -> v.isHorizontalFadingEdgeEnabled = (x and 4096) != 0; v.isVerticalFadingEdgeEnabled = (x and 8192) != 0 }),
        row<android.view.View, Boolean>(Attr.V_CONTEXT_CLICKABLE, flag, { if (android.os.Build.VERSION.SDK_INT >= 23) it.isContextClickable else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 23) v.isContextClickable = x }),
        row<android.view.View, Boolean>(Attr.V_SAVE_ENABLED, flag, { it.isSaveEnabled }, { v, x -> v.isSaveEnabled = x }),
        row<android.view.View, Boolean>(Attr.V_FILTER_TOUCHES_OBSCURED, flag, { it.filterTouchesWhenObscured }, { v, x -> v.filterTouchesWhenObscured = x }),
        row<android.view.View, Int>(Attr.V_IMPORTANT_FOR_CONTENT_CAPTURE, named(mapOf("auto" to 0, "yes" to 1, "no" to 2, "yesexcludedescendants" to 4, "noexcludedescendants" to 8)), { if (android.os.Build.VERSION.SDK_INT >= 29) it.importantForContentCapture else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 29) v.importantForContentCapture = x }),
        row<android.view.View, Boolean>(Attr.V_AUTO_HANDWRITING_ENABLED, flag, { if (android.os.Build.VERSION.SDK_INT >= 33) it.isAutoHandwritingEnabled else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 33) v.isAutoHandwritingEnabled = x }),
        row<android.view.View, CharSequence>(Attr.V_ACCESSIBILITY_PANE_TITLE, text, { if (android.os.Build.VERSION.SDK_INT >= 28) it.accessibilityPaneTitle else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.accessibilityPaneTitle = x }, { v -> if (android.os.Build.VERSION.SDK_INT >= 28) v.accessibilityPaneTitle = null }),
        row<android.view.View, CharSequence>(Attr.V_STATE_DESCRIPTION, text, { if (android.os.Build.VERSION.SDK_INT >= 30) it.stateDescription else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 30) v.stateDescription = x }, { v -> if (android.os.Build.VERSION.SDK_INT >= 30) v.stateDescription = null }),
        row<android.view.ViewGroup, Boolean>(Attr.VG_TOUCHSCREEN_BLOCKS_FOCUS, flag, { it.touchscreenBlocksFocus }, { v, x -> v.touchscreenBlocksFocus = x }),
        // Plain TextView text layout attrs.
        row<TextView, Int>(Attr.TV_BREAK_STRATEGY, named(mapOf("simple" to 0, "highquality" to 1, "balanced" to 2)), { it.breakStrategy }, { v, x -> v.breakStrategy = x }),
        row<TextView, Int>(Attr.TV_HYPHENATION_FREQUENCY, named(mapOf("none" to 0, "normal" to 1, "full" to 2)), { it.hyphenationFrequency }, { v, x -> v.hyphenationFrequency = x }),
        row<TextView, Boolean>(Attr.TV_LINKS_CLICKABLE, flag, { it.linksClickable }, { v, x -> v.linksClickable = x }),
        row<TextView, Boolean>(Attr.TV_FREEZES_TEXT, flag, { it.freezesText }, { v, x -> v.freezesText = x }),
        row<TextView, Boolean>(Attr.TV_INCLUDE_FONT_PADDING, flag, { it.includeFontPadding }, { v, x -> v.includeFontPadding = x }),
        row<TextView, Int>(Attr.TV_HIGHLIGHT_COLOR, color, { it.highlightColor }, { v, x -> v.highlightColor = x }),
        row<TextView, ColorStateList>(Attr.TV_LINK_TEXT_COLOR, csl, { it.linkTextColors }, { v, x -> v.setLinkTextColor(x) }),
        row<TextView, String>(Attr.TV_PRIVATE_IME_OPTIONS, { bp, id -> bp.string(id) }, { it.privateImeOptions }, { v, x -> v.privateImeOptions = x }, { v -> v.privateImeOptions = null }),
        row<TextView, Int>(Attr.TV_LINE_BREAK_STYLE, named(mapOf("none" to 0, "simple" to 1, "highquality" to 2, "balanced" to 3)), { if (android.os.Build.VERSION.SDK_INT >= 33) it.lineBreakStyle else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 33) v.lineBreakStyle = x }),
        row<TextView, Int>(Attr.TV_LINE_BREAK_WORD_STYLE, named(mapOf("none" to 0, "phrase" to 1)), { if (android.os.Build.VERSION.SDK_INT >= 33) it.lineBreakWordStyle else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 33) v.lineBreakWordStyle = x }),
        row<TextView, String>(Attr.TV_FONT_FEATURE_SETTINGS, { bp, id -> bp.string(id) }, { it.fontFeatureSettings }, { v, x -> v.fontFeatureSettings = x }, { v -> v.fontFeatureSettings = null }),
        row<TextView, String>(Attr.TV_FONT_VARIATION_SETTINGS, { bp, id -> bp.string(id) }, { if (android.os.Build.VERSION.SDK_INT >= 26) it.fontVariationSettings else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.fontVariationSettings = x }, { v -> if (android.os.Build.VERSION.SDK_INT >= 26) v.fontVariationSettings = null }),
        row<TextView, Boolean>(Attr.TV_FALLBACK_LINE_SPACING, flag, { if (android.os.Build.VERSION.SDK_INT >= 28) it.isFallbackLineSpacing else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.isFallbackLineSpacing = x }),
        row<android.widget.LinearLayout, Float>(Attr.S5_WEIGHT_SUM, flt, { it.weightSum }, { v, x -> v.weightSum = x }),
        row<android.widget.LinearLayout, Boolean>(Attr.S5_BASELINE_ALIGNED, flag, { it.isBaselineAligned }, { v, x -> v.isBaselineAligned = x }),
        row<android.widget.LinearLayout, Boolean>(Attr.S5_MEASURE_WITH_LARGEST_CHILD, flag, { it.isMeasureWithLargestChildEnabled }, { v, x -> v.isMeasureWithLargestChildEnabled = x }),
        row<android.widget.LinearLayout, Int>(Attr.S5_DIVIDER_PADDING, int, { it.dividerPadding }, { v, x -> v.dividerPadding = x }),
        row<android.widget.LinearLayout, Int>(Attr.S5_SHOW_DIVIDERS, flags(mapOf("none" to 0, "beginning" to 1, "middle" to 2, "end" to 4)), { it.showDividers }, { v, x -> v.showDividers = x }),
        row<android.widget.TextView, Int>(Attr.S5_AUTO_SIZE_TEXT_TYPE, named(mapOf("none" to 0, "uniform" to 1)), { if (android.os.Build.VERSION.SDK_INT >= 26) it.autoSizeTextType else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.setAutoSizeTextTypeWithDefaults(x) }),
        row<android.widget.TextView, Int>(Attr.S5_AUTO_SIZE_MIN_TEXT_SIZE, int, { if (android.os.Build.VERSION.SDK_INT >= 26) it.autoSizeMinTextSize else null }, { v, x -> autoSize(v, min = x) }),
        row<android.widget.TextView, Int>(Attr.S5_AUTO_SIZE_MAX_TEXT_SIZE, int, { if (android.os.Build.VERSION.SDK_INT >= 26) it.autoSizeMaxTextSize else null }, { v, x -> autoSize(v, max = x) }),
        row<android.widget.TextView, Int>(Attr.S5_AUTO_SIZE_STEP_GRANULARITY, int, { if (android.os.Build.VERSION.SDK_INT >= 26) it.autoSizeStepGranularity else null }, { v, x -> autoSize(v, step = x) }),
        row<android.widget.TextView, IntArray>(
            Attr.S9_AUTO_SIZE_PRESET_SIZES,
            presetSizes,
            { if (android.os.Build.VERSION.SDK_INT >= 26 && it.autoSizeTextType == TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM) it.autoSizeTextAvailableSizes else null },
            { v, x -> if (android.os.Build.VERSION.SDK_INT >= 26) v.setAutoSizeTextTypeUniformWithPresetSizes(x, android.util.TypedValue.COMPLEX_UNIT_PX) },
            { if (android.os.Build.VERSION.SDK_INT >= 26) it.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE) },
        ),
        row<android.widget.TextView, Int>(Attr.S5_FIRST_BASELINE_TO_TOP_HEIGHT, int, { if (android.os.Build.VERSION.SDK_INT >= 28) it.firstBaselineToTopHeight else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.firstBaselineToTopHeight = x }),
        row<android.widget.TextView, Int>(Attr.S5_LAST_BASELINE_TO_BOTTOM_HEIGHT, int, { if (android.os.Build.VERSION.SDK_INT >= 28) it.lastBaselineToBottomHeight else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 28) v.lastBaselineToBottomHeight = x }),
        row<android.widget.TextView, java.util.Locale>(Attr.S5_TEXT_LOCALE, locale, { it.textLocale }, { v, x -> v.textLocale = x }),
            row<android.view.ViewStub, String>(Attr.STUB_LAYOUT, { bp, id -> bp.string(id) }, { null }, { v, x ->
                com.morpho.core.render.MorphoResources
                    .idOf(v.context, x, "layout")
                    .takeIf {
                        it !=
                            0
                    }?.let { v.layoutResource = it }
            }, { it.layoutResource = 0 }),
            row<TextView, (TextView) -> Unit>(Attr.TEXT_APPEARANCE, textStyle, textSnapshot, { v, f -> f(v) }),
            row<CompoundButton, ColorStateList>(Attr.BUTTON_TINT, csl, {
                androidx.core.widget.CompoundButtonCompat
                    .getButtonTintList(it)
            }, { v, x ->
                androidx.core.widget.CompoundButtonCompat
                    .setButtonTintList(v, x)
            }),
            row<CompoundButton, PorterDuff.Mode>(Attr.BUTTON_TINT_MODE, tintMode, {
                (it as? androidx.core.widget.TintableCompoundButton)?.supportButtonTintMode
                    ?: androidx.core.widget.CompoundButtonCompat
                        .getButtonTintMode(it)
            }, { v, x ->
                androidx.core.widget.CompoundButtonCompat
                    .setButtonTintMode(v, x)
            }),
            row<ImageView, PorterDuff.Mode>(Attr.IMAGE_TINT_MODE, tintMode, { it.imageTintMode }, { v, x -> v.imageTintMode = x }),
            row<TextView, PorterDuff.Mode>(Attr.DRAWABLE_TINT_MODE, tintMode, { it.compoundDrawableTintMode }, { v, x ->
                v.compoundDrawableTintMode =
                    x
            }),
            row<AbsSeekBar, PorterDuff.Mode>(
                Attr.TICK_MARK_TINT_MODE,
                tintMode,
                { it.tickMarkTintMode },
                { v, x -> v.tickMarkTintMode = x },
            ),
            row<CheckedTextView, PorterDuff.Mode>(Attr.CHECK_MARK_TINT_MODE, tintMode, { it.checkMarkTintMode }, { v, x ->
                v.checkMarkTintMode =
                    x
            }),
            row<Spinner, CharSequence>(Attr.SPINNER_PROMPT, text, { it.prompt }, { v, x -> v.prompt = x }, { it.prompt = null }),
            row<Spinner, Int>(Attr.DROP_DOWN_WIDTH, int, { it.dropDownWidth }, { v, x -> v.dropDownWidth = x }),
            row<Spinner, Int>(Attr.DROP_DOWN_VERTICAL_OFFSET, int, { it.dropDownVerticalOffset }, { v, x -> v.dropDownVerticalOffset = x }),
            row<Spinner, Int>(
                Attr.DROP_DOWN_HORIZONTAL_OFFSET,
                int,
                { it.dropDownHorizontalOffset },
                { v, x -> v.dropDownHorizontalOffset = x },
            ),
            row<Spinner, List<String>>(Attr.SPINNER_ENTRIES, entries, { null }, { v, x ->
                v.adapter =
                    android.widget.ArrayAdapter(v.context, android.R.layout.simple_spinner_item, x).also {
                        it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
            }, {
                it.adapter =
                    null
            }),
        ).also { l -> l.filter { it.type == CompoundButton::class.java }.forEach { it.priority = 10 } }
}

/**
 * Uniform auto-sizing needs min, max and step in one call, and the three attrs arrive one by one. Each one is applied on top of the
 * current values, with the framework defaults (12sp, 112sp, 1px) for the ones not given yet, so the attr order does not matter.
 */
private fun autoSize(
    v: TextView,
    min: Int? = null,
    max: Int? = null,
    step: Int? = null,
) {
    if (android.os.Build.VERSION.SDK_INT < 26) return
    val sp = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f, v.resources.displayMetrics)
    val uniform = v.autoSizeTextType == TextView.AUTO_SIZE_TEXT_TYPE_UNIFORM
    val lo = min ?: if (uniform && v.autoSizeMinTextSize > 0) v.autoSizeMinTextSize else (12 * sp).toInt()
    val hi = max ?: if (uniform && v.autoSizeMaxTextSize > 0) v.autoSizeMaxTextSize else maxOf(lo, (112 * sp).toInt())
    val st = step ?: if (uniform && v.autoSizeStepGranularity > 0) v.autoSizeStepGranularity else 1
    v.setAutoSizeTextTypeUniformWithConfiguration(minOf(lo, hi), hi, st, android.util.TypedValue.COMPLEX_UNIT_PX)
}

/**
 * `autoSizePresetSizes` as an inline list ("12,14,18", in sp). Android takes this from an array resource, which a
 * layout document has no way to name, so the sizes are written in the value itself. Entries that are not positive
 * numbers are skipped; an empty result applies nothing.
 */
private val presetSizes: (com.morpho.core.parser.ViewBlueprint, Int) -> IntArray? = { bp, id ->
    val sp = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 1f, android.content.res.Resources.getSystem().displayMetrics)
    bp.string(id)
        ?.split(',')
        ?.mapNotNull { it.trim().toFloatOrNull()?.takeIf { f -> f.isFinite() && f > 0f } }
        ?.map { (it * sp).toInt().coerceAtLeast(1) }
        ?.distinct()
        ?.sorted()
        ?.takeIf { it.isNotEmpty() }
        ?.toIntArray()
}
