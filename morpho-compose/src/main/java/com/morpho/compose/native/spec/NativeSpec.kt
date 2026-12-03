package com.morpho.compose.nativeui

import androidx.compose.runtime.Immutable
import com.morpho.core.parser.LayoutNode

/**
 * Platform-free description of what the native Compose renderer draws.
 * Kept separate from Compose so the mapping can be unit tested on the JVM.
 */
@Immutable
public sealed interface NativeSpec {
    public val paddingDp: Float

    /** Divider lines of a LinearLayout: [sides] holds beginning, middle and/or end. */
    @Immutable
    public data class LinearDividers(val argb: Int, val sides: Set<String>, val paddingDp: Float = 0f, val thicknessDp: Float = 1f, val drawable: String = "")

    @Immutable
    public data class Column(
        val children: List<NativeSpec>,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
        /** `android:layoutAnimation` as an `@anim` ref, resolved by the renderer; children animate in on first layout. */
        val layoutAnimationRef: String = "",
        /** `android:weightSum`; weights that do not reach it leave the rest of the space empty. 0 = sum of weights. */
        val weightSum: Float = 0f,
        /** `showDividers` with `divider` (a colour) and `dividerPadding`: lines drawn between, before or after the children. */
        val dividers: LinearDividers? = null,
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
        /** `android:measureWithLargestChild`: in a wrap_content column every weighted child is as tall as the tallest child. */
        val measureWithLargestChild: Boolean = false,
        /**
         * AppBarLayout `statusBarForeground` (a colour in Material): the colour drawn over the app bar's status-bar
         * area. Rendered as a colour band the height of the status bar across the bar's top; the band's height
         * follows the system bars, so its real size is device-side.
         */
        val statusBarForegroundArgb: Int? = null,
    ) : NativeSpec

    @Immutable
    public data class Row(
        val children: List<NativeSpec>,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
        /** `android:layoutAnimation` as an `@anim` ref, resolved by the renderer; children animate in on first layout. */
        val layoutAnimationRef: String = "",
        /** `android:weightSum`; weights that do not reach it leave the rest of the space empty. 0 = sum of weights. */
        val weightSum: Float = 0f,
        /** `showDividers` with `divider` (a colour) and `dividerPadding`: lines drawn between, before or after the children. */
        val dividers: LinearDividers? = null,
        /** `android:baselineAligned` (default true): text children line up on their first baseline unless the gravity pins them vertically. */
        val baselineAligned: Boolean = true,
        /** `android:measureWithLargestChild`: in a wrap_content row every weighted child is as wide as the widest child. */
        val measureWithLargestChild: Boolean = false,
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
        /**
         * AppBarLayout `statusBarForeground` (a colour in Material): the colour drawn over the app bar's status-bar
         * area. Rendered as a colour band the height of the status bar across the bar's top; the band's height
         * follows the system bars, so its real size is device-side.
         */
        val statusBarForegroundArgb: Int? = null,
        /**
         * `overflowMode` on a MaterialButtonGroup: `menu` moves the buttons that do not fit behind a trailing overflow
         * button and opens a menu of their labels; empty keeps a plain row.
         */
        val overflowMode: String = "",
    ) : NativeSpec
    @Immutable
    public data class Flex(
        val children: List<NativeSpec>,
        /** `flexDirection`: row (default), row_reverse, column, column_reverse. */
        val direction: String = "row",
        /** `flexWrap`: nowrap (default) or wrap; wrap_reverse stacks the lines from the far cross edge. */
        val wrap: String = "nowrap",
        /** `justifyContent`: flex_start (default), flex_end, center, space_between, space_around, space_evenly. */
        val justify: String = "flex_start",
        /** `alignItems`: flex_start, flex_end, center, stretch (default); baseline is drawn as flex_start. */
        val alignItems: String = "stretch",
        /** `alignContent`: stretch (default, drawn as flex_start), flex_start, flex_end, center, space_between, space_around, space_evenly. */
        val alignContent: String = "stretch",
        /** Per-child `layout_flexGrow` in child order (0 = none); `layout_flexShrink` per child in child order (-1 = unset, Android default 1): a child shrinks in proportion to its size when the line overflows. */
        val grows: List<Float> = emptyList(),
        val shrinks: List<Float> = emptyList(),
        /** Per-child `layout_flexBasisPercent` in child order (negative = unset): a fraction of the container on the main axis. */
        val basisPercents: List<Float> = emptyList(),
        /** Per-child `layout_order` in child order (0 = default); children draw in ascending order. */
        val orders: List<Int> = emptyList(),
        /** Per-child `layout_alignSelf` in child order; empty or "auto" follows [alignItems]. */
        val alignSelfs: List<String> = emptyList(),
        override val paddingDp: Float = 0f,
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
    ) : NativeSpec

    @Immutable
    public data class Box(
        val children: List<NativeSpec>,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
        /** A CoordinatorLayout: its scrolling children collapse a CollapsingToolbarLayout inside it. */
        val coordinator: Boolean = false,
        /**
         * CoordinatorLayout `statusBarBackground`: the colour drawn behind the status bar while the layout sits under
         * a translucent one (CoordinatorLayout.setStatusBarBackground; Morpho's view path maps it in
         * CoordinatorLayoutAdapter). Rendered as a colour band the height of the status bar across the layout's top;
         * the band's height follows the system bars, so its real size is device-side.
         */
        val statusBarBackgroundArgb: Int? = null,
        /** `android:layoutAnimation` as an `@anim` ref, resolved by the renderer; children animate in on first layout. */
        val layoutAnimationRef: String = "",
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
    ) : NativeSpec

    /**
     * A SwipeRefreshLayout: the stacked [children] can be pulled down to refresh; [action] fires when the pull crosses
     * the trigger distance. [refreshing] keeps the indicator up. [triggerDp] is `distanceToTrigger` in dp; -1 keeps
     * Compose's pull-to-refresh default threshold (80dp; the platform view's own default drag is longer).
     */
    @Immutable
    public data class Refresh(
        val children: List<NativeSpec>,
        val refreshing: Boolean = false,
        val triggerDp: Float = -1f,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `colorScheme`: the spinner colours, cycled one per revolution (1332ms, CircularProgressDrawable) while refreshing. */
        val colorScheme: List<String> = emptyList(),
        /** `progressBackgroundColor`: the spinner's disc colour. */
        val progressBackground: String = "",
    ) : NativeSpec

    /** A MaterialButtonToggleGroup: buttons in a row or column where a tap checks one (or toggles each). */
    @Immutable
    public data class ToggleGroup(
        val buttons: List<NativeSpec>,
        val vertical: Boolean = false,
        val singleSelection: Boolean = false,
        val selectionRequired: Boolean = false,
        val checked: Set<Int> = emptySet(),
        val spacingDp: Float = 0f,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
    ) : NativeSpec

    /** A DrawerLayout: [content] fills it, each [DrawerPane] slides in from its edge over a scrim. */
    @Immutable
    public data class Drawer(
        val content: List<NativeSpec>,
        val panes: List<DrawerPane>,
        val scrimArgb: Int? = null,
        /** unlocked, locked_closed or locked_open. */
        val lockMode: String = "unlocked",
        val elevationDp: Float = 0f,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    /** One drawer of a [NativeSpec.Drawer]: from the end edge when [end], [widthDp] 0 meaning the 280dp default. */
    @Immutable
    public data class DrawerPane(val spec: NativeSpec, val end: Boolean, val widthDp: Float = 0f)

    /** A CollapsingToolbarLayout drawn in its expanded state: its children plus the large title. */
    @Immutable
    public data class CollapsingToolbar(
        val children: List<NativeSpec>,
        /** `titleMaxLines` / `maxLines` of the expanded title (0 = unset, no cap). */
        val titleMaxLines: Int = 0,
        /** `extraMultilineHeightEnabled`: the bar grows by the title's extra lines when it wraps. */
        val extraMultilineHeight: Boolean = false,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
        val title: String = "",
        val titleEnabled: Boolean = true,
        val titleGravity: String = "bottom|start",
        val titleMarginDp: Insets4 = Insets4(),
        val titleSizeSp: Float = -1f,
        val titleAppearance: String = "",
        val titleColor: String = "",
        val titleSpacingDp: Float = 0f,
        val subtitle: String = "",
        val titleCollapsedGravity: String = "center_vertical|start",
        val titleCollapsedSizeSp: Float = -1f,
        val titleCollapsedAppearance: String = "",
        val titleCollapsedColor: String = "",
        val subtitleAppearance: String = "",
        val subtitleCollapsedAppearance: String = "",
        /** `contentScrim` colour, drawn over the bar with the collapse fraction as its alpha. */
        val contentScrim: String = "",
        /** `statusBarScrim` colour, drawn over the top status-bar strip the same way. */
        val statusBarScrim: String = "",
        /** `titleCollapseMode` / pin or parallax is `layout_collapseMode`; this is the collapse height floor, `collapsedItemMinHeight` is not used. */
        val minHeightDp: Float = 56f,
        /** `scrimVisibleHeightTrigger` in dp: the scrim shows once the visible bar height drops under it; -1 = Material's default (the smaller of twice the collapsed height or the full height). */
        val scrimTriggerDp: Float = -1f,
        /** `scrimAnimationDuration` in ms for the scrim fade; -1 = Material's 600ms. */
        val scrimDurationMs: Int = -1,
        /** `titleCollapseMode` fade: the expanded title fades out and the collapsed one fades in instead of the title scaling down. */
        val titleFade: Boolean = false,
        /** Per child: `layout_collapseMode` ("pin" or "parallax") with `layout_collapseParallaxMultiplier`; a missing entry is the plain mode. */
        val collapseModes: List<Pair<String, Float>> = emptyList(),
        /** The declared height in dp (0 = wrap content); kept here so the bar can shrink inside it as it collapses. */
        val heightDp: Float = 0f,
    ) : NativeSpec

    /** One cell of a [Table]: the first column it occupies and how many columns it spans. */
    @Immutable
    public data class TableCell(
        val spec: NativeSpec,
        val column: Int,
        val span: Int = 1,
    )

    /** TableLayout: each column is as wide as its widest cell, and a cell can span columns (`layout_span`, `layout_column`). */
    @Immutable
    public data class Table(
        val rows: List<List<TableCell>>,
        override val paddingDp: Float = 0f,
        /** `stretchColumns` and `shrinkColumns`: "0,2" or "*". */
        val stretch: String = "",
        val shrink: String = "",
        val layoutAnimationRef: String = "",
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
    ) : NativeSpec

    @Immutable
    public data class GridCell(
        val spec: NativeSpec,
        val row: Int,
        val column: Int,
        val rowSpan: Int = 1,
        val columnSpan: Int = 1,
        /** `layout_columnWeight` and `layout_rowWeight`: how the cell's columns or rows share spare room. */
        val columnWeight: Float = 0f,
        val rowWeight: Float = 0f,
        /** `layout_gravity` (e.g. "center", "fill_horizontal", "end|bottom"); empty means the cell fills its column and sits at the row's natural height. */
        val gravity: String = "",
    )

    /** GridLayout: children sit in rows and columns (auto placement, `layout_row`/`layout_column`, `layout_rowSpan`/`layout_columnSpan`). */
    @Immutable
    public data class Grid(
        val cells: List<GridCell>,
        override val paddingDp: Float = 0f,
        val layoutAnimationRef: String = "",
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
        /**
         * `android:gridAlignmentMode`: `alignMargins` (the framework default) lines each child's margin box up with its
         * cell; `alignBounds` lines the raw view bounds up instead, so a child whose margin is smaller than its row or
         * column group's largest margin is pushed in by the difference (GridLayout.getMargin returns the group's margin
         * in ALIGN_BOUNDS and the child's own in ALIGN_MARGINS).
         */
        val alignmentMode: String = "alignMargins",
    ) : NativeSpec

    @Immutable
    public data class AbsoluteChild(
        val spec: NativeSpec,
        val xDp: Float,
        val yDp: Float,
    )

    /** A ViewStub that has been made visible: it is replaced by the layout resource named by `stubLayout` (or `layout`). */
    @Immutable
    public data class Inflated(val layout: String, override val paddingDp: Float = 0f) : NativeSpec

    /** AbsoluteLayout: each child sits at its own `layout_x` and `layout_y`. */
    @Immutable
    public data class Absolute(
        val children: List<AbsoluteChild>,
        override val paddingDp: Float = 0f,
        val layoutAnimationRef: String = "",
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
    ) : NativeSpec

    /**
     * ViewFlipper and its relatives: one child is drawn at a time. [animation] is "" (cut), "fade" or "slide",
     * read from `inAnimation`/`outAnimation`. [autoFlipMs] above zero advances on that interval (`autoStart`).
     */
    @Immutable
    public data class Flipper(
        val children: List<NativeSpec>,
        val displayed: Int,
        val animation: String = "",
        val autoFlipMs: Long = 0L,
        override val paddingDp: Float = 0f,
        val gravity: String = "",
    ) : NativeSpec

    /** Resolved `android:scrollbars` state of a scroll container; drawn by render/Scrollbars.kt. */
    @Immutable
    public data class Scrollbars(
        /** `verticalScrollbarEnabled`, else the `vertical` bit of `android:scrollbars`; views default to enabled. */
        val verticalEnabled: Boolean = true,
        /** `horizontalScrollbarEnabled`, else the `horizontal` bit of `android:scrollbars`. */
        val horizontalEnabled: Boolean = true,
        /** `android:scrollbarFadeDuration`; the platform default is 250ms. */
        val fadeDurationMs: Int = 250,
        /** Delay before the thumb fades; the platform default (android:scrollbarDefaultDelayBeforeFade is unmapped). */
        val fadeDelayMs: Int = 300,
        /** `insideInset`/`outsideInset` scrollbarStyle reserves edge space; the overlay styles draw over the content. */
        val inset: Boolean = false,
        /** `overScrollMode="never"`: no glow or stretch at the scroll edges. */
        val overScrollNever: Boolean = false,
        /** `overScrollMode="always"`: overscroll engages even when the content fits. Unset and `ifContentScrolls` engage only when the container can scroll. */
        val overScrollAlways: Boolean = false,
    )

    @Immutable
    public data class Scroll(
        val child: NativeSpec,
        override val paddingDp: Float = 0f,
        val scrollbars: Scrollbars = Scrollbars(),
        /** `android:fillViewport`: the child is stretched to at least the viewport's size along the scroll axis. */
        val fillViewport: Boolean = false,
        /** `android:clipToPadding` (default true): false lets the padding scroll away with the content instead of holding it fixed at the edges. */
        val clipToPadding: Boolean = true,
        /** `onScrollChanged`: runs with `:0,<scrollY>` (px) each time the scroll position changes. */
        val scrollAction: String? = null,
        /** `nestedScrollingEnabled` false: this container's scrolls do not drive a surrounding CoordinatorLayout's collapse, hide or lift behaviours (the platform view stops dispatching nested scrolls). */
        val nestedScrollingEnabled: Boolean = true,
    ) : NativeSpec

    @Immutable
    public data class Text(
        val text: String,
        /** `textAppearance` style or theme attr (`@style/X`, `?attr/textAppearanceBodyLarge`); fills size, colour, style, family, caps and letter spacing the view itself did not set. */
        val textAppearance: String = "",
        val sizeSp: Float? = null,
        val colorArgb: Int? = null,
        override val paddingDp: Float = 0f,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val maxLines: Int = 0,
        val gravity: String = "",
        val allCaps: Boolean = false,
        val letterSpacing: Float = 0f,
        val ellipsize: Boolean = false,
        val minLines: Int = 0,
        /** `fontFamily`: sans-serif, serif, monospace or casual/cursive; anything else (a font resource) keeps the default. */
        val fontFamily: String = "",
        /** `lineSpacingExtra` (sp) and `lineSpacingMultiplier`; 0 means not set. */
        val lineSpacingExtraSp: Float = 0f,
        val lineSpacingMultiplier: Float = 0f,
        val shadowArgb: Int? = null,
        val shadowDx: Float = 0f,
        val shadowDy: Float = 0f,
        val shadowRadius: Float = 0f,
        /** `textAlignment` (center, viewStart, viewEnd, textStart, textEnd); empty or `gravity` follows `gravity`. */
        val textAlignment: String = "",
        /** `textDirection` (ltr, rtl, locale, firstStrong, anyRtl) and `textLocale` (a language tag); empty = the default. */
        val textDirection: String = "",
        val textLocale: String = "",
        /** `drawableStart`/`drawableLeft`, `drawableEnd`/`drawableRight`, `drawableTop`, `drawableBottom` (names as in [Image.drawableName]; empty = none) and `drawablePadding` in dp. */
        val drawableStart: String = "",
        val drawableEnd: String = "",
        val drawableTop: String = "",
        val drawableBottom: String = "",
        val drawablePaddingDp: Float = 0f,
        /** `drawableTint` (colour or reference) and `drawableTintMode` for the compound drawables. */
        val drawableTintArgb: Int? = null,
        val drawableTintRef: String? = null,
        val drawableTintMode: String? = null,
        /** `autoLink` flags: any of web, email, phone, map, all, joined by `|`; empty = none. Web, email, phone and map addresses become tappable links. */
        val autoLink: String = "",
        /** `lineHeight` (sp); 0 = not set. Wins over lineSpacingExtra and lineSpacingMultiplier. */
        val lineHeightSp: Float = 0f,
        /** `minEms` and `maxEms`: width limits in multiples of the text size; 0 = not set. */
        val minEms: Int = 0,
        val maxEms: Int = 0,
        /** `autoSizeTextType="uniform"` with `autoSizeMinTextSize`, `autoSizeMaxTextSize` and `autoSizeStepGranularity` (sp). */
        val autoSize: Boolean = false,
        val autoSizeMinSp: Float = 0f,
        val autoSizeMaxSp: Float = 0f,
        val autoSizeStepSp: Float = 0f,
        /** `justificationMode` inter_word. */
        val justify: Boolean = false,
        /** `textIsSelectable`. */
        val selectable: Boolean = false,
        /** `textScaleX`; 1 = normal. */
        val textScaleX: Float = 1f,
        /** `firstBaselineToTopHeight` and `lastBaselineToBottomHeight` (dp): the first/last baseline sits exactly that far from the view's top/bottom edge; 0 = not set. */
        val firstBaselineToTopHeightDp: Float = 0f,
        val lastBaselineToBottomHeightDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class Button(
        val text: String,
        val action: String? = null,
        val enabled: Boolean = true,
        override val paddingDp: Float = 0f,
        val containerArgb: Int? = null,
        val textArgb: Int? = null,
        /** `@color/x` or `?attr/x` forms, resolved with the Context when drawn (see ColorRefs). */
        val containerRef: String? = null,
        val textRef: String? = null,
        /** `icon` drawable name (as [Image.drawableName]), `iconTint` (hex or ref), `iconGravity` (start, end, top, textStart, textEnd, textTop), `iconPadding`, `iconSize` (dp). */
        val icon: String = "",
        val iconTint: String? = null,
        val iconGravity: String = "start",
        val iconPaddingDp: Float = 0f,
        /** `insetLeft/Top/Right/Bottom` in dp (-1 = not set, the Material default 6dp top and bottom applies only when any is set): the drawn button shrinks by these on each side. */
        val insetLeftDp: Float = -1f,
        val insetTopDp: Float = -1f,
        val insetRightDp: Float = -1f,
        val insetBottomDp: Float = -1f,
        val iconSizeDp: Float = 0f,
        /** `iconTintMode` / `buttonIconTintMode` (src_in, src_atop, multiply, screen, add, src_over); empty = src_in like Android. */
        val iconTintMode: String = "",
        /** `secondaryIcon` (Material 1.14): a second icon beside the label, placed by `secondaryIconGravity` (default end), tinted by `secondaryIconTint` and `secondaryIconTintMode`. */
        val secondaryIcon: String = "",
        val secondaryIconGravity: String = "end",
        val secondaryIconTint: String? = null,
        val secondaryIconTintMode: String = "",
        /** `opticalCenterEnabled`: inside a horizontal toggle group the content shifts by 0.11 x the button's left-right corner-size difference (vendor formula), so an asymmetric shape still reads centered. Outside a group it does nothing, like Material. */
        val opticalCenter: Boolean = false,
        /** The shift the group computed for [opticalCenter], in dp (positive moves the content toward the end edge). */
        val opticalCenterShiftDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class TextField(
        val text: String,
        val hint: String? = null,
        val action: String? = null,
        val editorAction: String? = null,
        override val paddingDp: Float = 0f,
        val enabled: Boolean = true,
        val password: Boolean = false,
        val singleLine: Boolean = false,
        val maxLines: Int = 0,
        val helper: String? = null,
        val error: String? = null,
        val prefix: String? = null,
        val suffix: String? = null,
        val search: Boolean = false,
        /** SearchView `iconifiedByDefault` / `iconified`: collapsed to the search icon until it is tapped (null = unset, always expanded). */
        val iconified: Boolean? = null,
        /** SearchView `submitButtonEnabled`: a go button shows beside the clear button while there is a query. */
        val submitButton: Boolean = false,
        /** SearchView `onQueryTextSubmit` action; the go button fires "action:query". */
        val submitAction: String? = null,
        /** `textCentered` (SearchBar): the query text is centred in the field. */
        val textCentered: Boolean = false,
        /** `autoShowKeyboard` (SearchView): the field takes focus when it first shows, so the keyboard opens. */
        val autoShowKeyboard: Boolean = false,
        /**
         * SearchBar `onLoadAnimationFadeInEnabled` (default true), parsed and kept for fidelity. In Material it only
         * toggles the optional centre view's fade-in inside the on-load animation, and that animation runs only when
         * the app calls startOnLoadAnimation() itself (SearchBarAnimationHelper); a SearchBar without a centre view
         * is unaffected. Morpho search bars have no centre view and no on-load animation trigger, so there is nothing
         * for the flag to animate.
         */
        val loadFadeInEnabled: Boolean = true,
        /**
         * SearchView `animatedNavigationIcon` (styleable `animateNavigationIcon`; setAnimatedNavigationIcon), parsed
         * and kept for fidelity. Material only animates the navigation icon of its full-screen search overlay while
         * it opens and closes. Morpho maps SearchView to an inline field with no overlay and no navigation icon.
         */
        val animatedNavigationIcon: Boolean = true,
        /**
         * SearchView `menuItemsAnimated` (styleable `animateMenuItems`; setMenuItemsAnimated), parsed and kept for
         * fidelity. Material only animates the overlay toolbar's menu items on open and close; Morpho has no overlay
         * and no menu to animate.
         */
        val menuItemsAnimated: Boolean = true,
        /**
         * SearchView `statusBarSpacerEnabled` (setStatusBarSpacerEnabled), parsed and kept for fidelity. Material
         * adds a spacer of status-bar inset height at the top of the overlay (enabled when the inset is above 0, with
         * this setter as an override). Morpho has no overlay, and the inset itself is known only on a device.
         */
        val statusBarSpacerEnabled: Boolean = true,
        /**
         * SearchView `useWindowInsetsController` (hidden, RestrictTo LIBRARY_GROUP), parsed and kept for fidelity.
         * Material uses it to choose WindowInsetsController over the legacy InputMethodManager path when showing
         * or hiding the keyboard. Keyboard handling is device-side and not observable here.
         */
        val useWindowInsetsController: Boolean = true,
        /**
         * SearchBar `defaultScrollFlagsEnabled` (default true) on a direct AppBarLayout child: the vendor sets the
         * bar's AppBarLayout.LayoutParams scroll flags to scroll|enterAlways|snap|snapMargins when none were set
         * (SearchBar.setOrClearDefaultScrollFlags), so the bar slides out of the top of a CoordinatorLayout as its
         * content scrolls forward, re-enters at once on a reverse scroll, and settles to fully shown or hidden when
         * the scroll ends. False keeps the bar pinned.
         */
        val scrollOut: Boolean = false,
        val passwordToggle: Boolean = false,
        /** Keyboard kind from `inputType`: "number", "decimal", "phone", "email", "uri", "password", "numberPassword" or empty for text. */
        val keyboard: String = "",
        /** Keyboard action key from `imeOptions`: "done", "next", "search", "send", "go", "previous", "none" or empty for the default. */
        val imeAction: String = "",
        /** `editable="false"`: the text can be selected and copied but not changed. */
        val readOnly: Boolean = false,
        /** AutoCompleteTextView suggestions (`simpleItems` or `entries`, comma separated); empty means a plain field. */
        val suggestions: List<String> = emptyList(),
        /** `completionThreshold`: characters typed before the suggestions show (Android's default is 2). */
        val completionThreshold: Int = 2,
        /** `completionHint`: a hint row at the bottom of the suggestion popup. */
        val completionHint: String = "",
        /** `dropDownHorizontalOffset` / `dropDownVerticalOffset` in dp; shift the suggestion popup from the field. */
        val dropDownHorizontalOffsetDp: Float = 0f,
        val dropDownVerticalOffsetDp: Float = 0f,
        /** MultiAutoCompleteTextView: suggestions complete the text after the last comma. */
        val multiToken: Boolean = false,
        /** True for AutoComplete types; [suggestionsId] (the node id) selects a runtime provider from LocalMorphoSuggestions. */
        val autoComplete: Boolean = false,
        val suggestionsId: String = "",
        /** Longest text the field accepts (`maxLength`); 0 means no limit. */
        val maxLength: Int = 0,
        /** `textColor` and `textColorHint` (the hint is the field's label here); null keeps the theme color. */
        val textArgb: Int? = null,
        val hintArgb: Int? = null,
        /** `boxBackgroundMode`: "outline" (default), "filled" or "none" (drawn as outline without a container colour). */
        val boxMode: String = "outline",
        /** `boxCornerRadiusTopStart`, `TopEnd`, `BottomEnd`, `BottomStart` in dp; empty = Material default. */
        val boxCornersDp: List<Float> = emptyList(),
        /** `counterEnabled` with `counterMaxLength` shows "n / max" under the field. */
        val counterMax: Int = 0,
        /** `placeholderText`. */
        val placeholder: String? = null,
        /** `startIconDrawable` and `endIconDrawable` names; `endIconMode` clear_text turns the end icon into a clear button. */
        val startIcon: String = "",
        val endIcon: String = "",
        /** `startIconContentDescription`, `startIconMinSize`, `startIconScaleType` and the end versions; keys "start" and "end". */
        val iconDescriptions: Map<String, String> = emptyMap(),
        /** `startIconCheckable` / `endIconCheckable`: sides ("start", "end") whose icon toggles a checked state on tap (CheckableImageButton). */
        val iconCheckable: Set<String> = emptySet(),
        val iconMinSizeDp: Map<String, Float> = emptyMap(),
        val iconScaleTypes: Map<String, String> = emptyMap(),
        val errorIcon: String = "",
        val errorIconDescription: String = "",
        val errorLabel: String = "",
        val clearText: Boolean = false,
        /** Box and text colours by role (`#hex`, `@color/x`, `?attr/x`): container, stroke, errorStroke, cursor, counter, errorText, helperText, prefix, suffix, placeholder, icon. */
        val tints: Map<String, String> = emptyMap(),
        /** Per-part `*TextAppearance` styles by role: hint, helper, error, counter, prefix, suffix, placeholder. */
        val appearances: Map<String, String> = emptyMap(),
        /** `boxStrokeWidth` (unfocused) and `boxStrokeWidthFocused` in dp for the outlined box; 0 keeps Material's 1dp and 2dp. */
        val strokeWidthDp: Float = 0f,
        val strokeWidthFocusedDp: Float = 0f,
        /** `hintMaxLines`: most lines the floating hint may take; 0 = no limit. */
        val hintMaxLines: Int = 0,
        /** `hintAnimationEnabled`; false switches the hint between its inside and floating positions instantly (a hand-drawn caption on the outline box; the filled box keeps the Compose label). */
        val hintAnimation: Boolean = true,
        /** `expandedHintEnabled`; false keeps the hint floating above the text even while the field is empty and unfocused (outlined boxes). */
        val expandedHint: Boolean = true,
        /** `startIconTintMode`, `endIconTintMode`, `errorIconTintMode`, `passwordToggleTintMode` by icon role; empty = src_in. */
        val tintModes: Map<String, String> = emptyMap(),
    ) : NativeSpec

    @Immutable
    public data class RadioGroup(
        val options: List<RadioButton>,
        val checked: Int = -1,
        val vertical: Boolean = true,
        val action: String? = null,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class ChipGroup(
        val labels: List<String>,
        /** The child chips with their own attrs (colours, icons, corner radius, ...); each is drawn as a real chip. */
        val chips: List<Chip> = labels.map { Chip(it, checkable = true) },
        val checked: Set<Int> = emptySet(),
        val singleSelection: Boolean = false,
        /** `selectionRequired`: the last checked chip cannot be unchecked. Without it a tap on the checked chip in a single selection group clears it (action `:-1`). */
        val selectionRequired: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `chipSpacingHorizontal` / `chipSpacingVertical` (`chipSpacing` sets both) in dp; -1 = 8dp. */
        val spacingXDp: Float = -1f,
        val spacingYDp: Float = -1f,
        /** `singleLine`: one scrollable row instead of wrapping. */
        val singleLine: Boolean = false,
    ) : NativeSpec

    @Immutable
    public data class Tabs(
        val tabs: List<String>,
        val selected: Int = 0,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val scrollable: Boolean = false,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        /** `tabIndicatorHeight` (dp, 0 = default), `tabIndicatorFullWidth` (indicator spans the tab), `tabMinWidth` (dp), `tabPadding*` (dp per side). */
        val indicatorHeightDp: Float = 0f,
        val indicatorFullWidth: Boolean = false,
        val tabMinWidthDp: Float = 0f,
        val tabPadding: Insets = Insets(),
        /** `tabGravity`: "center" packs the tabs in the middle instead of sharing the width. */
        val tabGravity: String = "",
        /** `tabIndicatorGravity`: "top" or "stretch" (bottom when unset). */
        val indicatorGravity: String = "",
        /** `tabMultiSelect`: taps toggle tabs instead of choosing one. */
        val multiSelect: Boolean = false,
        /** Tab icons from TabItem `android:icon` ("" for none), aligned with [tabs]. */
        val icons: List<String> = emptyList(),
        /** `tabInlineLabel`: the icon sits beside the label instead of above it. */
        val inlineLabel: Boolean = false,
        /** `tabIconPadding` (dp; 0 = Material's default 8dp). */
        val iconPaddingDp: Float = 0f,
        /** `tabIndicatorAnimationDuration` (ms; -1 = the row's own default). */
        val indicatorAnimDurationMs: Int = -1,
        /** `tabIndicatorAnimationMode`: "linear" or "elastic" (unset = Material's default easing). */
        val indicatorAnimMode: String = "",
        /** `tabUnboundedRipple`: the ripple fills the whole row instead of the tab's bounds. */
        val unboundedRipple: Boolean = false,
        /** `viewPager`: android:id of a ViewPager/ViewPager2 in the same layout; selection syncs both ways. */
        val viewPager: String = "",
        /** `tabsSmoothScroll` (default true): a tab tap animates the linked pager instead of jumping. */
        val smoothScroll: Boolean = true,
        /** `tabsAutoRefresh`: with a linked [viewPager], the tab list follows the pager's live page count. */
        val autoRefresh: Boolean = false,
    ) : NativeSpec

    @Immutable
    public data class Divider(
        val thicknessDp: Float = 1f,
        val colorArgb: Int? = null,
        /** `dividerInsetStart` and `dividerInsetEnd`: the line stops short of the edges by these. */
        val insetStartDp: Float = 0f,
        val insetEndDp: Float = 0f,
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    @Immutable
    public data class CheckBox(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val enabled: Boolean = true,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        /** MaterialCheckBox `errorShown`: draw the box in the theme error colour (a plain buttonTint wins, like a uniform ColorStateList). */
        val errorShown: Boolean = false,
        /** MaterialCheckBox `errorAccessibilityLabel`: announced while the error is shown. */
        val errorLabel: String = "",
        /** `buttonTintMode`; empty = src_in. Composited over the default box colour. */
        val buttonTintMode: String = "",
        /** MaterialCheckBox `buttonIcon`: a `@drawable` shown in the box in place of the tick while checked; `buttonIconTint` (the "buttonIcon" tint) recolours it. */
        val buttonIcon: String = "",
        /** CheckedTextView: a text row with a check mark at the end while checked, not a box. [checkMark] is the `checkMark` drawable (empty = a plain tick); `checkMarkTint` is the "checkMark" tint and [checkMarkTintMode] its mode. */
        val checkedText: Boolean = false,
        val checkMark: String = "",
        val checkMarkTintMode: String = "",
        /** MaterialCheckBox `checkedState` indeterminate: a dash in the box until the first tap, which checks it. */
        val indeterminate: Boolean = false,
        /** MaterialCheckBox `toggleCheckedStateOnClick`; false = a tap leaves the state alone. */
        val toggleOnClick: Boolean = true,
        /** MaterialCheckBox `useMaterialThemeColors`: the Material theme tint list replaces any buttonTint, and it carries an error entry. */
        val useMaterialThemeColors: Boolean = false,
    ) : NativeSpec

    @Immutable
    public data class Switch(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val enabled: Boolean = true,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        /** `thumbIcon` drawable name (tinted by the `thumbIcon` tint role), `thumbIconSize` and `switchPadding` in dp; 0 = Material's default. */
        val thumbIcon: String = "",
        val thumbIconSizeDp: Float = 0f,
        val switchPaddingDp: Float = 0f,
        /** `textOn` / `textOff`: the label while checked / unchecked (empty = use [text]). */
        val textOn: String = "",
        val textOff: String = "",
        /** `showText` draws `switchTextOn` / `switchTextOff` inside the track, beside the thumb. */
        val showText: Boolean = false,
        val switchTextOn: String = "",
        val switchTextOff: String = "",
        /** `switchMinWidth` in dp; 0 = Material's default. */
        val switchMinWidthDp: Float = 0f,
        /** `thumbTextPadding`: gap between the thumb and the in-track text in dp; 0 = 8dp. */
        val thumbTextPaddingDp: Float = 0f,
        /** `splitTrack`: the track is drawn as two halves that stop at the thumb instead of one bar behind it. */
        val splitTrack: Boolean = false,
        /** `switchTextAppearance`: style for the in-track text (empty = small plain text). */
        val switchTextAppearance: String = "",
        /** `thumbTintMode` and `trackTintMode` by slot ("thumb", "track"); a missing slot = src_in. */
        val solidTintModes: Map<String, String> = emptyMap(),
        /** `thumbIconTintMode`; empty = src_in. */
        val thumbIconTintMode: String = "",
        /** `thumbStrokeWidth` in dp (a ring round the thumb, in `thumbStrokeColor`); 0 = none. Drawn by hand, the Compose Switch has no setting for it. */
        val thumbStrokeWidthDp: Float = 0f,
        /** `trackDecoration` drawable name, drawn over the track (tinted by the `trackDecoration` role from `trackDecorationTint`). */
        val trackDecoration: String = "",
        /** `trackDecorationTintMode`; empty = src_in. */
        val trackDecorationTintMode: String = "",
    ) : NativeSpec

    /** Slider shape attrs shared by Slider and RangeSlider; -1 means "not set, keep Material's value". */
    @Immutable
    public data class SliderLook(
        val thumbWidthDp: Float = -1f,
        val thumbHeightDp: Float = -1f,
        val thumbTrackGapDp: Float = -1f,
        val trackInsideCornerDp: Float = -1f,
        val stopIndicatorDp: Float = -1f,
        val tickVisible: Boolean = true,
        /** `thumbRadius`: a round thumb of this radius (wins over thumbWidth/thumbHeight). */
        val thumbRadiusDp: Float = -1f,
        /** `thumbElevation`: the thumb's shadow. */
        val thumbElevationDp: Float = -1f,
        /** `trackHeight`: the track bar's height. */
        val trackHeightDp: Float = -1f,
        /** `trackCornerSize`: the track's outer corner radius (default fully rounded). */
        val trackCornerDp: Float = -1f,
        /** `trackStopIndicatorPadding`: gap between the active track's stop dot and the thumb. */
        val stopIndicatorPaddingDp: Float = -1f,
        /** `tickRadiusActive` / `tickRadiusInactive`: tick dot radii on each side of the value. */
        val tickRadiusActiveDp: Float = -1f,
        val tickRadiusInactiveDp: Float = -1f,
        /** `haloRadius`: the halo drawn behind the thumb while it is pressed or dragged. */
        val haloRadiusDp: Float = -1f,
        /** `centered`: the active track runs from the track's center to the thumb instead of from the start edge (Material 1.13+). */
        val centered: Boolean = false,
        /** `trackIconSize`: the size the track icons draw at; -1 keeps each drawable's intrinsic size. */
        val trackIconSizeDp: Float = -1f,
        /** `continuousModeTickCount`: tick dots drawn in continuous mode (stepSize 0); 0 draws none and nothing snaps. */
        val continuousModeTickCount: Int = 0,
    ) {
        val isDefault: Boolean get() = this == SliderLook()
    }

    @Immutable
    public data class Slider(
        val value: Float,
        val valueFrom: Float = 0f,
        val valueTo: Float = 100f,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `stepSize`: the value snaps to multiples of this from [valueFrom]; 0 means continuous. */
        val stepSize: Float = 0f,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        val look: SliderLook = SliderLook(),
        /** SeekBar `tickMark` drawable drawn at every step instead of the tick dots, with `tickMarkTint` ("tickMark") and [tickMarkTintMode]. */
        val tickMark: String = "",
        val tickMarkTintMode: String = "",
        /** `trackIconActiveStart` / `trackIconActiveEnd`: drawables drawn at the active track's start and end (the end one sits just before the thumb). */
        val trackIconActiveStart: String = "",
        val trackIconActiveEnd: String = "",
        /** `trackIconInactiveStart` / `trackIconInactiveEnd`: drawables on the inactive track, just after the thumb and at the track's end. */
        val trackIconInactiveStart: String = "",
        val trackIconInactiveEnd: String = "",
        /** `labelBehavior`: "floating" (default: the value label floats above the thumb while pressed), "withinBounds", "gone" or "visible" (always shown). */
        val labelBehavior: String = "floating",
    ) : NativeSpec {
        /** Track icons or continuous ticks set: the plain Slider has no track slot, so the state overload must draw them. */
        val hasTrackExtras: Boolean get() =
            trackIconActiveStart.isNotEmpty() || trackIconActiveEnd.isNotEmpty() || trackIconInactiveStart.isNotEmpty() || trackIconInactiveEnd.isNotEmpty() || look.continuousModeTickCount > 0
    }

    /** RangeSlider: two thumbs, [start] and [end], inside [valueFrom]..[valueTo]. */
    @Immutable
    public data class RangeSlider(
        val start: Float,
        val end: Float,
        val valueFrom: Float = 0f,
        val valueTo: Float = 100f,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val stepSize: Float = 0f,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        val look: SliderLook = SliderLook(),
    ) : NativeSpec

    /** NavigationRailView: a vertical bar of text destinations (`menuItems`); the first is selected. */
    @Immutable
    public data class Rail(
        val items: List<String>,
        /** rail (NavigationRailView), bottom (BottomNavigationView, a NavigationBar) or drawer (NavigationView, a column of drawer items). */
        val kind: String = "rail",
        /** `labelVisibilityMode` of a bottom bar: auto, selected, labeled or unlabeled. */
        val labelMode: String = "auto",
        /** `menu`: an `@menu/...` resource; its titles and icons replace [items] when it resolves. */
        val menu: String? = null,
        val selected: Int = 0,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `itemTextColor` (role text) and `itemIconTint` (role icon); a plain colour covers selected and unselected items. */
        val tints: Map<String, String> = emptyMap(),
        /** `itemTextAppearance` (role text) with `itemTextAppearanceActive` / `Inactive` (roles active, inactive) overriding it for that state. */
        val appearances: Map<String, String> = emptyMap(),
        /** `itemIconSize` and `itemMinHeight` in dp; 0 = Material's default. */
        val itemIconSizeDp: Float = 0f,
        val itemMinHeightDp: Float = 0f,
        /** NavigationRailView `expanded`: the wide rail with the labels beside the icons. */
        val expandedRail: Boolean = false,
        /** NavigationRailView `submenuDividersEnabled`: a divider before each submenu group, shown in the expanded rail only. */
        val submenuDividers: Boolean = false,
        /** NavigationRailView `expandedMinWidth` / `expandedMaxWidth` in dp (-1 = the Material3 default 220 and 360dp). */
        val expandedMinWidthDp: Float = -1f,
        val expandedMaxWidthDp: Float = -1f,
        /** NavigationView `headerLayout` (`@layout/...`), drawn above the items of a drawer. */
        val headerLayout: String = "",
        /** `itemActiveIndicatorStyle` (`@style/...`, its `android:color` paints the selected item's indicator). */
        val indicatorStyle: String = "",
        /** `itemPaddingTop`, `itemPaddingBottom`, `itemHorizontalPadding`, `itemVerticalPadding` (dp, -1 = not set), inside the item's highlight. */
        val itemPaddingDp: Insets4 = Insets4(),
        /** `itemShapeAppearance` style of a drawer item (the bar and rail indicator shape has no Compose setting). */
        val itemShape: String = "",
        /** `itemMaxLines` of the labels (Material's default is 1: NavigationBarView reads labelMaxLines with a default of 1 and NavigationView itemMaxLines defaults to 1) and `itemSpacing` (dp) between rail and drawer items. */
        val itemMaxLines: Int = 1,
        /** NavigationView `subheaderInsetStart/End` and `dividerInsetStart/End` (dp; -1 keeps the Material3 style's 28dp). */
        val subheaderInsetStartDp: Float = -1f,
        val subheaderInsetEndDp: Float = -1f,
        val dividerInsetStartDp: Float = -1f,
        val dividerInsetEndDp: Float = -1f,
        val itemSpacingDp: Float = 0f,
        /** `itemIconGravity` (top or start: start puts the icon beside the label in a bottom bar), `itemIconPadding` (dp between icon and label), `itemGravity`/`menuGravity` (top, center, bottom: where a rail's items sit). */
        val itemIconGravity: String = "top",
        val itemIconPaddingDp: Float = 0f,
        /** NavigationBarView `labelFontScalingEnabled` (default true): false keeps the item labels at their sp size whatever the system font scale. */
        val labelFontScaling: Boolean = true,
        /** NavigationBarView `iconLabelHorizontalSpacing` (dp, -1 = unset): the icon-to-label gap of an item with the icon at the start. */
        val iconLabelSpacingDp: Float = -1f,
        val menuGravity: String = "top",
        /** `itemTextAppearanceActiveBoldEnabled` (Material's default is true): the selected item's label is bold. */
        val boldActive: Boolean = true,
        /** NavigationView `topInsetScrimEnabled` / `bottomInsetScrimEnabled` (default true): a scrim band over the status-bar and nav-bar areas of a drawer menu; `insetForeground` sets the band colour (vendor default #40000000). */
        val topInsetScrimEnabled: Boolean = true,
        val bottomInsetScrimEnabled: Boolean = true,
        /** NavigationBarView `activeIndicatorLabelPadding` (dp, -1 = Material's 4dp default): the gap between the selected item's indicator pill and its label. Set values draw the item by hand (Compose's item spacing is fixed). */
        val activeIndicatorLabelPaddingDp: Float = -1f,
        /** NavigationView `startInsetScrimEnabled` / `endInsetScrimEnabled` (Material 1.14, default true): the same scrim bands over the drawer's start and end inset areas. */
        val startInsetScrimEnabled: Boolean = true,
        val endInsetScrimEnabled: Boolean = true,
        val insetScrimColorArgb: Int? = null,
    ) : NativeSpec

    public enum class PickerKind { DATE, TIME, NUMBER }

    /**
     * DatePicker / CalendarView (DATE), TimePicker (TIME) and NumberPicker (NUMBER).
     * Dates are epoch millis (UTC), time is [hour]:[minute], a number is [value] in [min]..[max].
     */
    @Immutable
    public data class Picker(
        val kind: PickerKind,
        val dateMillis: Long? = null,
        val minDateMillis: Long? = null,
        val maxDateMillis: Long? = null,
        val hour: Int = 0,
        val minute: Int = 0,
        val is24Hour: Boolean = true,
        /** `firstDayOfWeek` as a java.util.Calendar day (1 Sunday .. 7 Saturday); 0 keeps the locale's own. */
        val firstDayOfWeek: Int = 0,
        val value: Int = 0,
        val min: Int = 0,
        val max: Int = 100,
        val action: String? = null,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    public enum class SheetEdge { BOTTOM, SIDE }

    /**
     * BottomSheet / SideSheet. [state] is `expanded`, `collapsed` (only the handle and [peekDp] show) or `hidden`.
     * A [modal] sheet dims what is behind it (a Material modal bottom sheet, or a dialog for the side sheet).
     */
    @Immutable
    public data class Sheet(
        val edge: SheetEdge,
        val children: List<NativeSpec>,
        val state: String = "expanded",
        val peekDp: Float = 56f,
        val draggable: Boolean = true,
        /** Null = the widget default: a standard sheet never hides on a drag, a modal sheet can. */
        val hideable: Boolean? = null,
        /** Fraction of a hide-directed drag that moves the sheet (vendor SideSheet default 0.1f). */
        val hideFriction: Float = 0.1f,
        val modal: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    public enum class MediaKind { VIDEO, SURFACE, TEXTURE }

    /** VideoView (with [uri], [loop], [autoplay], [controller]) and SurfaceView / TextureView hosts. */
    @Immutable
    public data class Media(
        val kind: MediaKind,
        val uri: String? = null,
        val loop: Boolean = false,
        val autoplay: Boolean = false,
        val controller: Boolean = false,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    /** Snackbar: a dark bar with a [text] message and an optional [actionText] button. */
    @Immutable
    public data class Snack(
        val text: String,
        val actionText: String? = null,
        val action: String? = null,
        /** `animated` (Morpho's own snackbar flag): the bar slides up and fades in over 200ms when it shows. */
        val animated: Boolean = false,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class Dropdown(
        val entries: List<String>,
        val selected: Int = 0,
        val prompt: String? = null,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val enabled: Boolean = true,
        /** `dropDownWidth` in dp; -1 means match_parent (the spinner's own width), 0 leaves the default popup width. */
        val dropDownWidthDp: Float = 0f,
        /** `dropDownHorizontalOffset` / `dropDownVerticalOffset` in dp; shift the popup from its anchor. */
        val dropDownHorizontalOffsetDp: Float = 0f,
        val dropDownVerticalOffsetDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class Rating(
        val stars: Int = 5,
        val rating: Float = 0f,
        val step: Float = 0f,
        val readOnly: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
    ) : NativeSpec

    @Immutable
    public data class Spacer(
        val widthDp: Float = 0f,
        val heightDp: Float = 0f,
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    @Immutable
    public data class Image(
        val drawableName: String,
        val contentDescription: String? = null,
        val widthDp: Float = 0f,
        val heightDp: Float = 0f,
        override val paddingDp: Float = 0f,
        val tintArgb: Int? = null,
        val tintRef: String? = null,
        /** `tintMode` name (src_in, src_atop, multiply, screen, add, src_over); null = src_in like Android. */
        val tintMode: String? = null,
        /** `scaleType` (centerCrop, centerInside, fitCenter, fitXY, fitStart, fitEnd, center, matrix); empty = fitCenter. */
        val scaleType: String = "",
        /** `adjustViewBounds`: with one side fixed, the other follows the picture's own proportions. */
        val adjustViewBounds: Boolean = false,
        /**
         * `cropToPadding` with a scrolled view (`scrollX`/`scrollY`, dp): the picture still draws in the content box
         * (ImageView.onDraw translates by the padding only, never by the scroll), but the crop window rides the
         * scroll offset, so the part of the picture behind the scrolled-out edge is clipped away. Without a scroll
         * the crop window equals the content box and nothing changes.
         */
        val cropToPadding: Boolean = false,
        val scrollXDp: Float = 0f,
        val scrollYDp: Float = 0f,
    ) : NativeSpec

    /** A child of a [ConstraintBox] with its normalized constraint keys ("starttoend" -> target id). */
    @Immutable
    public data class ConstraintChild(
        val id: String,
        val spec: NativeSpec,
        val constraints: Map<String, Any?>,
        val matchWidth: Boolean,
        val matchHeight: Boolean,
        /** The view type of the node ("Guideline" and "Barrier" are layout helpers, not drawn). */
        val kind: String = "",
    )

    /** ConstraintLayout: children are placed by [ConstraintSolver] (chains, ratio, percent, guidelines, barriers; baseline is not handled). */
    @Immutable
    public data class ConstraintBox(
        val children: List<ConstraintChild>,
        override val paddingDp: Float = 0f,
        /** `android:animateLayoutChanges`: the container animates its own size when children change. */
        val animateLayoutChanges: Boolean = false,
    ) : NativeSpec

    public enum class ListKind { LINEAR, GRID }

    /**
     * RecyclerView, ListView or GridView. Items come from the caller (by [listId]); each item is drawn from
     * [template] (the node's first child) with `@{item.field}` bindings filled from that item.
     */
    @Immutable
    public data class ItemList(
        val listId: String,
        val template: LayoutNode?,
        val kind: ListKind = ListKind.LINEAR,
        val spans: Int = 1,
        val vertical: Boolean = true,
        val reverse: Boolean = false,
        /** `stackFromBottom` (ListView, vertical lists): items sit at the bottom edge and the list starts scrolled to its end. */
        val stackFromBottom: Boolean = false,
        /** ListView `divider` given as a colour and `dividerHeight` (dp, default 1): a line between items in vertical lists. Null draws none. */
        val dividerArgb: Int? = null,
        val dividerHeightDp: Float = 1f,
        /** GridView `numColumns="auto_fit"` with `columnWidth` (dp): as many columns as fit, each at least this wide. 0 means fixed [spans]. */
        val columnWidthDp: Float = 0f,
        /** GridView `stretchMode` for an auto_fit grid: "columnWidth" (default), "none", "spacingWidth" or "spacingWidthUniform". */
        val stretchMode: String = "columnWidth",
        /** `android:itemAnimator`: items animate on add, remove and move (like RecyclerView's default); `@null` turns it off. */
        val itemAnimator: Boolean = true,
        /**
         * RecyclerView `hasFixedSize`: there the flag only lets the view skip invalidating its own layout when the
         * adapter changes. A lazy list's own size here comes from its modifiers and constraints alone, never from
         * its items, so the RecyclerView true case is the only behaviour and the flag needs no code path; it is
         * parsed so layouts can carry it honestly.
         */
        val hasFixedSize: Boolean = false,
        /** `nestedScrollingEnabled` false: this list's scrolls do not drive a surrounding CoordinatorLayout's collapse, hide or lift behaviours (the platform view stops dispatching nested scrolls). */
        val nestedScrollingEnabled: Boolean = true,
        val scrollbars: Scrollbars = Scrollbars(),
        /** `android:fastScrollEnabled`: a thick fast-scroll thumb at the edge while the list scrolls, drawn even when `scrollbars` is none. */
        val fastScroll: Boolean = false,
        /** GridView's `horizontalSpacing`/`verticalSpacing` between cells; 0 outside grids. */
        val hSpacingDp: Float = 0f,
        val vSpacingDp: Float = 0f,
        override val paddingDp: Float = 0f,
        /** `android:clipToPadding` (default true): false lets the padding scroll away with the items instead of holding it fixed at the edges. */
        val clipToPadding: Boolean = true,
        /** `android:transcriptMode` (disabled default, normal, alwaysScroll): when items are added, alwaysScroll always pins the list tail; normal pins it only when the tail is already visible. Vertical linear lists only. */
        val transcriptMode: String = "disabled",
        /** `android:choiceMode`: none (default), single or multiple - taps check rows, a checked row shows the platform-style check mark. multipleModal is Morpho's own selection mode: a long press starts it and a top bar's Done button leaves it. The checked set goes to LocalMorphoChoiceChecks after every change. */
        val choiceMode: String = "none",
        /** `onItemClick`: each row tap in a choice mode reports the action with the row index (`"a:2"`). */
        val action: String? = null,
        /** `onScrollChanged`: runs with `:0,<px>` (or `:<px>,0` in a horizontal list) each time the list's scroll offset changes. */
        val scrollAction: String? = null,
    ) : NativeSpec

    @Immutable
    public data class WebView(
        val url: String,
        override val paddingDp: Float = 0f,
        /** `javaScriptEnabled` on the hosted WebView's settings (vendor default false). */
        val javaScriptEnabled: Boolean = false,
        /** `domStorageEnabled` on the hosted WebView's settings (vendor default false). */
        val domStorageEnabled: Boolean = false,
        /** `supportZoom` on the hosted WebView's settings (vendor default true). */
        val supportZoom: Boolean = true,
        /** `userAgent` on the hosted WebView's settings; empty keeps the view's own default. */
        val userAgent: String = "",
        /** `html`: markup loaded in place of the url through `loadDataWithBaseURL`, UTF-8. */
        val html: String = "",
        /**
         * `baseUrl`: the url the markup is loaded as (`loadDataWithBaseURL`), so relative links and images inside `html`
         * resolve against it and the document takes that url's origin - with `javaScriptEnabled` on, its scripts run as
         * that origin. Empty falls back to the `url` when the layout carries one, and to no base at all when it carries
         * neither (the old `loadDataWithBaseURL(null, ...)`, an opaque origin). Set it only from a layout the app trusts.
         */
        val baseUrl: String = "",
    ) : NativeSpec

    @Immutable
    public data class Chip(
        val text: String,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** A checkable chip toggles on tap and reports `action:true` or `action:false`. */
        val checkable: Boolean = false,
        val checked: Boolean = false,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        /** `chipIconTintMode` / `checkedIconTintMode` / `closeIconTintMode` by icon role; empty = src_in like Android. */
        val tintModes: Map<String, String> = emptyMap(),
        /** `chipIcon`, `checkedIcon` (shown instead while checked) and `closeIcon` drawable names; `closeAction` runs when the close icon is tapped. */
        val chipIcon: String = "",
        val checkedIcon: String = "",
        val closeIcon: String = "",
        val closeAction: String? = null,
        /** `chipIconSize` and `closeIconSize` in dp; 0 = 18dp. */
        val chipIconSizeDp: Float = 0f,
        val closeIconSizeDp: Float = 0f,
        /** `checkedIconSize` in dp (0 = chipIconSize) and the paddings around the icons by key: iconStart, iconEnd, closeStart, closeEnd, checkedMargin. */
        val checkedIconSizeDp: Float = 0f,
        val iconPaddingDp: Map<String, Float> = emptyMap(),
        /** `chipCornerRadius`, `chipMinHeight`, `chipStartPadding`, `chipEndPadding`, `chipMinTouchTargetSize` in dp; -1 = not set (Material's value). */
        val cornerDp: Float = -1f,
        val minHeightDp: Float = -1f,
        val startPaddingDp: Float = -1f,
        /** `textStartPadding` / `textEndPadding`: space around the label text inside the chip, in dp; 0 = none. */
        val textStartPaddingDp: Float = 0f,
        val textEndPaddingDp: Float = 0f,
        val endPaddingDp: Float = -1f,
        val touchTargetDp: Float = -1f,
    ) : NativeSpec

    @Immutable
    public data class Fab(
        val text: String,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `src` / `srcCompat` / `icon` drawable, same format as [Image.drawableName]; empty = none. */
        val iconName: String = "",
        /** `fabSize` / `size`: mini, normal, large or auto (empty = normal). */
        val sizeKind: String = "",
        /** `fabCustomSize` in dp; -1 = not set. Wins over [sizeKind]. */
        val customSizeDp: Float = -1f,
        /** `borderWidth` in dp: a ring Morpho draws at the FAB edge (0 = none), in the theme outline colour. */
        val borderWidthDp: Float = 0f,
        /** `ensureMinTouchTargetSize` (default true): false drops the 48dp minimum touch target around a mini FAB. */
        val ensureMinTouchTarget: Boolean = true,
    ) : NativeSpec

    /** ViewPager2: swipeable pages, only the visible page is composed. */
    @Immutable
    public data class Pager(
        val pages: List<NativeSpec>,
        val swipeEnabled: Boolean = true,
        override val paddingDp: Float = 0f,
        /** android:id, so a TabLayout with `viewPager` can find this pager. */
        val id: String = "",
        /** `offscreenPageLimit`: pages kept composed past the visible one (ViewPager default 1 and minimum 1; ViewPager2 default 0). */
        val offscreenPages: Int = 0,
    ) : NativeSpec

    @Immutable
    public data class HScroll(
        val child: NativeSpec,
        override val paddingDp: Float = 0f,
        val scrollbars: Scrollbars = Scrollbars(),
        /** `android:fillViewport`: the child is stretched to at least the viewport's size along the scroll axis. */
        val fillViewport: Boolean = false,
        /** `android:clipToPadding` (default true): false lets the padding scroll away with the content instead of holding it fixed at the edges. */
        val clipToPadding: Boolean = true,
        /** `onScrollChanged`: runs with `:<scrollX>,0` (px) each time the scroll position changes. */
        val scrollAction: String? = null,
        /** `nestedScrollingEnabled` false: this container's scrolls do not drive a surrounding CoordinatorLayout's collapse, hide or lift behaviours (the platform view stops dispatching nested scrolls). */
        val nestedScrollingEnabled: Boolean = true,
    ) : NativeSpec

    /** A determinate (fraction 0..1) or indeterminate progress indicator. */
    @Immutable
    public data class Progress(
        val fraction: Float = 0f,
        val indeterminate: Boolean = false,
        /** `secondaryProgress` as a fraction; -1 = unset (no secondary bar). */
        val secondaryFraction: Float = -1f,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
        /** `showDelay` in ms: the indicator stays hidden (its space kept) this long after it first appears. */
        val showDelayMs: Int = 0,
        /** `minHideDelay` in ms: once shown, a `visibility="gone"` update waits until it has been up this long. */
        val minHideDelayMs: Int = 0,
        /** `visibility="gone"`, kept in the tree (instead of dropped) only so [minHideDelayMs] can run. */
        val gone: Boolean = false,
        /** `indicatorSize` in dp for the circular indicator (0 = 40dp). */
        val indicatorSizeDp: Float = 0f,
        /** `indicatorDirection` right_to_left (linear) or counterclockwise (circular): the indicator runs the other way. */
        val reverse: Boolean = false,
        /** `trackInnerCornerRadius`: the corner radius where the active bar meets the track; -1 = unset (Compose's own drawing). */
        val trackInnerCornerRadiusDp: Float = -1f,
        /** `showAnimationBehavior`: "", "none", "outward" or "inward" (vendor default is none). */
        /** `indicatorInset` in dp for the circular indicator: the gap between the ring and the view edge on every side (-1 = unset; the view is then the ring itself). */
        val indicatorInsetDp: Float = -1f,
        val showAnimationBehavior: String = "",
        /** `hideAnimationBehavior`: "", "none", "outward", "inward" or "escape" (vendor default is none). */
        val hideAnimationBehavior: String = "",
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    /** TopAppBar / Toolbar / BottomAppBar: a title, optional subtitle and a row of text actions (`menuItems`). */
    @Immutable
    public data class AppBar(
        val title: String,
        val subtitle: String? = null,
        val items: List<String> = emptyList(),
        val bottom: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        /** `titleTextColor` / `subtitleTextColor` by role `title` / `subtitle` (hex or ref). */
        val tints: Map<String, String> = emptyMap(),
        /** `titleTextAppearance` / `subtitleTextAppearance` by role title / subtitle. */
        val appearances: Map<String, String> = emptyMap(),
        val titleCentered: Boolean = false,
        val subtitleCentered: Boolean = false,
        /** `titleMaxLines`: the title is cut with an ellipsis after this many lines (0 = no cap). */
        val titleMaxLines: Int = 0,
        /** `titleMarginStart/End/Top/Bottom` and `contentInsetStart/End/Left/Right` in dp; -1 = not set (the bar's own spacing). */
        val titleMarginDp: Insets4 = Insets4(),
        val contentInsetDp: Insets4 = Insets4(),
        /** BottomAppBar `fabAlignmentMode`: "center", "end" or empty (no cradle). */
        val fabAlignment: String = "",
        /** BottomAppBar `menuAlignmentMode`: "auto" (default) or "start". */
        val menuAlignment: String = "auto",
        val fabEndMarginDp: Float = -1f,
        val fabCradleMarginDp: Float = -1f,
        val fabCradleVerticalOffsetDp: Float = 0f,
        /** `fabAnchorMode`: "cradle" (default) or "embed" (the FAB sits inside the bar, so no notch). */
        val fabAnchorMode: String = "",
        /** `fabCradleRoundedCornerRadius`: rounds the shoulders where the cradle meets the bar's top edge; -1 = plain circle. */
        val fabCradleCornerDp: Float = -1f,
        /** `fabAnimationMode`: "slide" animates the cradle when the alignment changes, "scale" shrinks and regrows it. */
        val fabAnimationMode: String = "",
        /** BottomAppBar `hideOnScroll`: inside a CoordinatorLayout the bar slides off the bottom while a sibling scrolls forward and back when it scrolls the other way. */
        val hideOnScroll: Boolean = false,
        /** `liftOnScroll`: the bar takes `liftOnScrollColor` (tint role "lift", default surfaceContainer) while the scrolling child is off its top. */
        val liftOnScroll: Boolean = false,
        /** `navigationIcon` drawable and `navigationContentDescription`, drawn at the start of the bar; empty = none. */
        val navigationIcon: String = "",
        val navigationContentDescription: String = "",
        /** `navigationIconTint` colour (hex or ref); applied to the navigation and collapse icons. */
        val navigationTint: String = "",
        /** `collapseIcon` / `collapseContentDescription`: the button at the start of the bar while an action view is expanded; empty icon = a plain back arrow. */
        val collapseIcon: String = "",
        val collapseContentDescription: String = "",
        /** Morpho's own `actionViewItems` (comma list of menu item names): tapping one expands it into a text field that replaces the title and the other items; the collapse button closes it. */
        val actionViewItems: List<String> = emptyList(),
        /** `logo` drawable, drawn between the navigation icon and the title (empty = none); `logoDescription` is its content description. */
        val logo: String = "",
        /** `overflowButtonIcon`: when set, items past the action-button limit move into a popup opened by this icon. */
        val overflowIcon: String = "",
        val logoDescription: String = "",
        /** `logoScaleType` on the logo image (empty = the image view's default). */
        val logoScaleType: String = "",
        /** `maxImageSize`: caps the logo's width and height in dp; -1 = no cap. */
        val maxImageSizeDp: Float = -1f,
    ) : NativeSpec

    /** Four optional dp values (start, top, end, bottom); -1 means not set. */
    @Immutable
    public data class Insets4(
        val start: Float = -1f,
        val top: Float = -1f,
        val end: Float = -1f,
        val bottom: Float = -1f,
    )

    @Immutable
    public data class RadioButton(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f,
        val enabled: Boolean = true,
        /** MaterialRadioButton `useMaterialThemeColors`: the Material theme tint list replaces any buttonTint. */
        val useMaterialThemeColors: Boolean = false,
        /** Colour attrs by role (`#hex`, `@color/x` or `?attr/x`), resolved when drawn; see [NativeMapper.tints]. */
        val tints: Map<String, String> = emptyMap(),
    ) : NativeSpec

    /**
     * Per-side insets. [left]/[right] are absolute; [start]/[end] are logical and follow the layout direction
     * (start is the left edge in LTR and the right edge in RTL). They add to the absolute sides.
     */
    @Immutable
    public data class Insets(
        val left: Float = 0f,
        val top: Float = 0f,
        val right: Float = 0f,
        val bottom: Float = 0f,
        val start: Float = 0f,
        val end: Float = 0f,
    )

    /** Layout direction override for a subtree. INHERIT keeps the surrounding direction. */
    public enum class Direction { INHERIT, LTR, RTL }

    /** A linear gradient: [colors] from first to last at [angle] degrees (0 = left to right, 90 = top to bottom). */
    @Immutable
    public data class Gradient(
        val colors: List<Int>,
        val angle: Float = 0f,
    )

    public enum class Visibility { VISIBLE, INVISIBLE }

    /** Size, weight, margin, background, alpha and visibility shared by every view type. */
    @Immutable
    public data class Style(
        val backgroundArgb: Int? = null,
        val alpha: Float = 1f,
        val visibility: Visibility = Visibility.VISIBLE,
        val fillWidth: Boolean = false,
        val fillHeight: Boolean = false,
        val widthDp: Float = 0f,
        val heightDp: Float = 0f,
        val weight: Float = 0f,
        /** `minWidth`, `minHeight`, `maxWidth`, `maxHeight` in dp; 0 means not set. */
        val minWidthDp: Float = 0f,
        val minHeightDp: Float = 0f,
        val maxWidthDp: Float = 0f,
        val maxHeightDp: Float = 0f,
        val marginDp: Float = 0f,
        /** Per-side margin; added on top of [marginDp]. Zero when no side is set. */
        val margin: Insets = Insets(),
        /** Per-side padding applied inside the background, before the view's own uniform padding. */
        val padding: Insets = Insets(),
        val cornerDp: Float = 0f,
        /** `@color/x` or `?attr/x` background, resolved with the Context when drawn. */
        val backgroundRef: String? = null,
        /** Material shape attrs: `cornerFamily` "cut" or "rounded", per-corner dp (-1 = unset, order TL TR BR BL), `shapeAppearance` style ref. */
        val cornerFamily: String? = null,
        val cornerSizesDp: List<Float> = emptyList(),
        val shapeStyle: String? = null,
        val strokeArgb: Int? = null,
        val strokeDp: Float = 0f,
        val elevationDp: Float = 0f,
        val gradient: Gradient? = null,
        /** Background while the view is pressed (a minimal state-list selector). */
        val pressedBackgroundArgb: Int? = null,
        /** Backgrounds per state: keys "disabled", "pressed", "focused", "selected", "checked" (see [StateSelector]). */
        val stateBackgrounds: Map<String, Int> = emptyMap(),
        /** States the view is in without user input: from the enabled, selected and checked attrs. */
        val staticStates: Set<String> = emptySet(),
        /** `layoutDirection` attr: forces LTR or RTL for this view and its subtree. */
        val direction: Direction = Direction.INHERIT,
        /** `rotation`, `rotationX`, `rotationY` (degrees), `scaleX`, `scaleY`, `translationX`, `translationY` (dp); pivot in dp, NaN = centre. */
        val rotation: Float = 0f,
        val rotationX: Float = 0f,
        val rotationY: Float = 0f,
        val scaleX: Float = 1f,
        val scaleY: Float = 1f,
        val translationXDp: Float = 0f,
        val translationYDp: Float = 0f,
        val pivotXDp: Float = Float.NaN,
        val pivotYDp: Float = Float.NaN,
        /** `importantForAccessibility`: "no" hides this view from screen readers, "noHideDescendants" hides it and everything inside; empty leaves the default. */
        val accessibility: String = "",
        /** `translationZ` (dp) adds to the elevation shadow. */
        val translationZDp: Float = 0f,
        /** `clipChildren`/`clipToOutline` true: clip the content to the view bounds or its shape. Unset keeps Compose's default (no clip). */
        val clip: Boolean = false,
        /** `keepScreenOn` true: the screen stays on while this view is shown. */
        val keepScreenOn: Boolean = false,
        /** `cacheLayer` true: the view draws into an offscreen layer reused until its content changes (the XML side's RenderNode fast path). */
        val cacheLayer: Boolean = false,
        /**
         * `layerType` (none, software, hardware): hardware and software composite the view and its children into one
         * offscreen buffer, so alpha and transforms apply to the group (overlap regions keep the top child's colour);
         * none modulates each draw call on its own, so overlapping children darken where they cross under an alpha.
         * Compose has no CPU rasterizer, so software renders like hardware; empty keeps the Compose default.
         */
        val layerType: String = "",
        /** `soundEffectsEnabled` false: the view plays no click sound; handled per-node by flipping the host view flag during the press. */
        val soundEffects: Boolean = true,
        /** `hapticFeedbackEnabled` false: no haptic feedback on click or long press; same per-node handling as [soundEffects]. */
        val hapticFeedback: Boolean = true,
        /** `android:tag`: exposed as the node's test tag so UI tests and tooling can find the view. */
        val tag: String = "",
        /**
         * `transitionName`: the shared-element name. When a layout update (or a new Morpho document) moves a view with
         * the same name, the view animates from its old bounds to its new ones through the Compose shared-transition
         * scope that wraps MorphoNative (the XML side hands the name to View.setTransitionName for scene transitions).
         */
        val transitionName: String = "",
        /** `fitsSystemWindows` true: pad the view by the system bars (status and navigation), inside the margin like Android. */
        val fitsSystemWindows: Boolean = false,
        /** AppCompat `paddingTopSystemWindowInsets`/`Bottom`/`Start`/`End` (and `forceApplySystemWindowInsetTop` as top): pad only those sides by their system-bar inset. */
        val systemInsetsSides: Set<String> = emptySet(),
        /** `focusable` true: the view takes keyboard focus. */
        val focusable: Boolean = false,
        /** `focusableInTouchMode` true (with `focusable`): a tap moves focus to the view; Compose leaves focus unchanged on a tap otherwise. */
        val focusableInTouchMode: Boolean = false,
        /** `descendantFocusability=blocksDescendants`: nothing inside this view can take focus. */
        val blockDescendantFocus: Boolean = false,
        /** `splitMotionEvents` false (a container): touches are not split between children, so only the first finger down is live; later fingers do nothing until every finger lifts, like Android's unsplit motion events. Default true. */
        val splitMotionEvents: Boolean = true,
        /** `clickable` true: the view takes taps, and runs [clickAction] (the `onClick` action) when there is one. */
        val clickable: Boolean = false,
        /** `longClickable` true with no `onLongClick`: the view consumes long presses (and the touches behind them) so a parent's long click does not fire, like Android. With an `onLongClick` the listener wins, like Android. */
        val longClickable: Boolean = false,
        val clickAction: String? = null,
        /** `foreground` colour drawn over the content, in the view's shape. */
        val foregroundArgb: Int? = null,
        val foregroundRef: String? = null,
        /** `backgroundTint` colour replacing the background colour (kept in alpha), for views whose own spec does not use it. */
        val backgroundTintArgb: Int? = null,
        val backgroundTintRef: String? = null,
        /** `backgroundTintMode`; empty = src_in (the tint replaces the colour, alpha kept). */
        val backgroundTintMode: String = "",
        /** The view's own id and `nextFocusUp/Down/Left/Right/Forward` (role to target view id): keyboard and D-pad focus moves to that view instead of the nearest one. */
        val viewId: String = "",
        val nextFocus: Map<String, String> = emptyMap(),
        /** View events by name (`onLongClick`, `onDoubleClick`, `onFocusChange`, `onTouch`, ...) to the action each runs. */
        val events: Map<String, String> = emptyMap(),
        /** `cardCheckable`: a tap toggles the card's checked state and reports `<action>:true` or `<action>:false`. */
        val checkable: Boolean = false,
        val checked: Boolean = false,
        /** `cardCheckedStrokeColor`: stroke drawn while a checkable card is checked. */
        val checkedStrokeArgb: Int? = null,
        /** `cardRippleColor`: colour of the tap ripple on a clickable view. */
        val rippleArgb: Int? = null,
        /** `cardMaxElevation`: cap on the elevation; 0 means no cap. */
        val maxElevationDp: Float = 0f,
        /** `checkedIcon` on a checkable card: a drawable drawn at a card corner while the card is checked. Material3 cards ship no default icon. */
        val cardCheckedIcon: String = "",
        /** `checkedIconTint`; while checked, the Material default is the checked entry of m3_card_stroke_color (?attr/colorSecondary). */
        val cardCheckedIconTintArgb: Int? = null,
        val cardCheckedIconTintRef: String? = null,
        /** `checkedIconSize`; the Material3 card style's default is 24dp. */
        val cardCheckedIconSizeDp: Float = 24f,
        /** `checkedIconMargin`: the icon's inset from the card's edges. */
        val cardCheckedIconMarginDp: Float = 0f,
        /** `checkedIconGravity` (top_end by default): the corner the icon sits in. */
        val cardCheckedIconEnd: Boolean = true,
        val cardCheckedIconBottom: Boolean = false,
        /**
         * A card-type view (CardView/MaterialCardView): its background picks up the Material elevation overlay -
         * when the theme sets `elevationOverlayEnabled` true and the background matches `?attr/colorSurface`,
         * `?attr/elevationOverlayColor` is blended over it by ElevationOverlayProvider's elevation formula.
         */
        val elevationOverlay: Boolean = false,
    ) {
        val hasTransform: Boolean
            get() = rotation != 0f || rotationX != 0f || rotationY != 0f || scaleX != 1f || scaleY != 1f || translationXDp != 0f || translationYDp != 0f

        val isDefault: Boolean get() = this === DEFAULT || this == DEFAULT

        private companion object {
            /** One default instance to compare against: `this == Style()` allocated one per call. */
            val DEFAULT = Style()
        }
    }

    /** [child] drawn with [style]; only created when some style value differs from the default. */
    @Immutable
    public data class Styled(
        val child: NativeSpec,
        val style: Style,
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    /** A node whose type was registered at run time in [ComposeTypes]. */
    @Immutable
    public data class Custom(
        val type: String,
        val attrs: Map<String, Any?>,
        val children: List<NativeSpec>,
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    /** A view type the native renderer does not know. Drawn as nothing; reported via [NativeMapper]. */
    @Immutable
    public data class Unsupported(
        val type: String,
    ) : NativeSpec {
        override val paddingDp: Float = 0f
    }
}
