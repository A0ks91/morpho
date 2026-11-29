package com.morpho.view.adapter

import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.view.View
import android.widget.ImageView
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.Chip
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigation.NavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.progressindicator.BaseProgressIndicator
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Attr rows for Material views. */
@com.morpho.annot.MorphoInternalApi public object MaterialAttrRows {
    @com.morpho.annot.MorphoInternalApi public val gravityTopEnd: Map<String, Int> = mapOf("top" to 0, "topstart" to 0, "topend" to 1)

    @com.morpho.annot.MorphoInternalApi public val alignment: Map<String, Int> = mapOf("center" to 0, "end" to 1)

    @com.morpho.annot.MorphoInternalApi public val anchor: Map<String, Int> = mapOf("embed" to 0, "cradle" to 1, "none" to 2)

    @com.morpho.annot.MorphoInternalApi public val animationMode: Map<String, Int> = mapOf("scale" to 0, "slide" to 1, "fade" to 2)

    @com.morpho.annot.MorphoInternalApi public val behavior: Map<String, Int> =
        mapOf(
            "none" to 0,
            "outward" to 1,
            "inward" to 2,
            "escape" to 3,
        )

    @com.morpho.annot.MorphoInternalApi public val shapeStyle: (ViewBlueprint, Int) -> ((View) -> Unit)? = { bp, id ->
        bp.string(id)?.let { ref ->
            val overlay = id == Attr.SHAPE_APPEARANCE_OVERLAY
            val apply: (View) -> Unit = { v ->
                val sid = styleId(v.context, ref)
                if (sid != 0 && v is com.google.android.material.shape.Shapeable) {
                    v.shapeAppearanceModel =
                        com.google.android.material.shape.ShapeAppearanceModel
                            .builder(
                                v.context,
                                if (overlay) 0 else sid,
                                if (overlay) sid else 0,
                            ).build()
                }
            }
            apply
        }
    }

    @com.morpho.annot.MorphoInternalApi public val shapeSnapshot: (View) -> ((View) -> Unit)? = { v ->
        (v as? com.google.android.material.shape.Shapeable)?.shapeAppearanceModel?.let { m ->
            { t: View ->
                (t as? com.google.android.material.shape.Shapeable)?.shapeAppearanceModel =
                    m
            }
        }
    }

    /** NavigationView only reads itemShapeAppearance from XML; this builds the same item background (a shape drawable) itself. */
    @com.morpho.annot.MorphoInternalApi public val itemShape: (ViewBlueprint, Int) -> ((NavigationView) -> Unit)? = { bp, id ->
        bp.string(id)?.let { ref ->
            val apply: (NavigationView) -> Unit = { v ->
                val sid = styleId(v.context, ref)
                if (sid != 0) {
                    val model =
                        com.google.android.material.shape.ShapeAppearanceModel
                            .builder(v.context, sid, 0)
                            .build()
                    val d =
                        com.google.android.material.shape
                            .MaterialShapeDrawable(model)
                    d.fillColor = ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
                    v.itemBackground = android.graphics.drawable.InsetDrawable(d, 0)
                }
            }
            apply
        }
    }

    @com.morpho.annot.MorphoInternalApi public val itemShapeSnapshot: (NavigationView) -> ((NavigationView) -> Unit)? = { v ->
        val old = v.itemBackground
        { t: NavigationView -> t.itemBackground = old }
    }

    @com.morpho.annot.MorphoInternalApi public fun inset(
        id: Int,
        side: Int,
    ): FamilyAttr<NavigationBarView, Boolean> =
        row<NavigationBarView, Boolean>(id, flag, { false }, { v, x -> InsetPadding.set(v, side, x) })

    /** Rows for MaterialButtonGroup, which exists only from Material 1.13. Built on demand so an older Material skips them instead of failing the whole table. */
    public fun buttonGroupRows(): List<FamilyAttr<*, *>> =
        listOf(
        row<com.google.android.material.button.MaterialButtonGroup, String>(Attr.S7_OVERFLOW_BUTTON_ICON, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.overflowButtonIcon = it } }, snapshot = { it.overflowButtonIcon }, revert = { v, o -> v.overflowButtonIcon = o as android.graphics.drawable.Drawable? }),
        row<com.google.android.material.button.MaterialButtonGroup, Int>(Attr.S4_OVERFLOW_MODE, named(mapOf("none" to 0, "menu" to 1, "wrap" to 2)), { it.overflowMode }, { v, x -> v.overflowMode = x }),
            row<MaterialButtonGroup, Int>(Attr.GROUP_SPACING, int, { it.spacing }, { v, x -> v.spacing = x }),
        )

    public val rows: List<FamilyAttr<*, *>> =
        listOf(
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_PADDING_START, int, { null }, { v, x -> TabSizing.setStart(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_PADDING_TOP, int, { null }, { v, x -> TabSizing.setTop(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_PADDING_END, int, { null }, { v, x -> TabSizing.setEnd(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_PADDING_BOTTOM, int, { null }, { v, x -> TabSizing.setBottom(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_PADDING, int, { null }, { v, x -> TabSizing.setAll(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.tabs.TabLayout, Int>(Attr.S8_TAB_MIN_WIDTH, int, { null }, { v, x -> TabSizing.setMinWidth(v, x) }, clear = { TabSizing.clear(it) }),
        row<com.google.android.material.navigationrail.NavigationRailView, Int>(Attr.S8_ITEM_MIN_HEIGHT, int, { it.itemMinimumHeight }, { v, x -> v.itemMinimumHeight = x }),
        row<com.google.android.material.navigationrail.NavigationRailView, Int>(Attr.S8_COLLAPSED_ITEM_MIN_HEIGHT, int, { it.collapsedItemMinimumHeight }, { v, x -> v.collapsedItemMinimumHeight = x }),
        row<com.google.android.material.navigationrail.NavigationRailView, Int>(Attr.S8_EXPANDED_ITEM_MIN_HEIGHT, int, { it.expandedItemMinimumHeight }, { v, x -> v.expandedItemMinimumHeight = x }),
        row<com.google.android.material.bottomappbar.BottomAppBar, Float>(Attr.S8_FAB_CRADLE_VERTICAL_OFFSET, flt, { it.cradleVerticalOffset }, { v, x -> v.cradleVerticalOffset = x }),
        row<com.google.android.material.materialswitch.MaterialSwitch, String>(Attr.S7_THUMB_ICON, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.thumbIconDrawable = it } }, { v -> v.thumbIconDrawable = null }),
        row<com.google.android.material.materialswitch.MaterialSwitch, String>(Attr.S7_TRACK_DECORATION, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.trackDecorationDrawable = it } }, { v -> v.trackDecorationDrawable = null }),
        row<com.google.android.material.checkbox.MaterialCheckBox, String>(Attr.S7_BUTTON_ICON, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.buttonIconDrawable = it } }, { v -> v.buttonIconDrawable = null }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_ERROR_ICON_DRAWABLE, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.errorIconDrawable = it } }, snapshot = { it.errorIconDrawable }, revert = { v, o -> v.errorIconDrawable = o as android.graphics.drawable.Drawable? }),
        row<androidx.appcompat.widget.Toolbar, String>(Attr.S7_COLLAPSE_ICON, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.collapseIcon = it } }, snapshot = { it.collapseIcon }, revert = { v, o -> v.collapseIcon = o as android.graphics.drawable.Drawable? }),
        row<com.google.android.material.appbar.AppBarLayout, String>(Attr.S7_STATUS_BAR_FOREGROUND, ref, { null }, { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.statusBarForeground = it } }, { v -> v.statusBarForeground = null }),
        row<com.google.android.material.navigation.NavigationBarView, String>(Attr.S7_ITEM_TEXT_APPEARANCE_ACTIVE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.itemTextAppearanceActive = id } } }, snapshot = { it.itemTextAppearanceActive }, revert = { v, o -> v.itemTextAppearanceActive = o as Int }),
        row<com.google.android.material.navigation.NavigationBarView, String>(Attr.S7_ITEM_TEXT_APPEARANCE_INACTIVE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.itemTextAppearanceInactive = id } } }, snapshot = { it.itemTextAppearanceInactive }, revert = { v, o -> v.itemTextAppearanceInactive = o as Int }),
        row<com.google.android.material.navigation.NavigationBarView, String>(Attr.S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_ACTIVE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.horizontalItemTextAppearanceActive = id } } }, snapshot = { it.horizontalItemTextAppearanceActive }, revert = { v, o -> v.horizontalItemTextAppearanceActive = o as Int }),
        row<com.google.android.material.navigation.NavigationBarView, String>(Attr.S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_INACTIVE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.horizontalItemTextAppearanceInactive = id } } }, snapshot = { it.horizontalItemTextAppearanceInactive }, revert = { v, o -> v.horizontalItemTextAppearanceInactive = o as Int }),
        row<com.google.android.material.navigation.NavigationView, String>(Attr.S7_ITEM_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setItemTextAppearance(id) } } }, snapshot = { ThemeDefaults.navigationItem(it.context) }, revert = { v, o -> if (o is Int) v.setItemTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_PLACEHOLDER_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.placeholderTextAppearance = id } } }, snapshot = { it.placeholderTextAppearance }, revert = { v, o -> v.placeholderTextAppearance = o as Int }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_ERROR_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setErrorTextAppearance(id) } } }, snapshot = { ThemeDefaults.til(it.context, com.google.android.material.R.styleable.TextInputLayout_errorTextAppearance) }, revert = { v, o -> if (o is Int) v.setErrorTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_HELPER_TEXT_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setHelperTextTextAppearance(id) } } }, snapshot = { ThemeDefaults.til(it.context, com.google.android.material.R.styleable.TextInputLayout_helperTextTextAppearance) }, revert = { v, o -> if (o is Int) v.setHelperTextTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_HINT_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setHintTextAppearance(id) } } }, snapshot = { ThemeDefaults.til(it.context, com.google.android.material.R.styleable.TextInputLayout_hintTextAppearance) }, revert = { v, o -> if (o is Int) v.setHintTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_COUNTER_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setCounterTextAppearance(id) } } }, snapshot = { PrivateField.int(it, "counterTextAppearance") }, revert = { v, o -> if (o is Int) v.setCounterTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_COUNTER_OVERFLOW_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setCounterOverflowTextAppearance(id) } } }, snapshot = { PrivateField.int(it, "counterOverflowTextAppearance") }, revert = { v, o -> if (o is Int) v.setCounterOverflowTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_PREFIX_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setPrefixTextAppearance(id) } } }, snapshot = { ThemeDefaults.til(it.context, com.google.android.material.R.styleable.TextInputLayout_prefixTextAppearance) }, revert = { v, o -> if (o is Int) v.setPrefixTextAppearance(o) }),
        row<com.google.android.material.textfield.TextInputLayout, String>(Attr.S7_SUFFIX_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setSuffixTextAppearance(id) } } }, snapshot = { ThemeDefaults.til(it.context, com.google.android.material.R.styleable.TextInputLayout_suffixTextAppearance) }, revert = { v, o -> if (o is Int) v.setSuffixTextAppearance(o) }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, String>(Attr.S7_COLLAPSED_TITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setCollapsedTitleTextAppearance(id) } } }, snapshot = { ThemeDefaults.ctl(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_collapsedTitleTextAppearance) }, revert = { v, o -> if (o is Int) v.setCollapsedTitleTextAppearance(o) }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, String>(Attr.S7_EXPANDED_TITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setExpandedTitleTextAppearance(id) } } }, snapshot = { ThemeDefaults.ctl(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_expandedTitleTextAppearance) }, revert = { v, o -> if (o is Int) v.setExpandedTitleTextAppearance(o) }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, String>(Attr.S7_COLLAPSED_SUBTITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setCollapsedSubtitleTextAppearance(id) } } }, snapshot = { ThemeDefaults.ctl(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_collapsedSubtitleTextAppearance) }, revert = { v, o -> if (o is Int) v.setCollapsedSubtitleTextAppearance(o) }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, String>(Attr.S7_EXPANDED_SUBTITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setExpandedSubtitleTextAppearance(id) } } }, snapshot = { ThemeDefaults.ctl(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_expandedSubtitleTextAppearance) }, revert = { v, o -> if (o is Int) v.setExpandedSubtitleTextAppearance(o) }),
        row<androidx.appcompat.widget.Toolbar, String>(Attr.S7_TITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setTitleTextAppearance(v.context, id) } } }, snapshot = { PrivateField.int(it, "mTitleTextAppearance") }, revert = { v, o -> if (o is Int) v.setTitleTextAppearance(v.context, o) }),
        row<androidx.appcompat.widget.Toolbar, String>(Attr.S7_SUBTITLE_TEXT_APPEARANCE, ref, { null }, { v, x -> styleId(v.context, x).let { id -> if (id != 0) { v.setSubtitleTextAppearance(v.context, id) } } }, snapshot = { PrivateField.int(it, "mSubtitleTextAppearance") }, revert = { v, o -> if (o is Int) v.setSubtitleTextAppearance(v.context, o) }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_ITEM_HORIZONTAL_PADDING, int, { it.itemHorizontalPadding }, { v, x -> v.itemHorizontalPadding = x }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_ITEM_VERTICAL_PADDING, int, { it.itemVerticalPadding }, { v, x -> v.itemVerticalPadding = x }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_ITEM_ICON_PADDING, int, { it.itemIconPadding }, { v, x -> v.itemIconPadding = x }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_ITEM_MAX_LINES, int, { it.itemMaxLines }, { v, x -> v.itemMaxLines = x }),
        row<com.google.android.material.navigation.NavigationView, Boolean>(Attr.S6_TOP_INSET_SCRIM_ENABLED, flag, { it.isTopInsetScrimEnabled }, { v, x -> v.isTopInsetScrimEnabled = x }),
        row<com.google.android.material.navigation.NavigationView, Boolean>(Attr.S6_BOTTOM_INSET_SCRIM_ENABLED, flag, { it.isBottomInsetScrimEnabled }, { v, x -> v.isBottomInsetScrimEnabled = x }),
        row<com.google.android.material.navigation.NavigationView, Boolean>(Attr.S6_START_INSET_SCRIM_ENABLED, flag, { it.isStartInsetScrimEnabled }, { v, x -> v.isStartInsetScrimEnabled = x }),
        row<com.google.android.material.navigation.NavigationView, Boolean>(Attr.S6_END_INSET_SCRIM_ENABLED, flag, { it.isEndInsetScrimEnabled }, { v, x -> v.isEndInsetScrimEnabled = x }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_SUBHEADER_INSET_START, int, { it.subheaderInsetStart }, { v, x -> v.subheaderInsetStart = x }),
        row<com.google.android.material.navigation.NavigationView, Int>(Attr.S6_SUBHEADER_INSET_END, int, { it.subheaderInsetEnd }, { v, x -> v.subheaderInsetEnd = x }),
        row<com.google.android.material.progressindicator.LinearProgressIndicator, Int>(Attr.S4_TRACK_INNER_CORNER_RADIUS, int, { it.trackInnerCornerRadius }, { v, x -> v.trackInnerCornerRadius = x }),
        row<com.google.android.material.progressindicator.LinearProgressIndicator, Int>(Attr.S4_TRACK_STOP_INDICATOR_PADDING, int, { it.trackStopIndicatorPadding }, { v, x -> v.trackStopIndicatorPadding = x }),
        row<com.google.android.material.progressindicator.CircularProgressIndicator, Int>(Attr.S4_INDICATOR_INSET, int, { it.indicatorInset }, { v, x -> v.indicatorInset = x }),
        row<com.google.android.material.materialswitch.MaterialSwitch, Int>(Attr.S3_THUMB_ICON_SIZE, int, { it.thumbIconSize }, { v, x -> v.thumbIconSize = x }),
        row<com.google.android.material.materialswitch.MaterialSwitch, ColorStateList>(Attr.S3_THUMB_ICON_TINT, csl, { it.thumbIconTintList }, { v, x -> v.thumbIconTintList = x }),
        row<com.google.android.material.materialswitch.MaterialSwitch, ColorStateList>(Attr.S3_TRACK_DECORATION_TINT, csl, { it.trackDecorationTintList }, { v, x -> v.trackDecorationTintList = x }),
        row<com.google.android.material.checkbox.MaterialCheckBox, Boolean>(Attr.S3_ERROR_SHOWN, flag, { it.isErrorShown }, { v, x -> v.isErrorShown = x }),
        row<com.google.android.material.checkbox.MaterialCheckBox, CharSequence>(Attr.S3_ERROR_ACCESSIBILITY_LABEL, text, { it.errorAccessibilityLabel }, { v, x -> v.errorAccessibilityLabel = x }),
        row<com.google.android.material.checkbox.MaterialCheckBox, ColorStateList>(Attr.S3_BUTTON_ICON_TINT, csl, { it.buttonIconTintList }, { v, x -> v.buttonIconTintList = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_EXPANDED_TITLE_MARGIN_START, int, { it.expandedTitleMarginStart }, { v, x -> v.expandedTitleMarginStart = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_EXPANDED_TITLE_MARGIN_TOP, int, { it.expandedTitleMarginTop }, { v, x -> v.expandedTitleMarginTop = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_EXPANDED_TITLE_MARGIN_END, int, { it.expandedTitleMarginEnd }, { v, x -> v.expandedTitleMarginEnd = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_EXPANDED_TITLE_MARGIN_BOTTOM, int, { it.expandedTitleMarginBottom }, { v, x -> v.expandedTitleMarginBottom = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_EXPANDED_TITLE_SPACING, int, { it.expandedTitleSpacing }, { v, x -> v.expandedTitleSpacing = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_TITLE_MAX_LINES, int, { it.maxLines }, { v, x -> v.maxLines = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Boolean>(Attr.S3_EXTRA_MULTILINE_HEIGHT_ENABLED, flag, { it.isExtraMultilineHeightEnabled }, { v, x -> v.isExtraMultilineHeightEnabled = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Boolean>(Attr.S3_FORCE_APPLY_SYSTEM_WINDOW_INSET_TOP, flag, { it.isForceApplySystemWindowInsetTop }, { v, x -> v.isForceApplySystemWindowInsetTop = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_SCRIM_VISIBLE_HEIGHT_TRIGGER, int, { it.scrimVisibleHeightTrigger }, { v, x -> v.scrimVisibleHeightTrigger = x }),
        row<com.google.android.material.appbar.CollapsingToolbarLayout, Int>(Attr.S3_SCRIM_ANIMATION_DURATION, int, { it.scrimAnimationDuration.toInt() }, { v, x -> v.scrimAnimationDuration = x.toLong() }),
        row<com.google.android.material.textfield.TextInputLayout, Int>(Attr.S3_MIN_EMS, int, { it.minEms }, { v, x -> v.minEms = x }),
        row<com.google.android.material.textfield.TextInputLayout, Int>(Attr.S3_MAX_EMS, int, { it.maxEms }, { v, x -> v.maxEms = x }),
        row<com.google.android.material.textfield.TextInputLayout, Int>(Attr.S3_HINT_MAX_LINES, int, { it.hintMaxLines }, { v, x -> v.hintMaxLines = x }),
        row<com.google.android.material.textfield.TextInputLayout, Boolean>(Attr.S3_ERROR_ENABLED, flag, { it.isErrorEnabled }, { v, x -> v.isErrorEnabled = x }),
        row<com.google.android.material.textfield.TextInputLayout, Boolean>(Attr.S3_HELPER_TEXT_ENABLED, flag, { it.isHelperTextEnabled }, { v, x -> v.isHelperTextEnabled = x }),
        row<com.google.android.material.textfield.TextInputLayout, Int>(Attr.S3_START_ICON_MIN_SIZE, int, { it.startIconMinSize }, { v, x -> v.startIconMinSize = x }),
        row<com.google.android.material.textfield.TextInputLayout, Int>(Attr.S3_END_ICON_MIN_SIZE, int, { it.endIconMinSize }, { v, x -> v.endIconMinSize = x }),
        row<androidx.appcompat.widget.Toolbar, Int>(Attr.S3_TITLE_MARGIN_START, int, { it.titleMarginStart }, { v, x -> v.titleMarginStart = x }),
        row<androidx.appcompat.widget.Toolbar, Int>(Attr.S3_TITLE_MARGIN_TOP, int, { it.titleMarginTop }, { v, x -> v.titleMarginTop = x }),
        row<androidx.appcompat.widget.Toolbar, Int>(Attr.S3_TITLE_MARGIN_END, int, { it.titleMarginEnd }, { v, x -> v.titleMarginEnd = x }),
        row<androidx.appcompat.widget.Toolbar, Int>(Attr.S3_TITLE_MARGIN_BOTTOM, int, { it.titleMarginBottom }, { v, x -> v.titleMarginBottom = x }),
        row<androidx.appcompat.widget.Toolbar, CharSequence>(Attr.S3_LOGO_DESCRIPTION, text, { it.logoDescription }, { v, x -> v.logoDescription = x }),
        row<androidx.appcompat.widget.Toolbar, CharSequence>(Attr.S3_COLLAPSE_CONTENT_DESCRIPTION, text, { it.collapseContentDescription }, { v, x -> v.collapseContentDescription = x }),
        row<com.google.android.material.textfield.MaterialAutoCompleteTextView, Int>(Attr.S3_SIMPLE_ITEM_SELECTED_COLOR, int, { it.simpleItemSelectedColor }, { v, x -> v.simpleItemSelectedColor = x }),
        row<com.google.android.material.navigationrail.NavigationRailView, Boolean>(Attr.S2_SUBMENU_DIVIDERS_ENABLED, flag, { it.submenuDividersEnabled }, { v, x -> v.submenuDividersEnabled = x }),
        row<com.google.android.material.navigationrail.NavigationRailView, Int>(Attr.S2_ITEM_SPACING, int, { it.itemSpacing }, { v, x -> v.itemSpacing = x }),
        row<com.google.android.material.bottomappbar.BottomAppBar, Float>(Attr.S2_FAB_CRADLE_MARGIN, flt, { it.fabCradleMargin }, { v, x -> v.fabCradleMargin = x }),
        row<com.google.android.material.bottomappbar.BottomAppBar, Float>(Attr.S2_FAB_CRADLE_ROUNDED_CORNER_RADIUS, flt, { it.fabCradleRoundedCornerRadius }, { v, x -> v.fabCradleRoundedCornerRadius = x }),
        row<com.google.android.material.bottomappbar.BottomAppBar, Int>(Attr.S2_FAB_ALIGNMENT_MODE_END_MARGIN, int, { it.fabAlignmentModeEndMargin }, { v, x -> v.fabAlignmentModeEndMargin = x }),
        row<com.google.android.material.bottomappbar.BottomAppBar, Boolean>(Attr.S2_HIDE_ON_SCROLL, flag, { it.hideOnScroll }, { v, x -> v.hideOnScroll = x }),
        row<com.google.android.material.card.MaterialCardView, ColorStateList>(Attr.S2_CARD_FOREGROUND_COLOR, csl, { it.cardForegroundColor }, { v, x -> v.setCardForegroundColor(x) }),
        row<com.google.android.material.card.MaterialCardView, Int>(Attr.S2_CHECKED_ICON_SIZE, int, { it.checkedIconSize }, { v, x -> v.checkedIconSize = x }),
        row<com.google.android.material.card.MaterialCardView, Int>(Attr.S2_CHECKED_ICON_MARGIN, int, { it.checkedIconMargin }, { v, x -> v.checkedIconMargin = x }),
        row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.S2_ITEM_PADDING_TOP, int, { it.itemPaddingTop }, { v, x -> v.itemPaddingTop = x }),
        row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.S2_ITEM_PADDING_BOTTOM, int, { it.itemPaddingBottom }, { v, x -> v.itemPaddingBottom = x }),
        row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.S2_LABEL_MAX_LINES, int, { null }, { v, x -> v.setLabelMaxLines(x) }, snapshot = { (it.menuView as? com.google.android.material.navigation.NavigationBarMenuView)?.labelMaxLines }, revert = { v, o -> if (o is Int) v.setLabelMaxLines(o) }),
        row<com.google.android.material.navigation.NavigationBarView, Boolean>(Attr.S2_LABEL_FONT_SCALING_ENABLED, flag, { null }, { v, x -> v.setLabelFontScalingEnabled(x) }, snapshot = { it.scaleLabelTextWithFont }, revert = { v, o -> if (o is Boolean) v.setLabelFontScalingEnabled(o) }),
        row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.S2_ACTIVE_INDICATOR_LABEL_PADDING, int, { it.activeIndicatorLabelPadding }, { v, x -> v.activeIndicatorLabelPadding = x }),
        row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.S2_ICON_LABEL_HORIZONTAL_SPACING, int, { it.iconLabelHorizontalSpacing }, { v, x -> v.iconLabelHorizontalSpacing = x }),
        row<com.google.android.material.navigation.NavigationBarView, Boolean>(Attr.S9_MEASURE_BOTTOM_PADDING_FROM_LABEL_BASELINE, flag, { false }, { v, x -> (v.menuView as? com.google.android.material.navigation.NavigationBarMenuView)?.setMeasurePaddingFromLabelBaseline(x) }),
            row<NavigationRailView, Int>(Attr.S9_CONTENT_MARGIN_TOP, int, { RailContent.defaultMarginTop(it) }, { v, x -> RailContent.container(v)?.setPaddingTop(x) }),
            row<NavigationRailView, Boolean>(Attr.S9_SCROLLING_ENABLED, flag, { RailContent.defaultScrolling(it) }, { v, x -> RailContent.container(v)?.setScrollingEnabled(x) }),
            row<MaterialToolbar, Boolean>(Attr.TITLE_CENTERED, flag, { it.isTitleCentered }, { v, x -> v.isTitleCentered = x }),
            row<FloatingActionButton, Int>(Attr.FAB_MAX_IMAGE_SIZE, int, { null }, { v, x -> v.setMaxImageSize(x) }, snapshot = { PrivateField.int(it, "maxImageSize") }, revert = { v, o -> if (o is Int) v.setMaxImageSize(o) }),
            row<AppBarLayout, Boolean>(Attr.APPBAR_LIFT_ON_SCROLL, flag, { it.isLiftOnScroll }, { v, x -> v.isLiftOnScroll = x }),
            row<NavigationView, (NavigationView) -> Unit>(Attr.ITEM_SHAPE_APPEARANCE, itemShape, itemShapeSnapshot, { v, f -> f(v) }),
            row<com.google.android.material.slider.Slider, Boolean>(
                Attr.SW_CENTERED,
                flag,
                { it.isCentered },
                { v, x -> v.setCentered(x) },
            ),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_CONTINUOUS_MODE_TICK_COUNT, int, {
                it.continuousModeTickCount
            }, { v, x ->
                v.continuousModeTickCount =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_HALO_COLOR, csl, { it.haloTintList }, { v, x ->
                v.haloTintList =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_HALO_RADIUS, int, { it.haloRadius }, { v, x -> v.haloRadius = x }),
            row<com.google.android.material.slider.Slider, Float>(Attr.SW_THUMB_ELEVATION, flt, { it.thumbElevation }, { v, x ->
                v.thumbElevation =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(
                Attr.SW_THUMB_HEIGHT,
                int,
                { it.thumbHeight },
                { v, x -> v.thumbHeight = x },
            ),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_THUMB_WIDTH, int, { it.thumbWidth }, { v, x -> v.thumbWidth = x }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_THUMB_STROKE_COLOR, csl, {
                it.thumbStrokeColor
            }, { v, x ->
                v.thumbStrokeColor =
                    x
            }),
            row<com.google.android.material.slider.Slider, Float>(Attr.SW_THUMB_STROKE_WIDTH, flt, { it.thumbStrokeWidth }, { v, x ->
                v.thumbStrokeWidth =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_THUMB_TRACK_GAP_SIZE, int, { it.thumbTrackGapSize }, { v, x ->
                v.thumbTrackGapSize =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_TICK_COLOR, csl, {
                try {
                    it.tickTintList
                } catch (
                    e: IllegalStateException,
                ) {
                    it.tickInactiveTintList
                }
            }, { v, x ->
                v.tickTintList =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_TICK_COLOR_ACTIVE, csl, {
                it.tickActiveTintList
            }, { v, x ->
                v.tickActiveTintList =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_TICK_COLOR_INACTIVE, csl, {
                it.tickInactiveTintList
            }, { v, x ->
                v.tickInactiveTintList =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_TICK_RADIUS_ACTIVE, int, { it.tickActiveRadius }, { v, x ->
                v.tickActiveRadius =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_TICK_RADIUS_INACTIVE, int, { it.tickInactiveRadius }, { v, x ->
                v.tickInactiveRadius =
                    x
            }),
            row<com.google.android.material.slider.Slider, Boolean>(Attr.SW_TICK_VISIBLE, flag, {
                it.tickVisibilityMode != TICK_HIDDEN
            }, { v, x ->
                v.tickVisibilityMode = if (x) TICK_AUTO_LIMIT else TICK_HIDDEN
            }),
            row<com.google.android.material.slider.Slider, Int>(
                Attr.SW_TICK_VISIBILITY_MODE,
                named(
                    mapOf(
                        "autolimit" to TICK_AUTO_LIMIT,
                        "autohide" to TICK_AUTO_HIDE,
                        "hidden" to TICK_HIDDEN,
                    ),
                ),
                { it.tickVisibilityMode },
                { v, x -> v.tickVisibilityMode = x },
            ),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_TRACK_CORNER_SIZE, int, { it.trackCornerSize }, { v, x ->
                v.trackCornerSize =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_TRACK_INSIDE_CORNER_SIZE, int, {
                it.trackInsideCornerSize
            }, { v, x ->
                v.trackInsideCornerSize =
                    x
            }),
            row<com.google.android.material.slider.Slider, Int>(Attr.SW_TRACK_ICON_SIZE, int, { it.trackIconSize }, { v, x ->
                v.trackIconSize =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_TRACK_ICON_ACTIVE_COLOR, csl, {
                it.trackIconActiveColor
            }, { v, x ->
                v.trackIconActiveColor =
                    x
            }),
            row<com.google.android.material.slider.Slider, ColorStateList>(Attr.SW_TRACK_ICON_INACTIVE_COLOR, csl, {
                it.trackIconInactiveColor
            }, { v, x ->
                v.trackIconInactiveColor =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Boolean>(
                Attr.SW_CENTERED,
                flag,
                { it.isCentered },
                { v, x -> v.setCentered(x) },
            ),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_CONTINUOUS_MODE_TICK_COUNT, int, {
                it.continuousModeTickCount
            }, { v, x ->
                v.continuousModeTickCount =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_HALO_COLOR, csl, { it.haloTintList }, { v, x ->
                v.haloTintList =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(
                Attr.SW_HALO_RADIUS,
                int,
                { it.haloRadius },
                { v, x -> v.haloRadius = x },
            ),
            row<com.google.android.material.slider.RangeSlider, Float>(Attr.SW_THUMB_ELEVATION, flt, { it.thumbElevation }, { v, x ->
                v.thumbElevation =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(
                Attr.SW_THUMB_HEIGHT,
                int,
                { it.thumbHeight },
                { v, x -> v.thumbHeight = x },
            ),
            row<com.google.android.material.slider.RangeSlider, Int>(
                Attr.SW_THUMB_WIDTH,
                int,
                { it.thumbWidth },
                { v, x -> v.thumbWidth = x },
            ),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_THUMB_STROKE_COLOR, csl, {
                it.thumbStrokeColor
            }, { v, x ->
                v.thumbStrokeColor =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Float>(Attr.SW_THUMB_STROKE_WIDTH, flt, { it.thumbStrokeWidth }, { v, x ->
                v.thumbStrokeWidth =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_THUMB_TRACK_GAP_SIZE, int, { it.thumbTrackGapSize }, { v, x ->
                v.thumbTrackGapSize =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_TICK_COLOR, csl, {
                try {
                    it.tickTintList
                } catch (
                    e: IllegalStateException,
                ) {
                    it.tickInactiveTintList
                }
            }, { v, x ->
                v.tickTintList =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_TICK_COLOR_ACTIVE, csl, {
                it.tickActiveTintList
            }, { v, x ->
                v.tickActiveTintList =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_TICK_COLOR_INACTIVE, csl, {
                it.tickInactiveTintList
            }, { v, x ->
                v.tickInactiveTintList =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_TICK_RADIUS_ACTIVE, int, { it.tickActiveRadius }, { v, x ->
                v.tickActiveRadius =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_TICK_RADIUS_INACTIVE, int, { it.tickInactiveRadius }, { v, x ->
                v.tickInactiveRadius =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Boolean>(Attr.SW_TICK_VISIBLE, flag, {
                it.tickVisibilityMode != TICK_HIDDEN
            }, { v, x ->
                v.tickVisibilityMode = if (x) TICK_AUTO_LIMIT else TICK_HIDDEN
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(
                Attr.SW_TICK_VISIBILITY_MODE,
                named(
                    mapOf(
                        "autolimit" to TICK_AUTO_LIMIT,
                        "autohide" to TICK_AUTO_HIDE,
                        "hidden" to TICK_HIDDEN,
                    ),
                ),
                { it.tickVisibilityMode },
                { v, x -> v.tickVisibilityMode = x },
            ),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_TRACK_CORNER_SIZE, int, { it.trackCornerSize }, { v, x ->
                v.trackCornerSize =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_TRACK_INSIDE_CORNER_SIZE, int, {
                it.trackInsideCornerSize
            }, { v, x ->
                v.trackInsideCornerSize =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, Int>(Attr.SW_TRACK_ICON_SIZE, int, { it.trackIconSize }, { v, x ->
                v.trackIconSize =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_TRACK_ICON_ACTIVE_COLOR, csl, {
                it.trackIconActiveColor
            }, { v, x ->
                v.trackIconActiveColor =
                    x
            }),
            row<com.google.android.material.slider.RangeSlider, ColorStateList>(Attr.SW_TRACK_ICON_INACTIVE_COLOR, csl, {
                it.trackIconInactiveColor
            }, { v, x ->
                v.trackIconInactiveColor =
                    x
            }),
            row<com.google.android.material.chip.Chip, Float>(
                Attr.SW_CHIP_ICON_SIZE,
                flt,
                { it.chipIconSize },
                { v, x -> v.chipIconSize = x },
            ),
            row<com.google.android.material.chip.Chip, Boolean>(Attr.SW_CHIP_ICON_VISIBLE, flag, { it.isChipIconVisible }, { v, x ->
                v.isChipIconVisible =
                    x
            }),
            row<com.google.android.material.chip.Chip, Boolean>(Attr.SW_CLOSE_ICON_VISIBLE, flag, { it.isCloseIconVisible }, { v, x ->
                v.isCloseIconVisible =
                    x
            }),
            row<com.google.android.material.chip.Chip, ColorStateList>(Attr.SW_CLOSE_ICON_TINT, csl, { it.closeIconTint }, { v, x ->
                v.closeIconTint =
                    x
            }),
            row<com.google.android.material.chip.Chip, Boolean>(Attr.SW_CHECKED_ICON_ENABLED, flag, { it.isCheckedIconVisible }, { v, x ->
                v.isCheckedIconVisible =
                    x
            }),
            row<com.google.android.material.chip.Chip, Float>(Attr.SW_ICON_START_PADDING, flt, { it.iconStartPadding }, { v, x ->
                v.iconStartPadding =
                    x
            }),
            row<com.google.android.material.chip.Chip, Float>(Attr.SW_ICON_END_PADDING, flt, { it.iconEndPadding }, { v, x ->
                v.iconEndPadding =
                    x
            }),
            row<com.google.android.material.floatingactionbutton.FloatingActionButton, Boolean>(Attr.SW_USE_COMPAT_PADDING, flag, {
                it.useCompatPadding
            }, { v, x ->
                v.useCompatPadding =
                    x
            }),
            row<com.google.android.material.floatingactionbutton.FloatingActionButton, Int>(Attr.SW_FAB_CUSTOM_SIZE, int, {
                it.customSize
            }, { v, x ->
                v.customSize =
                    x
            }),
            row<com.google.android.material.button.MaterialButton, Int>(Attr.SW_ICON_PADDING, int, { it.iconPadding }, { v, x ->
                v.iconPadding =
                    x
            }),
            row<com.google.android.material.button.MaterialButton, Boolean>(Attr.SW_OPTICAL_CENTER_ENABLED, flag, {
                it.isOpticalCenterEnabled
            }, { v, x ->
                v.isOpticalCenterEnabled =
                    x
            }),
            row<com.google.android.material.button.MaterialButton, Boolean>(Attr.SW_TOGGLE_CHECKED_STATE_ON_CLICK, flag, {
                it.isToggleCheckedStateOnClick
            }, { v, x ->
                v.isToggleCheckedStateOnClick =
                    x
            }),
            row<com.google.android.material.tabs.TabLayout, ColorStateList>(Attr.SW_TAB_ICON_TINT, csl, { it.tabIconTint }, { v, x ->
                v.tabIconTint =
                    x
            }),
            row<com.google.android.material.tabs.TabLayout, Int>(
                Attr.SW_TAB_INDICATOR_ANIMATION_MODE,
                named(
                    mapOf(
                        "linear" to 0,
                        "elastic" to 1,
                        "fade" to 2,
                    ),
                ),
                { it.tabIndicatorAnimationMode },
                { v, x -> v.tabIndicatorAnimationMode = x },
            ),
            row<com.google.android.material.tabs.TabLayout, Int>(
                Attr.SW_TAB_INDICATOR_GRAVITY,
                named(
                    mapOf(
                        "bottom" to 0,
                        "center" to 1,
                        "top" to 2,
                        "stretch" to 3,
                    ),
                ),
                { it.tabIndicatorGravity },
                { v, x -> v.setSelectedTabIndicatorGravity(x) },
            ),
            inset(Attr.PADDING_TOP_SYSTEM_INSETS, InsetPadding.TOP),
            inset(Attr.PADDING_BOTTOM_SYSTEM_INSETS, InsetPadding.BOTTOM),
            inset(Attr.PADDING_START_SYSTEM_INSETS, InsetPadding.START),
            inset(Attr.PADDING_END_SYSTEM_INSETS, InsetPadding.END),
            row<View, (View) -> Unit>(Attr.SHAPE_APPEARANCE, shapeStyle, shapeSnapshot, { v, f -> f(v) }),
            row<View, (View) -> Unit>(Attr.SHAPE_APPEARANCE_OVERLAY, shapeStyle, shapeSnapshot, { v, f -> f(v) }),
            row<MaterialButton, Boolean>(Attr.FAMILY_CHECKABLE, flag, { it.isCheckable }, { v, x -> v.isCheckable = x }),
            row<MaterialButton, Int>(Attr.INSET_TOP, int, { it.insetTop }, { v, x -> v.insetTop = x }),
            row<MaterialButton, Int>(Attr.INSET_BOTTOM, int, { it.insetBottom }, { v, x -> v.insetBottom = x }),
            row<MaterialButton, Int>(Attr.INSET_LEFT, int, { it.insetLeft }, { v, x -> v.setInsetLeft(x) }),
            row<MaterialButton, Int>(Attr.INSET_RIGHT, int, { it.insetRight }, { v, x -> v.setInsetRight(x) }),
            row<MaterialButton, PorterDuff.Mode>(Attr.ICON_TINT_MODE, tintMode, { it.iconTintMode }, { v, x -> v.iconTintMode = x }),
            row<MaterialButton, PorterDuff.Mode>(Attr.BACKGROUND_TINT_MODE, tintMode, { it.backgroundTintMode }, { v, x ->
                v.backgroundTintMode =
                    x
            }),
            row<MaterialButton, Int>(
                Attr.SECONDARY_ICON_GRAVITY,
                named(
                    mapOf("start" to 1, "textstart" to 2, "end" to 3, "textend" to 4),
                ),
                {
                    it.secondaryIconGravity
                },
                { v, x ->
                    v.secondaryIconGravity =
                        x
                },
            ),
            row<MaterialButton, PorterDuff.Mode>(Attr.SECONDARY_ICON_TINT_MODE, tintMode, { it.secondaryIconTintMode }, { v, x ->
                v.secondaryIconTintMode =
                    x
            }),
            row<MaterialCardView, Boolean>(Attr.FAMILY_CHECKABLE, flag, { it.isCheckable }, { v, x -> v.isCheckable = x }),
            row<MaterialCardView, Int>(
                Attr.CHECKED_ICON_GRAVITY,
                named(
                    mapOf(
                        "topstart" to (android.view.Gravity.TOP or android.view.Gravity.START),
                        "topend" to (android.view.Gravity.TOP or android.view.Gravity.END),
                        "bottomstart" to (android.view.Gravity.BOTTOM or android.view.Gravity.START),
                        "bottomend" to (android.view.Gravity.BOTTOM or android.view.Gravity.END),
                    ),
                ),
                { it.checkedIconGravity },
                { v, x -> v.checkedIconGravity = x },
            ),
            row<MaterialCheckBox, Boolean>(Attr.USE_MATERIAL_THEME_COLORS, flag, { it.isUseMaterialThemeColors }, { v, x ->
                v.isUseMaterialThemeColors =
                    x
            }),
            row<MaterialCheckBox, Int>(Attr.CHECKED_STATE, named(mapOf("unchecked" to 0, "checked" to 1, "indeterminate" to 2)), {
                it.checkedState
            }, { v, x ->
                v.checkedState =
                    x
            }),
            row<MaterialCheckBox, PorterDuff.Mode>(Attr.BUTTON_ICON_TINT_MODE, tintMode, { it.buttonIconTintMode }, { v, x ->
                v.buttonIconTintMode =
                    x
            }),
            row<MaterialRadioButton, Boolean>(Attr.USE_MATERIAL_THEME_COLORS, flag, { it.isUseMaterialThemeColors }, { v, x ->
                v.isUseMaterialThemeColors =
                    x
            }),
            row<MaterialDivider, Int>(Attr.DIVIDER_INSET_START, int, { it.dividerInsetStart }, { v, x -> v.dividerInsetStart = x }),
            row<MaterialDivider, Int>(Attr.DIVIDER_INSET_END, int, { it.dividerInsetEnd }, { v, x -> v.dividerInsetEnd = x }),
            row<NavigationView, Int>(Attr.DIVIDER_INSET_START, int, { it.dividerInsetStart }, { v, x -> v.dividerInsetStart = x }),
            row<NavigationView, Int>(Attr.DIVIDER_INSET_END, int, { it.dividerInsetEnd }, { v, x -> v.dividerInsetEnd = x }),
            row<MaterialSwitch, PorterDuff.Mode>(Attr.THUMB_ICON_TINT_MODE, tintMode, { it.thumbIconTintMode }, { v, x ->
                v.thumbIconTintMode =
                    x
            }),
            row<MaterialSwitch, PorterDuff.Mode>(Attr.TRACK_DECORATION_TINT_MODE, tintMode, { it.trackDecorationTintMode }, { v, x ->
                v.trackDecorationTintMode =
                    x
            }),
            // The whole colour array is the value, so a pooled multi-colour indicator gets all its colours back.
            row<BaseProgressIndicator<*>, IntArray>(
                Attr.INDICATOR_COLOR,
                { bp, id -> color(bp, id)?.let { intArrayOf(it) } },
                { it.indicatorColor.clone() },
                { v, x -> v.setIndicatorColor(*x) },
            ),
            row<BaseProgressIndicator<*>, Int>(Attr.TRACK_COLOR, color, { it.trackColor }, { v, x -> v.trackColor = x }),
            row<BaseProgressIndicator<*>, Int>(Attr.SHOW_ANIMATION_BEHAVIOR, named(behavior), { it.showAnimationBehavior }, { v, x ->
                v.showAnimationBehavior =
                    x
            }),
            row<BaseProgressIndicator<*>, Int>(Attr.HIDE_ANIMATION_BEHAVIOR, named(behavior), { it.hideAnimationBehavior }, { v, x ->
                v.hideAnimationBehavior =
                    x
            }),
            row<CircularProgressIndicator, Int>(Attr.INDICATOR_SIZE, int, { it.indicatorSize }, { v, x -> v.indicatorSize = x }),
            row<CircularProgressIndicator, Int>(Attr.INDICATOR_DIRECTION, named(mapOf("clockwise" to 0, "counterclockwise" to 1)), {
                it.indicatorDirection
            }, { v, x ->
                v.indicatorDirection =
                    x
            }),
            row<LinearProgressIndicator, Int>(
                Attr.INDICATOR_DIRECTION,
                named(
                    mapOf(
                        "lefttoright" to 0,
                        "righttoleft" to 1,
                        "starttoend" to 2,
                        "endtostart" to 3,
                    ),
                ),
                { it.indicatorDirection },
                { v, x -> v.indicatorDirection = x },
            ),
            row<LinearProgressIndicator, Int>(Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x ->
                v.trackStopIndicatorSize =
                    x
            }),
            row<FloatingActionButton, PorterDuff.Mode>(Attr.BACKGROUND_TINT_MODE, tintMode, { it.backgroundTintMode }, { v, x ->
                v.backgroundTintMode =
                    x
            }),
            row<Slider, Int>(Attr.LABEL_BEHAVIOR, named(mapOf("floating" to 0, "withinbounds" to 1, "gone" to 2, "visible" to 3)), {
                it.labelBehavior
            }, { v, x ->
                v.labelBehavior =
                    x
            }),
            row<Slider, Int>(Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x -> v.trackStopIndicatorSize = x }),
            row<RangeSlider, Int>(Attr.LABEL_BEHAVIOR, named(mapOf("floating" to 0, "withinbounds" to 1, "gone" to 2, "visible" to 3)), {
                it.labelBehavior
            }, { v, x ->
                v.labelBehavior =
                    x
            }),
            row<RangeSlider, Int>(
                Attr.TRACK_STOP_INDICATOR_SIZE,
                int,
                { it.trackStopIndicatorSize },
                { v, x -> v.trackStopIndicatorSize = x },
            ),
            row<NavigationBarView, Int>(Attr.ITEM_ICON_SIZE, int, { it.itemIconSize }, { v, x -> v.itemIconSize = x }),
            row<NavigationBarView, Boolean>(
                Attr.ITEM_ACTIVE_BOLD,
                flag,
                // The default depends on the theme (Material 3 bars are bold when active), so read the real flag.
                { (it.menuView as? com.google.android.material.navigation.NavigationBarMenuView)?.let { m -> PrivateField.boolean(m, "itemTextAppearanceActiveBoldEnabled") } },
                { v, x -> v.setItemTextAppearanceActiveBoldEnabled(x) },
            ),
            row<NavigationBarView, Int>(Attr.ITEM_ICON_GRAVITY, named(mapOf("top" to 0, "start" to 1)), { it.itemIconGravity }, { v, x ->
                v.itemIconGravity =
                    x
            }),
            row<NavigationRailView, Int>(
                Attr.MENU_GRAVITY,
                named(
                    mapOf(
                        "top" to (android.view.Gravity.CENTER_HORIZONTAL or android.view.Gravity.TOP),
                        "center" to android.view.Gravity.CENTER,
                        "bottom" to (android.view.Gravity.CENTER_HORIZONTAL or android.view.Gravity.BOTTOM),
                    ),
                ),
                { it.menuGravity },
                { v, x ->
                    v.menuGravity =
                        x
                },
            ),
            row<NavigationRailView, Boolean>(Attr.RAIL_EXPANDED, flag, { it.isExpanded }, { v, x -> if (x) v.expand() else v.collapse() }),
            row<BottomAppBar, Int>(Attr.FAB_ALIGNMENT_MODE, named(alignment), { it.fabAlignmentMode }, { v, x -> v.fabAlignmentMode = x }),
            row<BottomAppBar, Int>(Attr.FAB_ANCHOR_MODE, named(anchor), { it.fabAnchorMode }, { v, x -> v.fabAnchorMode = x }),
            row<BottomAppBar, Int>(
                Attr.FAB_ANIMATION_MODE,
                named(animationMode),
                { it.fabAnimationMode },
                { v, x -> v.fabAnimationMode = x },
            ),
            row<BottomAppBar, Int>(Attr.MENU_ALIGNMENT_MODE, named(mapOf("auto" to 0, "start" to 1)), { it.menuAlignmentMode }, { v, x ->
                v.menuAlignmentMode =
                    x
            }),
            row<Chip, Boolean>(Attr.FAMILY_CHECKABLE, flag, { it.isCheckable }, { v, x -> v.isCheckable = x }),
            row<MaterialToolbar, Int>(Attr.NAVIGATION_ICON_TINT, color, {
                it.navigationIconTint
            }, { v, x -> v.setNavigationIconTint(x) }, { it.clearNavigationIconTint() }),
            row<MaterialToolbar, ImageView.ScaleType>(
                Attr.LOGO_SCALE_TYPE,
                scaleType,
                { it.logoScaleType },
                { v, x -> v.setLogoScaleType(x) },
            ),
            row<AppBarLayout, Boolean>(Attr.RAIL_EXPANDED, flag, { true }, { v, x -> v.setExpanded(x, false) }),
            row<CollapsingToolbarLayout, Boolean>(Attr.CTL_TITLE_ENABLED, flag, { it.isTitleEnabled }, { v, x -> v.isTitleEnabled = x }),
            row<CollapsingToolbarLayout, Int>(
                Attr.CTL_TITLE_COLLAPSE_MODE,
                int,
                { it.titleCollapseMode },
                { v, x -> v.titleCollapseMode = x },
            ),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_EXPANDED_TITLE_GRAVITY, int, { it.expandedTitleGravity }, { v, x ->
                v.expandedTitleGravity =
                    x
            }),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_COLLAPSED_TITLE_GRAVITY, int, { it.collapsedTitleGravity }, { v, x ->
                v.collapsedTitleGravity =
                    x
            }),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_EXPANDED_TITLE_TEXT_SIZE, int, { null }, { v, x -> v.expandedTitleTextSize = x.toFloat() }, snapshot = { it.expandedTitleTextSize }, revert = { v, o -> if (o is Float) v.expandedTitleTextSize = o }),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_COLLAPSED_TITLE_TEXT_SIZE, int, { null }, { v, x -> v.collapsedTitleTextSize = x.toFloat() }, snapshot = { it.collapsedTitleTextSize }, revert = { v, o -> if (o is Float) v.collapsedTitleTextSize = o }),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_CONTENT_SCRIM, color, { 0 }, { v, x -> v.setContentScrimColor(x) }, {
                it.contentScrim =
                    null
            }),
            row<CollapsingToolbarLayout, Int>(Attr.CTL_STATUS_BAR_SCRIM, color, { 0 }, { v, x -> v.setStatusBarScrimColor(x) }, {
                it.statusBarScrim =
                    null
            }),
            row<CollapsingToolbarLayout, ColorStateList>(
                Attr.CTL_EXPANDED_TITLE_COLOR,
                csl,
                { null },
                { v, x -> v.setExpandedTitleTextColor(x) },
                snapshot = { ThemeDefaults.ctlColor(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_expandedTitleTextColor, com.google.android.material.R.styleable.CollapsingToolbarLayout_expandedTitleTextAppearance) },
                revert = { v, o -> if (o is ColorStateList) v.setExpandedTitleTextColor(o) },
            ),
            row<CollapsingToolbarLayout, ColorStateList>(
                Attr.CTL_COLLAPSED_TITLE_COLOR,
                csl,
                { null },
                { v, x -> v.setCollapsedTitleTextColor(x) },
                snapshot = { ThemeDefaults.ctlColor(it.context, com.google.android.material.R.styleable.CollapsingToolbarLayout_collapsedTitleTextColor, com.google.android.material.R.styleable.CollapsingToolbarLayout_collapsedTitleTextAppearance) },
                revert = { v, o -> if (o is ColorStateList) v.setCollapsedTitleTextColor(o) },
            ),
            row<DelayedCircularProgress, Int>(Attr.SHOW_DELAY, int, { 0 }, { v, x -> v.delayer.showDelay = x }),
            row<DelayedCircularProgress, Int>(Attr.MIN_HIDE_DELAY, int, { 0 }, { v, x -> v.delayer.minHideDelay = x }),
            row<DelayedLinearProgress, Int>(Attr.SHOW_DELAY, int, { 0 }, { v, x -> v.delayer.showDelay = x }),
            row<DelayedLinearProgress, Int>(Attr.MIN_HIDE_DELAY, int, { 0 }, { v, x -> v.delayer.minHideDelay = x }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_BOX_STROKE_ERROR_COLOR, csl, {
                it.boxStrokeErrorColor
            }, { v, x -> v.setBoxStrokeErrorColor(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_HINT_TEXT_COLOR, csl, { it.hintTextColor }, { v, x -> v.setHintTextColor(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_ERROR_TEXT_COLOR, csl, {
                null
            }, { v, x -> v.setErrorTextColor(x) }, { it.setErrorTextColor(null) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_HELPER_TEXT_COLOR, csl, {
                null
            }, { v, x -> v.setHelperTextColor(x) }, { it.setHelperTextColor(null) }),
            row<TextInputLayout, CharSequence>(Attr.TIL_ERROR_CONTENT_DESC, text, {
                it.errorContentDescription
            }, { v, x -> v.setErrorContentDescription(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_ERROR_ICON_TINT, csl, {
                null
            }, { v, x -> v.setErrorIconTintList(x) }, { it.setErrorIconTintList(null) }),
            row<TextInputLayout, PorterDuff.Mode>(Attr.TIL_ERROR_ICON_TINT_MODE, tintMode, {
                null
            }, { v, x -> v.setErrorIconTintMode(x) }, { it.setErrorIconTintMode(PorterDuff.Mode.SRC_IN) }),
            row<TextInputLayout, ColorStateList>(
                Attr.TIL_COUNTER_TEXT_COLOR,
                csl,
                { it.counterTextColor },
                { v, x -> v.setCounterTextColor(x) },
            ),
            row<TextInputLayout, ColorStateList>(Attr.TIL_COUNTER_OVERFLOW_TEXT_COLOR, csl, {
                it.counterOverflowTextColor
            }, { v, x -> v.setCounterOverflowTextColor(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_PLACEHOLDER_TEXT_COLOR, csl, {
                it.placeholderTextColor
            }, { v, x -> v.setPlaceholderTextColor(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_CURSOR_COLOR, csl, { if (android.os.Build.VERSION.SDK_INT >= 29) it.cursorColor else null }, { v, x -> if (android.os.Build.VERSION.SDK_INT >= 29) v.setCursorColor(x) }),
            row<TextInputLayout, ColorStateList>(
                Attr.TIL_CURSOR_ERROR_COLOR,
                csl,
                { if (android.os.Build.VERSION.SDK_INT >= 29) it.cursorErrorColor else null },
                { v, x -> if (android.os.Build.VERSION.SDK_INT >= 29) v.setCursorErrorColor(x) },
            ),
            row<TextInputLayout, ColorStateList>(
                Attr.TIL_PREFIX_TEXT_COLOR,
                csl,
                { it.prefixTextColor },
                { v, x -> v.setPrefixTextColor(x) },
            ),
            row<TextInputLayout, ColorStateList>(
                Attr.TIL_SUFFIX_TEXT_COLOR,
                csl,
                { it.suffixTextColor },
                { v, x -> v.setSuffixTextColor(x) },
            ),
            row<TextInputLayout, Boolean>(
                Attr.TIL_EXPANDED_HINT_ENABLED,
                flag,
                { it.isExpandedHintEnabled },
                { v, x -> v.setExpandedHintEnabled(x) },
            ),
            row<TextInputLayout, Boolean>(
                Attr.TIL_START_ICON_CHECKABLE,
                flag,
                { it.isStartIconCheckable },
                { v, x -> v.setStartIconCheckable(x) },
            ),
            row<TextInputLayout, CharSequence>(Attr.TIL_START_ICON_DESC, text, {
                it.startIconContentDescription
            }, { v, x -> v.setStartIconContentDescription(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_START_ICON_TINT, csl, {
                null
            }, { v, x -> v.setStartIconTintList(x) }, { it.setStartIconTintList(null) }),
            row<TextInputLayout, PorterDuff.Mode>(Attr.TIL_START_ICON_TINT_MODE, tintMode, {
                null
            }, { v, x -> v.setStartIconTintMode(x) }, { it.setStartIconTintMode(PorterDuff.Mode.SRC_IN) }),
            row<TextInputLayout, ImageView.ScaleType>(Attr.TIL_START_ICON_SCALE_TYPE, scaleType, {
                it.startIconScaleType
            }, { v, x -> v.setStartIconScaleType(x) }),
            row<TextInputLayout, Boolean>(
                Attr.TIL_END_ICON_CHECKABLE,
                flag,
                { it.isEndIconCheckable },
                { v, x -> v.setEndIconCheckable(x) },
            ),
            row<TextInputLayout, CharSequence>(Attr.TIL_END_ICON_DESC, text, {
                it.endIconContentDescription
            }, { v, x -> v.setEndIconContentDescription(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_END_ICON_TINT, csl, {
                null
            }, { v, x -> v.setEndIconTintList(x) }, { it.setEndIconTintList(null) }),
            row<TextInputLayout, PorterDuff.Mode>(Attr.TIL_END_ICON_TINT_MODE, tintMode, {
                null
            }, { v, x -> v.setEndIconTintMode(x) }, { it.setEndIconTintMode(PorterDuff.Mode.SRC_IN) }),
            row<TextInputLayout, ImageView.ScaleType>(Attr.TIL_END_ICON_SCALE_TYPE, scaleType, {
                it.endIconScaleType
            }, { v, x -> v.setEndIconScaleType(x) }),
            row<TextInputLayout, ColorStateList>(Attr.TIL_PASSWORD_TOGGLE_TINT, csl, {
                null
            }, { v, x -> setPasswordToggleTint(v, x) }, { setPasswordToggleTint(it, null) }),
            row<TextInputLayout, PorterDuff.Mode>(Attr.TIL_PASSWORD_TOGGLE_TINT_MODE, tintMode, {
                null
            }, { v, x -> setPasswordToggleTintMode(v, x) }, { setPasswordToggleTintMode(it, PorterDuff.Mode.SRC_IN) }),
            row<AppBarLayout, ColorStateList>(Attr.LIFT_ON_SCROLL_COLOR, csl, {
                null
            }, { v, x -> v.setLiftOnScrollColor(x) }, { it.setLiftOnScrollColor(null) }),
            row<NavigationView, String>(Attr.NAV_HEADER_LAYOUT, { bp, id -> bp.string(id) }, { null }, { v, x ->
                com.morpho.core.render.MorphoResources
                    .idOf(v.context, x, "layout")
                    .takeIf {
                        it !=
                            0
                    }?.let { v.inflateHeaderView(it) }
            }, { v -> while (v.headerCount > 0) v.removeHeaderView(v.getHeaderView(0)) }),
            row<com.google.android.material.search.SearchBar, CharSequence>(Attr.TEXT, text, { it.text }, { v, x -> v.setText(x) }),
            row<com.google.android.material.search.SearchBar, CharSequence>(Attr.HINT, text, { it.hint }, { v, x -> v.setHint(x) }),
            row<com.google.android.material.search.SearchBar, Boolean>(Attr.SB_TEXT_CENTERED, flag, {
                it.textCentered
            }, { v, x -> v.setTextCentered(x) }),
            row<com.google.android.material.search.SearchBar, Boolean>(Attr.APPBAR_LIFT_ON_SCROLL, flag, {
                it.isLiftOnScroll
            }, { v, x -> v.setLiftOnScroll(x) }),
            row<com.google.android.material.search.SearchBar, Int>(Attr.STROKE_COLOR, color, {
                try {
                    it.strokeColor
                } catch (
                    e: NullPointerException,
                ) {
                    null
                }
            }, { v, x -> searchBarStroke(v, x) }, { searchBarStroke(it, 0) }),
            row<com.google.android.material.search.SearchBar, Int>(Attr.STROKE_WIDTH, int, {
                try {
                    it.strokeWidth.toInt()
                } catch (
                    e: NullPointerException,
                ) {
                    null
                }
            }, { v, x -> v.setStrokeWidth(x.toFloat()) }, { it.setStrokeWidth(0f) }),
            row<com.google.android.material.search.SearchBar, Int>(Attr.MAX_WIDTH, int, { it.maxWidth }, { v, x -> v.setMaxWidth(x) }),
            row<com.google.android.material.search.SearchBar, Boolean>(Attr.SB_DEFAULT_SCROLL_FLAGS, flag, {
                it.isDefaultScrollFlagsEnabled
            }, { v, x -> v.setDefaultScrollFlagsEnabled(x) }),
            row<com.google.android.material.search.SearchBar, Boolean>(Attr.SB_ONLOAD_FADE_IN, flag, {
                it.isOnLoadAnimationFadeInEnabled
            }, { v, x -> v.setOnLoadAnimationFadeInEnabled(x) }),
            row<com.google.android.material.search.SearchView, CharSequence>(
                Attr.TEXT,
                text,
                { it.text?.toString() },
                { v, x -> v.setText(x) },
            ),
            row<com.google.android.material.search.SearchView, CharSequence>(Attr.HINT, text, { it.hint }, { v, x -> v.setHint(x) }),
            row<com.google.android.material.search.SearchView, CharSequence>(Attr.SV_SEARCH_PREFIX, text, {
                it.searchPrefixText
            }, { v, x -> v.setSearchPrefixText(x) }),
            row<com.google.android.material.search.SearchView, Boolean>(Attr.SV_ANIMATED_NAV_ICON, flag, {
                it.isAnimatedNavigationIcon
            }, { v, x -> v.setAnimatedNavigationIcon(x) }),
            row<com.google.android.material.search.SearchView, Boolean>(Attr.SV_MENU_ITEMS_ANIMATED, flag, {
                it.isMenuItemsAnimated
            }, { v, x -> v.setMenuItemsAnimated(x) }),
            row<com.google.android.material.search.SearchView, Boolean>(Attr.SV_AUTO_SHOW_KEYBOARD, flag, {
                it.isAutoShowKeyboard
            }, { v, x -> v.setAutoShowKeyboard(x) }),
            row<com.google.android.material.search.SearchView, Boolean>(Attr.SV_USE_WINDOW_INSETS, flag, {
                it.isUseWindowInsetsController
            }, { v, x -> v.setUseWindowInsetsController(x) }),
            row<com.google.android.material.search.SearchView, Boolean>(Attr.SV_STATUS_BAR_SPACER, flag, {
                true
            }, { v, x -> v.setStatusBarSpacerEnabled(x) }),
            row<com.google.android.material.navigation.NavigationBarView, Int>(Attr.NAVBAR_ITEM_GRAVITY, { bp, id ->
                when (
                    bp
                        .string(id)
                        ?.trim()
                        ?.lowercase()
                        ?.replace("-", "_")
                ) {
                    "top_center" -> com.google.android.material.navigation.NavigationBarView.ITEM_GRAVITY_TOP_CENTER
                    "center" -> com.google.android.material.navigation.NavigationBarView.ITEM_GRAVITY_CENTER
                    "start_center" -> com.google.android.material.navigation.NavigationBarView.ITEM_GRAVITY_START_CENTER
                    else -> null
                }
            }, { it.itemGravity }, { v, x ->
                v.itemGravity =
                    x
            }),
            row<com.google.android.material.navigation.NavigationBarView, String>(Attr.NAVBAR_MENU, { bp, id ->
                bp.string(
                    id,
                )
            }, { null }, { v, x ->
                com.morpho.core.render.MorphoResources
                    .idOf(v.context, x, "menu")
                    .takeIf {
                        it !=
                            0
                    }?.let { v.inflateMenu(it) }
            }, { it.menu.clear() }),
        )
}

/** SearchBar.setStrokeColor reads the current stroke colour first and throws when the theme gave none, so fall back to its background shape. */
private fun searchBarStroke(
    v: com.google.android.material.search.SearchBar,
    color: Int,
) {
    try {
        v.setStrokeColor(color)
    } catch (e: NullPointerException) {
        // Private field fallback: a Material or R8 build without it skips the stroke instead of crashing the screen.
        try {
            val f = com.google.android.material.search.SearchBar::class.java.getDeclaredField("backgroundShape").apply { isAccessible = true }
            (f.get(v) as? com.google.android.material.shape.MaterialShapeDrawable)?.strokeColor =
                android.content.res.ColorStateList
                    .valueOf(color)
        } catch (e2: ReflectiveOperationException) {
            android.util.Log.w("Morpho", "SearchBar stroke colour skipped: no background shape field in this Material build", e2)
        }
    }
}

// Slider tick visibility modes (BaseSlider.TICK_VISIBILITY_AUTO_LIMIT = 0, TICK_VISIBILITY_HIDDEN = 2). The old boolean accessors are deprecated in favour of the mode.
private const val TICK_AUTO_LIMIT = com.google.android.material.slider.TickVisibilityMode.TICK_VISIBILITY_AUTO_LIMIT
private const val TICK_HIDDEN = com.google.android.material.slider.TickVisibilityMode.TICK_VISIBILITY_HIDDEN
private const val TICK_AUTO_HIDE = com.google.android.material.slider.TickVisibilityMode.TICK_VISIBILITY_AUTO_HIDE

// The password-toggle tint has no non-deprecated setter: setEndIconTintList tints whichever end icon is showing, not only the toggle.
// The deprecated pair stays, isolated here so the suppression covers two calls and nothing else.
@Suppress("DEPRECATION")
private fun setPasswordToggleTint(
    v: TextInputLayout,
    x: ColorStateList?,
) = v.setPasswordVisibilityToggleTintList(x)

@Suppress("DEPRECATION")
private fun setPasswordToggleTintMode(
    v: TextInputLayout,
    x: PorterDuff.Mode?,
) = v.setPasswordVisibilityToggleTintMode(x)
