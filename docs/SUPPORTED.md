# Supported views and attributes

This is the explicit list. Anything not on it never crashes: an unknown view type inflates as a plain container
(View path) or an empty placeholder (Compose path), and unknown or malformed attributes are ignored. Both are covered
by `NeverCrashTest`.

## Views, View path (every one is created by `BuiltinAdapters`)

Layouts: LinearLayout, FrameLayout, ConstraintLayout (with Guideline, Barrier), CoordinatorLayout, GridLayout,
FlexboxLayout, DrawerLayout, ScrollView, NestedScrollView, HorizontalScrollView, SwipeRefreshLayout, RadioGroup,
ViewFlipper, AppBarLayout, CollapsingToolbarLayout, ChipGroup.

Text and input: TextView, EditText, AppCompatEditText, TextInputEditText, TextInputLayout, AutoCompleteTextView,
SearchView, Button, MaterialButton, CheckBox, RadioButton, ToggleButton, Switch, SwitchCompat, MaterialSwitch,
Chip, TextClock, Chronometer.

Range and progress: SeekBar, Slider, RangeSlider, RatingBar, ProgressBar, LinearProgressIndicator,
CircularProgressIndicator, NumberPicker, DatePicker, TimePicker, CalendarView.

Lists and navigation: RecyclerView, ListView, GridView, Spinner, TabLayout, Toolbar, MaterialToolbar, BottomAppBar,
BottomNavigationView, NavigationView.

Other: View, Space, ImageView, ImageButton, CardView, MaterialCardView, MaterialDivider, FloatingActionButton,
ExtendedFloatingActionButton, WebView, VideoView, ComposeView.

## Views, native Compose path

LinearLayout (Row/Column), ConstraintLayout (chains, ratio, percent, guidelines, barriers, baseline), FrameLayout,
CardView, ScrollView, NestedScrollView, HorizontalScrollView, TextView, Button, MaterialButton, EditText,
TextInputEditText, AppCompatEditText, CheckBox, Switch, SwitchCompat, MaterialSwitch, SeekBar, Slider, ProgressBar,
LinearProgressIndicator, CircularProgressIndicator, RadioButton, View, Space, Guideline, Barrier, RecyclerView,
ListView, GridView, WebView, Chip, FloatingActionButton, ExtendedFloatingActionButton, ImageView, ImageButton.
Library aliases map to the same renderer as their base view: AppCompatTextView, MaterialTextView (TextView), AppCompatButton (Button),
AppCompatCheckBox, MaterialCheckBox (CheckBox), AppCompatRadioButton, MaterialRadioButton (RadioButton), ToggleButton (Switch),
AppCompatImageView, AppCompatImageButton, ShapeableImageView (ImageView), MaterialCardView, CoordinatorLayout (Box), LinearLayoutCompat (Row or Column),
AutoCompleteTextView, MultiAutoCompleteTextView, MaterialAutoCompleteTextView (the text field), SwitchMaterial (Switch).
Containers that used to be skipped now keep their content: SwipeRefreshLayout renders as a box (the refresh indicator is not drawn),
DrawerLayout slides its start/end-gravity children in over a scrim (they track the finger, the release settles by DrawerLayout's own fling rule, and `drawerElevation` draws an edge shadow strip),
FlexboxLayout is a real flex container that wraps (`flexDirection`, `flexWrap` including `wrap_reverse`, `justifyContent`, `alignItems`, `alignContent`, and per-child `layout_order`, `layout_flexGrow`, `layout_flexShrink`, `layout_flexBasisPercent`, `layout_alignSelf`),
MaterialButtonToggleGroup as a row unless it is vertical, and MotionLayout like ConstraintLayout with its children's constraints.
The same sweep covers the framework containers: TableLayout is a real table (each column as wide as its widest cell, `layout_column` and `layout_span` honored, rows as tall as their tallest cell, mirrored in right-to-left), GridLayout is a real grid (auto placement by `columnCount`/`rowCount`/`orientation`, `layout_row`, `layout_column`, `layout_rowSpan`, `layout_columnSpan`; no weights or gravity per cell) and TableRow is a row, AbsoluteLayout places each child at its `layout_x` and `layout_y`, and ViewFlipper, ViewAnimator, AdapterViewFlipper, ViewSwitcher, ImageSwitcher and TextSwitcher draw the child at `displayedChild` (out of range falls back to the first child). A flipper with `inAnimation` or `outAnimation` fades between children, or slides when the name says slide; a ViewFlipper with `autoStart` advances every `flipInterval` (3000 ms default). Table `stretchColumns` and `shrinkColumns` (`0,2` or `*`) are applied when the table has a bounded width. Chronometer and TextClock map to text, using
their `text` or `format`. NavigationView and BottomNavigationView take part in the app bar mapping, the second as a bottom bar.
Native attributes beyond the common style ones: TextView `fontFamily` (generic families only), `lineSpacingExtra`, `lineSpacingMultiplier`, `shadow*`, `textAlignment`, `drawableStart/End/Top/Bottom` with `drawablePadding`, `autoLink` (web, email, phone, map, all), EditText `textColor` and `textColorHint`, ImageView `scaleType`, TextView `lines`, `textAllCaps`, `letterSpacing`, `ellipsize`; EditText `inputType` (password), `singleLine`, `maxLines` (a `maxLines` of 1 means `singleLine`, as on Android); `enabled` on Button, EditText, CheckBox, Switch and RadioButton.
Spinner (dropdown from `entries` "a,b,c", `selectedItem`, `prompt`, `onItemSelected` reports `action:index`) and RatingBar (`numStars`, `rating`, `isIndicator`, `stepSize` 0.5 for half stars via the left half of a star, vector-drawn stars; `onProgressChanged` reports `action:rating`).
TextInputLayout becomes one outlined field built from its first EditText child (text, `onTextChanged`) and its own `hint`, `helperText`, `errorText` (shown in error color, replaces the helper), `prefixText`, `suffixText`, `endIconMode=password_toggle` (hides the text, no toggle icon). TabLayout (`tabs` "A,B,C", `selectedTab`, `onItemSelected` reports `action:index`; scrollable mode and TabItem children are not mapped). MaterialDivider (`dividerThickness`, `dividerColor`). SearchView has a drawn search icon and a clear button; `endIconMode=password_toggle` adds an eye button that reveals the text (icons are drawn, not the Material drawables). Native TabLayout reads TabItem children when there is no `tabs` attribute and `tabMode=scrollable` gives a scrollable row. Native Spinner draws the value, a drop arrow and an underline (not an outlined button).
RadioGroup (exactly one option selected, `orientation`, the child with `checked` starts selected, `onCheckedChanged` reports `action:index`), ChipGroup (Chip children as selectable chips in a wrapping row, `singleSelection`, `onCheckedChanged` reports `action:index` for single and `action:index:true|false` for multi), SearchView and MaterialSearchView (one-line field from `query` and `queryHint`, `onTextChanged`; no search icon or clear button).
RelativeLayout is placed through the constraint solver (its rules become constraints; a child pinned to both sides while wrapping is centered, not stretched). AppCompat variants of SeekBar, Spinner, RatingBar, ToggleButton and the auto-complete fields map like their base view, CheckedTextView maps to a check box, ViewGroup and the AppCompat/Material frame wrappers (FitWindowsFrameLayout, ContentFrameLayout, CircularReveal*, MaskableFrameLayout, CollapsingToolbarLayout, TabHost) to a box, AppBarLayout, ButtonBarLayout, FitWindowsLinearLayout and OverflowLinearLayout to a column.
Types not listed here are reported as unsupported and skipped.

## Attributes

The full attribute table, with ids, names and types, is `docs/morpho-layout.schema.json` (generated from the
`MorphoAttributes` table and pinned by `LayoutSchemaTest`). Shape and state attributes that work on every view on
both paths: `background`, `cornerRadius`, `strokeColor`, `strokeWidth`, `gradient` (`linear(#c1, #c2, angle)`),
`backgroundDisabled`, `backgroundPressed`, `backgroundFocused`, `backgroundSelected`, `backgroundChecked`,
`elevation`, `alpha`, `layoutDirection`.

## Known limits

- Shadow pixels are not covered by tests (Robolectric draws no shadow in a software Bitmap). Needs a device.
- Focused-state backgrounds apply only to a focusable view. That is how Android's own state lists behave, so the Views and Compose paths agree; set `focusable` to get the focused look.
- `isScrollContainer` reads true only while a view is attached to a window (Android sets the flag on attach), so a pooled view that was never attached is restored to false.

### Handled by Morpho's own logic where the vendor gives no setter

Nothing is left on the impossible list. Progress indicator delays and the AutoComplete popup are built in Morpho (see their sections).

- Most text appearances (NavigationView, TextInputLayout, CollapsingToolbarLayout, Toolbar): no public getter, so the original cannot be read back. Handled instead by restoring the widget's default style on reset.

## Bars and menus
- `menuItems` ("Home,Search,Me") builds menu entries on Toolbar/MaterialToolbar (shown as action when room) and BottomNavigationView (max 5, extras ignored). `selectedItem` picks the checked bottom-nav item. Bad values are ignored, never thrown.
- Toolbar: title, subtitle, titleTextColor, subtitleTextColor, navigationIcon, logo.
- TabLayout: TabItem children, `tabs`, `selectedTab`, tabMode, tabGravity.
- NavigationView: `menuItems` + `selectedItem` (checkable). NavigationRailView (new type): `menuItems`, `selectedItem`, itemIconTint, itemTextColor, labelVisibilityMode. DrawerLayout with a NavigationView child inflates.
- TabLayout `viewPager` ("pagerNodeId") syncs tab selection and ViewPager2 page both ways (no adapter needed).
- DrawerLayout: drawerElevation, scrimColor, drawerLockMode. BottomSheet (new type, inside a CoordinatorLayout): peekHeight, hideable, sheetState (collapsed, expanded, hidden).
- Audit batch 1 (gaps found by comparing every adapter with the Android attr set, now done): TextView ellipsize, minLines, lines, autoLink, textIsSelectable, lineHeight; ImageView tint; RatingBar numStars, stepSize, isIndicator (numStars was wrongly bound to progressMax); SwitchCompat thumbTint, trackTint.
- Audit batch 2 (done): Toolbar contentInsetStart/End, navigationContentDescription, titleCentered (MaterialToolbar); ProgressBar progressTint/indeterminateTint; EditText imeOptions; Slider/RangeSlider trackHeight, thumbRadius, trackColorActive/Inactive, thumbColor.
- Audit batch 3 (done): TextInputLayout endIconMode (password_toggle, clear_text, dropdown_menu, custom, none); MaterialCardView cardCheckable + checked; new Snackbar type (static bar with `text` and `actionText`).
- Compose path: Toolbar, MaterialToolbar, TopAppBar, BottomAppBar map to an app bar (title, subtitle, `menuItems` as text actions, `onMenuItemClick`).
- Audit batch 4 (done): Chip chipIconTint, chipStart/EndPadding, textStart/EndPadding; MaterialCardView cardRippleColor, cardStrokeColor, cardStrokeWidth; WebView javaScriptEnabled (off by default), domStorageEnabled, userAgent, supportZoom, `url` (only http, https, about, android_asset/res; no javascript: URLs) and `html`; VideoView loop, autoplay, mediaController.
- Known gaps: the attr audit compared each adapter against the common standard attributes only (added transcriptMode, maxImageSize, liftOnScroll); obscure attributes are not all covered. No real-device checks of shadows or animations.
- Family batch 1 (AppCompat and Material widgets, each tested to inflate to its own class): AppCompatTextView, AppCompatButton, AppCompatImageView, AppCompatImageButton, AppCompatCheckBox, AppCompatRadioButton, AppCompatToggleButton, AppCompatSpinner, AppCompatSeekBar, AppCompatRatingBar, AppCompatAutoCompleteTextView, AppCompatMultiAutoCompleteTextView, AppCompatCheckedTextView, CheckedTextView, MultiAutoCompleteTextView, ActionMenuView, ButtonBarLayout, ContentFrameLayout, FitWindowsFrameLayout, FitWindowsLinearLayout; MaterialTextView, MaterialCheckBox, MaterialRadioButton, MaterialAutoCompleteTextView, ShapeableImageView, BottomSheetDragHandleView, LoadingIndicator, MaterialButtonGroup, MaterialButtonToggleGroup (singleSelection, selectionRequired), OverflowLinearLayout, MaskableFrameLayout, DockedToolbarLayout, FloatingToolbarLayout, ListItemLayout, ListItemRevealLayout, ListItemCardView, CircularReveal{Frame,Linear,Grid,Relative,Coordinator}Layout, CircularRevealCardView.
- TabLayout `viewPager` now uses Material's own `TabLayoutMediator` (attached on the first layout pass that finds a pager adapter; a light listener keeps tab and pager in step until then). New attrs: `tabsAutoRefresh` (default true, tab count follows the adapter) and `tabsSmoothScroll` (default true). Titles come from `tabs` or TabItem children, then "Tab N".
- Rare attrs, batch A (table in `FamilyAttrs.kt`, each tested against the view's own getter; bad values skipped; a pooled view gets its original values back on reset): MaterialButton checkable, insetTop/Bottom/Left/Right, iconTintMode, backgroundTintMode, secondaryIconGravity, secondaryIconTintMode; MaterialButtonGroup spacing; MaterialCardView checkable, checkedIconGravity; MaterialCheckBox useMaterialThemeColors, checkedState, buttonIconTintMode; MaterialRadioButton useMaterialThemeColors; every CompoundButton buttonTint, buttonTintMode; MaterialDivider and NavigationView dividerInsetStart/End; MaterialSwitch thumbIconTintMode, trackDecorationTintMode; progress indicators indicatorColor, trackColor, showAnimationBehavior, hideAnimationBehavior, indicatorDirection, trackStopIndicatorSize, Circular indicatorSize; FloatingActionButton backgroundTintMode; Slider and RangeSlider labelBehavior, trackStopIndicatorSize; navigation bars itemIconSize, itemIconGravity, itemTextAppearanceActiveBoldEnabled; NavigationRailView menuGravity, expanded; BottomAppBar fabAlignmentMode, fabAnchorMode, fabAnimationMode, menuAlignmentMode.

## Attrs batch B

SwitchCompat `thumbTintMode`/`trackTintMode`/`textOn`/`textOff`; ImageView `tintMode`; TextView `drawableTintMode`; SeekBar `tickMarkTintMode`; CheckedTextView `checkMarkTintMode`; Chip `checkable`; Toolbar content insets (left, right, startWithNavigation, endWithActions); MaterialToolbar `navigationIconTint`, `logoScaleType`; Spinner `prompt`, `dropDownWidth`, offsets, `entries`. Not covered: TextInputLayout's remaining style attrs, NavigationView `headerLayout`, CollapsingToolbarLayout title attrs (next batch).

## Attrs batch C

CollapsingToolbarLayout: `titleEnabled`, `titleCollapseMode`, expanded/collapsed title gravity, text size and text color, `contentScrim`, `statusBarScrim` (colors). Still open: TextInputLayout style attrs, NavigationView `headerLayout`, AppBarLayout `liftOnScrollColor`.

## Progress delays

`CircularProgressIndicator` and `LinearProgressIndicator` support `showDelay` and `minHideDelay` (ms). Material keeps both private, so Morpho times them itself: `show()` waits `showDelay` (a `hide()` before that means it never appears) and `hide()` waits until the indicator was up for `minHideDelay`. They apply to `show()`/`hide()` and also to plain `setVisibility` changes, including the visibility a layout sets: a layout that is visible from the start stays invisible for `showDelay` first. Material's own internal visibility calls during `show()`/`hide()` are not delayed twice. The result does not depend on attr order: a visibility set before or after `showDelay` is delayed the same way.

## Attrs batch D

TextInputLayout: boxStrokeErrorColor, hintTextColor, errorTextColor, helperTextTextColor, counterTextColor, counterOverflowTextColor, placeholderTextColor, cursorColor, cursorErrorColor, prefixTextColor, suffixTextColor, expandedHintEnabled, error/start/end icon tint, tintMode, scaleType, checkable and content descriptions, passwordToggleTint and mode. AppBarLayout `liftOnScrollColor`. NavigationView `headerLayout` (a layout resource reference; pool reset removes the header). Where Material has no getter, Morpho restores a known default on pool reset. Style-resource attrs: see the next section. `itemShapeAppearance` is supported on NavigationView (Material has no setter, so Morpho builds the same item background shape drawable itself; pool reset restores the original item background).

## Views batch 2

`SearchBar` (text, hint, textCentered, liftOnScroll, strokeColor, strokeWidth, maxWidth, defaultScrollFlagsEnabled, onLoadAnimationFadeInEnabled), `MaterialSearchView` (Material SearchView; plain `SearchView` stays the framework one) (text, hint, searchPrefixText, animatedNavigationIcon, menuItemsAnimated, autoShowKeyboard, useWindowInsetsController, statusBarSpacerEnabled), `MaterialSplitButton`, `TabItem`. SearchBar `strokeColor` falls back to its background shape because Material throws when the theme gives no stroke colour. Not views: `SideSheet` is a behavior (`SideSheetBehavior`, `SideSheetDialog`), and `NavigationBarView` is abstract (use `BottomNavigationView` or `NavigationRailView`).

## SideSheet and navigation bars

`SideSheet` (new layout type, inside a CoordinatorLayout, installs `SideSheetBehavior`): `sheetState` (expanded, hidden), `draggable`, `hideFriction`. `BottomNavigationView` and `NavigationRailView` are the concrete `NavigationBarView` types and take `itemGravity` (top_center, center, start_center) and `menu` (a menu resource reference) on top of the earlier nav attrs. Still not supported: the `paddingTop/Bottom/StartSystemWindowInsets` flags of the rail and the style-resource attrs.

Progress delay edge cases: a view detached during a show wait is made visible and one detached during a hide wait finishes hiding, so a re-attach never finds it stuck; timers are dropped on detach, and a pool reset clears delays and shows the view.


## Style-resource attrs

`shapeAppearance` and `shapeAppearanceOverlay` (`@style/...`) on every Shapeable view (cards, buttons, image views, FAB, chips): the style is resolved through MorphoResources and applied with `ShapeAppearanceModel.builder`. `textAppearance` (`@style/...`) on every TextView via `setTextAppearance`. A bad reference is ignored. A pooled view gets its original shape, text size, colors, typeface, letter spacing, shadow and all-caps back on reset. Tested.


## System window insets

`paddingTopSystemWindowInsets`, `paddingBottomSystemWindowInsets`, `paddingStartSystemWindowInsets`, `paddingEndSystemWindowInsets` on NavigationRailView, BottomNavigationView and every NavigationBarView (`InsetPadding.kt`). The view's own padding is captured once, so repeated inset passes never stack; the start and end sides follow the layout direction. A pooled view gets its padding back and stops listening on reset. Tested.


## Framework containers and widgets added in the registry sweep

RelativeLayout (with `gravity`; child rules through layout params), TableLayout, TableRow, TabWidget, ZoomControls, LinearLayoutCompat (orientation, gravity), ViewAnimator, ViewSwitcher, TextSwitcher, ImageSwitcher, AdapterViewFlipper, StackView, ZoomButton, QuickContactBadge, CheckableImageButton, ExpandableListView, SurfaceView, TextureView, and the ConstraintLayout helpers Group, Flow, Layer, Placeholder. Each inflates to its own class and takes the common view attrs (tested). Per-view extra attributes for them are listed in the sweeps below where they exist; a view with no sweep entry takes only the common ones.


## Attr sweep 1: Slider, RangeSlider, Chip, FAB, MaterialButton, TabLayout

Slider and RangeSlider: centered, continuousModeTickCount, haloColor, haloRadius, thumbElevation, thumbHeight, thumbWidth, thumbStrokeColor, thumbStrokeWidth, thumbTrackGapSize, tickColor, tickColorActive, tickColorInactive, tickRadiusActive, tickRadiusInactive, tickVisible, tickVisibilityMode (autoLimit, autoHide, hidden), trackCornerSize, trackInsideCornerSize, trackIconSize, trackIconActiveColor, trackIconInactiveColor. Chip: chipIconSize, chipIconVisible, closeIconVisible, closeIconTint, checkedIconEnabled, iconStartPadding, iconEndPadding. FloatingActionButton: useCompatPadding, fabCustomSize. MaterialButton: iconPadding, opticalCenterEnabled, toggleCheckedStateOnClick. TabLayout: tabIconTint, tabIndicatorAnimationMode (linear, elastic, fade), tabIndicatorGravity (bottom, center, top, stretch). Each is tested against the view's own getter, and a pooled view gets its original value back on reset. Left out of this batch and covered later: slider `trackIcon*Start/End` drawables, Chip `chipSurfaceColor`, FAB `borderWidth` and `*TranslationZ`, motion-spec attrs (`showMotionSpec` and friends, animator resources), TabLayout `tabMaxWidth`, `tabMinWidth` and `tabPadding*` all arrived in sweeps 8 and 9 below. Still not supported, and why: slider `minTouchTargetSize` and `labelStyle` (style-only, no public setter) and TabLayout text appearances (Material sets those from XML only).


## Registry sweep 2: remaining views

ViewStub (attr `stubLayout`, a layout reference; the stub stays GONE until it has a parent, so it never throws during inflate), MediaController, TabHost, AnalogClock, MotionLayout (a ConstraintLayout; without a motion scene it behaves as one). Optional androidx views are registered by name only when the host app ships them, so Morpho adds no dependency: SlidingPaneLayout, ViewPager, PagerTabStrip, PagerTitleStrip. Not views, so not registered: Carousel (a layout manager for RecyclerView), MaterialDatePicker, MaterialTimePicker and MaterialCalendar (dialogs and fragments), BottomSheetDialog (a dialog), AppCompat internals the framework creates itself (ActionBarContainer, ActionBarContextView, ActionBarOverlayLayout, DialogTitle, ListMenuItemView, ExpandedMenuView, ActionMenuItemView, ActivityChooserView, AlertDialogLayout, ScrollingTabContainerView). The abstract ViewGroup cannot be instantiated, so type `ViewGroup` inflates a FrameLayout (a plain container with children).

## Attr sweep 2: NavigationRailView, BottomAppBar, MaterialCardView, NavigationBarView

NavigationRailView: submenuDividersEnabled, itemSpacing. BottomAppBar: fabCradleMargin, fabCradleRoundedCornerRadius, fabAlignmentModeEndMargin, hideOnScroll. MaterialCardView: cardForegroundColor, checkedIconSize, checkedIconMargin. NavigationBarView (BottomNavigationView and rail): itemPaddingTop, itemPaddingBottom, labelMaxLines, labelFontScalingEnabled, activeIndicatorLabelPadding, iconLabelHorizontalSpacing.

Not added in this batch, with reasons: NavigationRailView contentMarginTop, expandedMaxWidth, expandedMinWidth, headerMarginBottom, scrollingEnabled, and BottomAppBar addElevationShadow, removeEmbeddedFabElevation, NavigationBarView horizontalItemTextAppearance*, itemTextAppearance*, itemActiveIndicatorStyle, measureBottomPaddingFromLabelBaseline have no public setter in Material 1.14.0 (XML-only or style-resource attrs).

## Attr sweep 3: MaterialSwitch, MaterialCheckBox, CollapsingToolbarLayout, TextInputLayout, Toolbar, MaterialAutoCompleteTextView

MaterialSwitch: thumbIconSize, thumbIconTint, trackDecorationTint. MaterialCheckBox: errorShown, errorAccessibilityLabel, buttonIconTint. CollapsingToolbarLayout: expandedTitleMarginStart/Top/End/Bottom, expandedTitleSpacing, titleMaxLines, extraMultilineHeightEnabled, forceApplySystemWindowInsetTop, scrimVisibleHeightTrigger, scrimAnimationDuration. TextInputLayout: minEms, maxEms, hintMaxLines, errorEnabled, helperTextEnabled, startIconMinSize, endIconMinSize. Toolbar: titleMarginStart/Top/End/Bottom, logoDescription, collapseContentDescription. MaterialAutoCompleteTextView: simpleItemSelectedColor.

Not added, with reasons: drawable-valued attrs (thumbIcon, trackDecoration, buttonIcon, errorIconDrawable, passwordToggleDrawable, collapseIcon) need a drawable resource and the layout format has no drawable-reference value type for them; text-appearance and style-resource attrs (counter/error/helper/hint/prefix/suffix/placeholder TextAppearance, collapsed/expanded title and subtitle appearances) have no public setter that takes a style id, or are applied only at inflate time by Material; Toolbar buttonGravity, maxButtonHeight and subtitleTextAppearance and titleMargins have no public setter; popupTheme needs a theme resource; toolbarId and Layout_layout_collapseMode need a view id or are layout params handled by the container.

## Attr sweep 4: progress indicators, MaterialButtonGroup, SwitchCompat

LinearProgressIndicator: trackInnerCornerRadius (Material clamps it to the track thickness), trackStopIndicatorPadding. CircularProgressIndicator: indicatorInset. MaterialButtonGroup: overflowMode (none, menu, wrap). SwitchCompat (morpho-appcompat): switchPadding, switchMinWidth, thumbTextPadding, splitTrack, showText.

Not added, with reasons: indicatorDirectionLinear, indicatorDirectionCircular and the indeterminate animation type attrs are already covered by indicatorDirection and the existing animation attrs; MaterialButtonGroup buttonSizeChange and innerCornerSize need state-list size objects, overflowButtonIcon is a drawable, and layout_overflowIcon and layout_overflowText are per-child layout params; SearchBar startSiblingViewId and endSiblingViewId need a runtime view id; Badge is a BadgeDrawable attached to a menu item or anchor view, not a view, so its attrs have no view to bind to; SwitchCompat thumb, track and switchTextAppearance are drawable or style resources.

## Attr sweep 5: LinearLayout, LinearLayoutCompat, TextView

LinearLayout and LinearLayoutCompat: weightSum, baselineAligned, measureWithLargestChild, dividerPadding, showDividers (names joined with `|`: none, beginning, middle, end, or a number). TextView: autoSizeTextType (none, uniform), autoSizeMinTextSize, autoSizeMaxTextSize, autoSizeStepGranularity (px; each one switches the view to uniform auto-sizing on top of the current values, with 12sp, 112sp and 1px as defaults, in any attr order), firstBaselineToTopHeight, lastBaselineToBottomHeight (Android only changes padding when the value is larger than the font's own metrics), textLocale (a BCP 47 tag such as `ar-EG`).

Not added, with reasons: baselineAlignedChildIndex is now applied on LinearLayout after its children are added (an index with no child behind it is skipped); Android can never set it back, so a view that took it is pooled apart and reused only for a layout that sets the index again and has children enough for the old one. LinearLayoutCompat is covered through the AppCompat set; autoSizePresetSizes is now supported as an inline sp list ("12,14,18") because a layout document cannot name an array resource; drawableTint and the drawable*Compat attrs are drawable-valued; fontVariationSettings and emojiCompatEnabled are applied by the framework at construction.

## Attr sweep 6: NavigationView items

NavigationView: itemHorizontalPadding, itemVerticalPadding, itemIconPadding, itemMaxLines, topInsetScrimEnabled, bottomInsetScrimEnabled, startInsetScrimEnabled, endInsetScrimEnabled, subheaderInsetStart, subheaderInsetEnd.

Not added, with reasons: itemTextAppearance, subheaderTextAppearance, itemShapeAppearance and itemShapeAppearanceOverlay are style resources applied by Material at inflate time (the shape attrs exist as `itemShapeAppearance`); itemShapeInset* and itemShapeFillColor and drawerLayoutCornerSize and subheaderColor have no public setter in Material 1.14.0; the SearchView attrs that matter (queryHint, iconified, submit button, max width) were already supported, and its icon and layout attrs are drawable or layout resources; AppBarLayout liftOnScrollTargetViewId needs a runtime view id and statusBarForeground is a drawable.

## Attr sweep 7: drawable and text-appearance attrs through workarounds

The layout format has no drawable value type, but a `@drawable/name` (or `@android:drawable/name`) reference is kept as text and resolved with the view's own context when it is applied, the same way style references already work. This made these attrs supported:

- Drawable references: MaterialSwitch thumbIcon and trackDecoration, MaterialCheckBox buttonIcon, TextInputLayout errorIconDrawable, Toolbar collapseIcon, AppBarLayout statusBarForeground, MaterialButtonGroup overflowButtonIcon, SwitchCompat thumb and track (morpho-appcompat).
- Text appearance references (`@style/Name`): NavigationBarView itemTextAppearanceActive, itemTextAppearanceInactive, horizontalItemTextAppearanceActive and horizontalItemTextAppearanceInactive; NavigationView itemTextAppearance; TextInputLayout placeholder, error, helperText, hint, counter, counterOverflow, prefix and suffix text appearances; CollapsingToolbarLayout collapsed and expanded title and subtitle text appearances; Toolbar titleTextAppearance and subtitleTextAppearance.

A reference that does not resolve is skipped without a crash. The framework offers no getter for most text appearances, so a reset puts back the widget's default style appearance, read from the theme the same way the widget's own constructor does (see `UnrestorableAttrPoolTest`). Where a getter exists (placeholder and the four navigation bar appearances), the tests check the applied value.

## Attr sweep 8: attrs that turned out to have a public API, and tab sizing

Re-checking the skipped list against Material 1.14.0 found public setters that sweep 2 had missed: NavigationRailView itemMinHeight, collapsedItemMinHeight, expandedItemMinHeight and BottomAppBar fabCradleVerticalOffset are now supported.

TabLayout tabPaddingStart, tabPaddingTop, tabPaddingEnd, tabPaddingBottom, tabPadding and tabMinWidth have no setter, so they are applied to each tab's own view (the same thing Material does with them). The values are kept on the TabLayout and applied again after the tab children are added, so attr order and child order do not matter.

Still out, with exact reasons (checked with javap on the 1.14.0 aar): TabLayout tabMaxWidth is now supported through `MorphoTabLayout` (see `docs/COVERAGE.md`);  NavigationRailView contentMarginTop, headerMarginBottom and scrollingEnabled are private final fields read at construction (expandedMinWidth and expandedMaxWidth are now applied to the expanded rail as width bounds); BottomAppBar addElevationShadow and removeEmbeddedFabElevation are private final fields read at construction; NavigationView drawerLayoutCornerSize is a private field with no setter, and itemShapeInset* and itemShapeFillColor exist only inside the generated default item background (use itemBackground to replace it); NavigationBarView measureBottomPaddingFromLabelBaseline is read at construction. Reflection was not shipped for these: a private final field changed after construction is not re-read by the view, and a renamed field in a minified app would silently stop working, so there is no change that is both safe and effective.

## Attr sweep 15: FAB borderWidth

FloatingActionButton `borderWidth` (the old design-library ring at the FAB edge). Modern Material exposes no setter, so Morpho draws it: a transparent MaterialShapeDrawable in the FAB's own shape appearance, stroked in the FAB's ripple colour (the legacy border colour), set as the view foreground inside an InsetDrawable. A stroke paints centered on the shape edge, so an un-inset ring would lie half outside the view outline and get no elevation shadow; insetting by half the stroke puts the ring's outer edge exactly on the shape edge, so the shadow the FAB casts covers the whole ring, like the legacy border. A pooled reset restores the previous foreground. The Compose path draws the same ring with a border modifier in the theme outline colour (Compose's border is already inset by half its width, so it sits inside the silhouette too). The exact visual is device-only, unverified on the JVM beyond drawable structure.

## Attr sweep 14: state description, IME options and line breaking

Every view now reads stateDescription (API 30 and up). Every TextView reads privateImeOptions, lineBreakStyle and lineBreakWordStyle (API 33 and up for the two line-break attrs, which take none, simple, highquality or balanced, and none or phrase). Below the API level that added one, it is ignored instead of failing. A pooled view goes back to the value it was created with.

## Attr sweep 13: content capture, pane titles and touchscreen focus

Every view now reads importantForContentCapture (API 29 and up), autoHandwritingEnabled (API 33 and up) and accessibilityPaneTitle (API 28 and up), and every ViewGroup reads touchscreenBlocksFocus. Below the API level that added one, it is ignored instead of failing. A pooled view goes back to the value it was created with.

## Attr sweep 12: TextView highlight and link colors

Every TextView now reads: highlightColor and linkTextColor. A pooled view goes back to the value it was created with.

## Attr sweep 11: TextView link, freeze and font padding flags

Every TextView now reads: linksClickable, freezesText and includeFontPadding. A pooled view goes back to the value it was created with.

## Attr sweep 10: View scroll indicators, fading edges, save and touch flags

Every View now reads: scrollIndicators (`none`, `top`, `bottom`, `left`, `right`, `start`, `end`, API 23 and up), fadingEdgeLength, requiresFadingEdge (`none`, `horizontal`, `vertical`), contextClickable (API 23 and up), saveEnabled and filterTouchesWhenObscured. A pooled view goes back to the value it was created with.

## Attr sweep 9: View scrollbars, live region, dark mode

Every View now reads: fadeScrollbars, scrollbarSize, scrollbarDefaultDelayBeforeFade, verticalScrollbarPosition (`default`, `left`, `right`), accessibilityLiveRegion (`none`, `polite`, `assertive`), isScrollContainer, forceDarkAllowed (API 29 and up) and defaultFocusHighlightEnabled (API 26 and up). A pooled view goes back to the value it was created with.

Limit: Android reports isScrollContainer as true only while the view is attached to a window, so a pooled view that was never attached restores it as false.

## Resources from any package

`@type/name`, `@android:type/name` and `@some.library.pkg:type/name` all resolve. An explicit package is tried first, then the app package (library resources are merged into it at build time), then `MorphoResources.lookup`. `@android:` never goes to the lookup. Theme attributes work too: `?attr/name`, `?android:attr/name`, `?pkg:name`, `?name` (read from the current theme, never cached). Resource ids are cached per reference after the first hit. No deprecated API is used.

Compose uses the same lookup: `@string/`, `@dimen/`, `@integer/`, `@bool/` values are resolved before mapping, and colors, images and shape styles accept `@pkg:type/name` and theme attrs. Compose depends only on morpho-core, not on morpho-xml.

### Resource id table from R.txt

The Gradle plugin reads the app's merged `R.txt` (the app's own resources and every library's) and generates `MorphoResources` with a `table`. Register it once at startup: `com.morpho.core.render.MorphoResources.register(MorphoResources.table)`. Ids then come from two hash reads, with no `Resources.getIdentifier`. The old generator that scanned only the project's `res/values` files is gone, and so are the `resDir` and `rPackageName` plugin options.
`@android:` resources are not in R.txt, so the plugin also reads the compile SDK's `platforms/android-NN/data/res/values/public-final.xml` (every public framework resource with its fixed id, about 3,300) and puts them in the same table under `android:<type>`. Without that file (no SDK data found) about 80 common ids are built in as constants. `MorphoResources.strict = true` turns `getIdentifier` off for everything: a name in none of the tables resolves to 0. With strict off, an unknown name falls back to one cached `getIdentifier` call.
Lookup speed (Robolectric JVM, 1000 names): `getIdentifier` 386.8 us, table 44.4 us. Device numbers differ; the table has no Resources call at all.

Sweep 9: Slider and RangeSlider trackIconActiveStart/End and trackIconInactiveStart/End; FloatingActionButton compatPressedTranslationZ, compatHoveredFocusedTranslationZ; FloatingActionButton and Chip showMotionSpec, hideMotionSpec. Chip chipSurfaceColor: the field is private in ChipDrawable and the drawable cannot be subclassed, so Morpho layers the surface colour under chipBackgroundColor (what Material draws) and sets the result as the background colour, per state (enabled, pressed, checked, selected, disabled). It is the same picture; Material's elevation overlay applies to the combined colour. TabLayout tabPadding* and tabMinWidth were already supported per tab view (`TabSizing`), and tabMaxWidth now works through `MorphoTabLayout`.

Named fragments (`Fragment` nodes and `FragmentContainerView` with a `name`): the class named in the layout is created with the activity's FragmentFactory when the host calls `Morpho.attachFragments`. Use this only for layouts the host app controls (bundled or signed). A layout from a server or another untrusted source can name any Fragment class in the app, so do not call `attachFragments` on such a layout unless the host app first checks the named classes against its own allow-list. Morpho does not filter the names itself yet; existing behavior is unchanged.


Progress indicator `showDelay` and `minHideDelay` work on both paths. Material keeps them private, so Morpho times them itself: the View path in `ProgressDelays`, the Compose path in `RenderProgress` (the bar appears `showDelay` ms after it is first shown, and a `visibility="gone"` update waits until it has been up `minHideDelay` ms). Compose covers `gone`; an `invisible` update is not delayed.

AutoCompleteTextView and MultiAutoCompleteTextView (Compose): suggestions come from `simpleItems` or `entries` (a comma list or an `@array/` reference), or from a runtime provider. Provide `LocalMorphoSuggestions` as a map from the node id to `(String) -> List<String>`; the function gets the text being completed and returns what to show, so it can read state or a live source. `completionThreshold` (default 2) sets how many characters open the popup.
