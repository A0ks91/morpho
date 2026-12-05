# Coverage list

Checked against the registry golden (`app/src/test/resources/registry.txt`, pinned by `RegistrySnapshotTest`) and the attribute name table in `MorphoAttributes`. `CoverageDocTest` fails when this table and the golden disagree, so edit both together.

Per-view attribute table (generated from the adapters, kept in step by a test): `docs/COVERAGE_ATTRS.md`.

Every registered view type is created by its own adapter and covered by a test that checks the inflated class (`FamilyWidgetsTest` and the registry snapshot). Unknown types never crash: they become a plain container (View path) or draw nothing (Compose path).

## View types (168)

### Android framework (64)

| Type | Adapter | Class |
|------|---------|-------|
| AdapterViewFlipper | SimpleViewAdapter | `android.widget.AdapterViewFlipper` |
| AnalogClock | SimpleViewAdapter | `android.widget.AnalogClock` |
| AppCompatEditText | TextWidgetAdapter | `android.widget.EditText` |
| AutoCompleteTextView | AutoCompleteAdapter | `android.widget.AutoCompleteTextView` |
| Button | ButtonAdapter | `android.widget.Button` |
| CalendarView | CalendarViewAdapter | `android.widget.CalendarView` |
| CheckBox | TextWidgetAdapter | `android.widget.CheckBox` |
| CheckedTextView | TextWidgetAdapter | `android.widget.CheckedTextView` |
| Chronometer | TextWidgetAdapter | `android.widget.Chronometer` |
| ComposeView | ComposeViewAdapter | `android.widget.FrameLayout` |
| DatePicker | DatePickerAdapter | `android.widget.DatePicker` |
| DialerFilter | SubclassAdapter | `android.widget.DialerFilter` |
| EditText | TextWidgetAdapter | `android.widget.EditText` |
| ExpandableListView | SubclassAdapter | `android.widget.ExpandableListView` |
| FrameLayout | FrameLayoutAdapter | `android.widget.FrameLayout` |
| GLSurfaceView | SimpleViewAdapter | `android.opengl.GLSurfaceView` |
| GestureOverlayView | SubclassAdapter | `android.gesture.GestureOverlayView` |
| GridLayout | GridLayoutAdapter | `android.widget.GridLayout` |
| GridView | GridViewAdapter | `android.widget.GridView` |
| HorizontalScrollView | HorizontalScrollViewAdapter | `android.widget.HorizontalScrollView` |
| ImageButton | ImageButtonAdapter | `android.widget.ImageButton` |
| ImageSwitcher | SubclassAdapter | `android.widget.ImageSwitcher` |
| ImageView | ImageViewAdapter | `android.widget.ImageView` |
| LinearLayout | LinearLayoutAdapter | `android.widget.LinearLayout` |
| ListView | ListViewAdapter | `android.widget.ListView` |
| MediaController | SubclassAdapter | `android.widget.MediaController` |
| MultiAutoCompleteTextView | SubclassAdapter | `android.widget.MultiAutoCompleteTextView` |
| NumberPicker | NumberPickerAdapter | `android.widget.NumberPicker` |
| ProgressBar | ProgressBarAdapter | `android.widget.ProgressBar` |
| QuickContactBadge | SubclassAdapter | `android.widget.QuickContactBadge` |
| RadioButton | TextWidgetAdapter | `android.widget.RadioButton` |
| RadioGroup | RadioGroupAdapter | `android.widget.RadioGroup` |
| RatingBar | RatingBarAdapter | `android.widget.RatingBar` |
| RelativeLayout | RelativeLayoutAdapter | `android.widget.RelativeLayout` |
| ScrollView | ScrollViewAdapter | `android.widget.ScrollView` |
| SearchView | SearchViewAdapter | `android.widget.SearchView` |
| SeekBar | SeekBarAdapter | `android.widget.SeekBar` |
| Space | SimpleViewAdapter | `android.widget.Space` |
| Spinner | SimpleViewAdapter | `android.widget.Spinner` |
| StackView | SimpleViewAdapter | `android.widget.StackView` |
| SurfaceView | SimpleViewAdapter | `android.view.SurfaceView` |
| Switch | TextWidgetAdapter | `android.widget.Switch` |
| TabHost | SubclassAdapter | `android.widget.TabHost` |
| TabWidget | SubclassAdapter | `android.widget.TabWidget` |
| TableLayout | SubclassAdapter | `android.widget.TableLayout` |
| TableRow | SubclassAdapter | `android.widget.TableRow` |
| TwoLineListItem | SubclassAdapter | `android.widget.TwoLineListItem` |
| TextClock | TextWidgetAdapter | `android.widget.TextClock` |
| TextInputEditText | TextWidgetAdapter | `android.widget.EditText` |
| TextSwitcher | SubclassAdapter | `android.widget.TextSwitcher` |
| TextView | TextViewAdapter | `android.widget.TextView` |
| TextureView | SimpleViewAdapter | `android.view.TextureView` |
| TimePicker | TimePickerAdapter | `android.widget.TimePicker` |
| ToggleButton | TextWidgetAdapter | `android.widget.ToggleButton` |
| VideoView | VideoViewAdapter | `android.widget.VideoView` |
| View | SimpleViewAdapter | `android.view.View` |
| ViewAnimator | SubclassAdapter | `android.widget.ViewAnimator` |
| ViewFlipper | SimpleViewAdapter | `android.widget.ViewFlipper` |
| ViewGroup | FrameLayoutAdapter | `android.widget.FrameLayout` |
| ViewStub | SimpleViewAdapter | `android.view.ViewStub` |
| ViewSwitcher | SubclassAdapter | `android.widget.ViewSwitcher` |
| WebView | WebViewAdapter | `android.webkit.WebView` |
| ZoomButton | SubclassAdapter | `android.widget.ZoomButton` |
| ZoomControls | SubclassAdapter | `android.widget.ZoomControls` |

### AppCompat (32)

| Type | Adapter | Class |
|------|---------|-------|
| ActionBarContainer | SubclassAdapter | `androidx.appcompat.widget.ActionBarContainer` |
| ActionBarContextView | SimpleViewAdapter | `androidx.appcompat.widget.ActionBarContextView` |
| ActionBarOverlayLayout | SimpleViewAdapter | `androidx.appcompat.widget.ActionBarOverlayLayout` |
| ActionMenuItemView | TextWidgetAdapter | `androidx.appcompat.view.menu.ActionMenuItemView` |
| ActionMenuView | SimpleViewAdapter | `androidx.appcompat.widget.ActionMenuView` |
| ActivityChooserView | SimpleViewAdapter | `androidx.appcompat.widget.ActivityChooserView` |
| AlertDialogLayout | SubclassAdapter | `androidx.appcompat.widget.AlertDialogLayout` |
| AppCompatAutoCompleteTextView | SubclassAdapter | `androidx.appcompat.widget.AppCompatAutoCompleteTextView` |
| AppCompatButton | SubclassAdapter | `androidx.appcompat.widget.AppCompatButton` |
| AppCompatCheckBox | TextWidgetAdapter | `androidx.appcompat.widget.AppCompatCheckBox` |
| AppCompatCheckedTextView | TextWidgetAdapter | `androidx.appcompat.widget.AppCompatCheckedTextView` |
| AppCompatImageButton | SubclassAdapter | `androidx.appcompat.widget.AppCompatImageButton` |
| AppCompatImageView | SubclassAdapter | `androidx.appcompat.widget.AppCompatImageView` |
| AppCompatMultiAutoCompleteTextView | SubclassAdapter | `androidx.appcompat.widget.AppCompatMultiAutoCompleteTextView` |
| AppCompatRadioButton | TextWidgetAdapter | `androidx.appcompat.widget.AppCompatRadioButton` |
| AppCompatRatingBar | SubclassAdapter | `androidx.appcompat.widget.AppCompatRatingBar` |
| AppCompatSeekBar | SubclassAdapter | `androidx.appcompat.widget.AppCompatSeekBar` |
| AppCompatSpinner | SimpleViewAdapter | `androidx.appcompat.widget.AppCompatSpinner` |
| AppCompatTextView | TextWidgetAdapter | `androidx.appcompat.widget.AppCompatTextView` |
| AppCompatToggleButton | TextWidgetAdapter | `androidx.appcompat.widget.AppCompatToggleButton` |
| ButtonBarLayout | SubclassAdapter | `androidx.appcompat.widget.ButtonBarLayout` |
| ContentFrameLayout | SubclassAdapter | `androidx.appcompat.widget.ContentFrameLayout` |
| DialogTitle | TextWidgetAdapter | `androidx.appcompat.widget.DialogTitle` |
| ExpandedMenuView | SubclassAdapter | `androidx.appcompat.view.menu.ExpandedMenuView` |
| FitWindowsFrameLayout | SubclassAdapter | `androidx.appcompat.widget.FitWindowsFrameLayout` |
| FitWindowsLinearLayout | SubclassAdapter | `androidx.appcompat.widget.FitWindowsLinearLayout` |
| LinearLayoutCompat | LinearLayoutCompatAdapter | `androidx.appcompat.widget.LinearLayoutCompat` |
| ListMenuItemView | SubclassAdapter | `androidx.appcompat.view.menu.ListMenuItemView` |
| ScrollingTabContainerView | SubclassAdapter | `androidx.appcompat.widget.ScrollingTabContainerView` |
| SwitchCompat | SwitchCompatAdapter | `androidx.appcompat.widget.SwitchCompat` |
| Toolbar | ToolbarAdapter | `androidx.appcompat.widget.Toolbar` |
| AppCompatToolbar | ToolbarAdapter | `androidx.appcompat.widget.Toolbar` |

### Material (46)

| Type | Adapter | Class |
|------|---------|-------|
| AppBarLayout | SubclassAdapter | `com.google.android.material.appbar.AppBarLayout` |
| BottomAppBar | SubclassAdapter | `com.google.android.material.bottomappbar.BottomAppBar` |
| BottomNavigationView | BottomNavigationViewAdapter | `com.google.android.material.bottomnavigation.BottomNavigationView` |
| BottomSheetDragHandleView | SubclassAdapter | `com.google.android.material.bottomsheet.BottomSheetDragHandleView` |
| CheckableImageButton | SubclassAdapter | `com.google.android.material.internal.CheckableImageButton` |
| Chip | ChipAdapter | `com.google.android.material.chip.Chip` |
| ChipGroup | ChipGroupAdapter | `com.google.android.material.chip.ChipGroup` |
| CircularRevealCardView | SubclassAdapter | `com.google.android.material.circularreveal.cardview.CircularRevealCardView` |
| CircularRevealCoordinatorLayout | SubclassAdapter | `com.google.android.material.circularreveal.coordinatorlayout.CircularRevealCoordinatorLayout` |
| CircularRevealFrameLayout | SubclassAdapter | `com.google.android.material.circularreveal.CircularRevealFrameLayout` |
| CircularRevealGridLayout | SubclassAdapter | `com.google.android.material.circularreveal.CircularRevealGridLayout` |
| CircularRevealLinearLayout | SubclassAdapter | `com.google.android.material.circularreveal.CircularRevealLinearLayout` |
| CircularRevealRelativeLayout | SubclassAdapter | `com.google.android.material.circularreveal.CircularRevealRelativeLayout` |
| CollapsingToolbarLayout | SubclassAdapter | `com.google.android.material.appbar.CollapsingToolbarLayout` |
| DockedToolbarLayout | SubclassAdapter | `com.google.android.material.dockedtoolbar.DockedToolbarLayout` |
| ExtendedFloatingActionButton | ExtendedFloatingActionButtonAdapter | `com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton` |
| FloatingActionButton | SubclassAdapter | `com.google.android.material.floatingactionbutton.FloatingActionButton` |
| FloatingToolbarLayout | SubclassAdapter | `com.google.android.material.floatingtoolbar.FloatingToolbarLayout` |
| ListItemCardView | SubclassAdapter | `com.google.android.material.listitem.ListItemCardView` |
| ListItemLayout | SubclassAdapter | `com.google.android.material.listitem.ListItemLayout` |
| ListItemRevealLayout | SimpleViewAdapter | `com.google.android.material.listitem.ListItemRevealLayout` |
| LoadingIndicator | SimpleViewAdapter | `com.google.android.material.loadingindicator.LoadingIndicator` |
| MaskableFrameLayout | SubclassAdapter | `com.google.android.material.carousel.MaskableFrameLayout` |
| MaterialAutoCompleteTextView | SubclassAdapter | `com.google.android.material.textfield.MaterialAutoCompleteTextView` |
| MaterialButton | MaterialButtonAdapter | `com.google.android.material.button.MaterialButton` |
| MaterialButtonGroup | ButtonGroupAdapter | `com.google.android.material.button.MaterialButtonGroup` |
| MaterialButtonToggleGroup | ButtonGroupAdapter | `com.google.android.material.button.MaterialButtonToggleGroup` |
| MaterialCardView | SubclassAdapter | `com.google.android.material.card.MaterialCardView` |
| MaterialCheckBox | TextWidgetAdapter | `com.google.android.material.checkbox.MaterialCheckBox` |
| MaterialDivider | SimpleViewAdapter | `com.google.android.material.divider.MaterialDivider` |
| MaterialRadioButton | TextWidgetAdapter | `com.google.android.material.radiobutton.MaterialRadioButton` |
| MaterialSearchView | SubclassAdapter | `com.google.android.material.search.SearchView` |
| MaterialSplitButton | ButtonGroupAdapter | `com.google.android.material.button.MaterialSplitButton` |
| MaterialSwitch | SubclassAdapter | `com.google.android.material.materialswitch.MaterialSwitch` |
| MaterialTextView | TextWidgetAdapter | `com.google.android.material.textview.MaterialTextView` |
| MaterialToolbar | SubclassAdapter | `com.google.android.material.appbar.MaterialToolbar` |
| NavigationRailView | NavigationRailViewAdapter | `com.google.android.material.navigationrail.NavigationRailView` |
| NavigationView | NavigationViewAdapter | `com.google.android.material.navigation.NavigationView` |
| OverflowLinearLayout | SubclassAdapter | `com.google.android.material.overflow.OverflowLinearLayout` |
| RangeSlider | RangeSliderAdapter | `com.google.android.material.slider.RangeSlider` |
| SearchBar | SubclassAdapter | `com.google.android.material.search.SearchBar` |
| ShapeableImageView | SubclassAdapter | `com.google.android.material.imageview.ShapeableImageView` |
| Slider | SliderAdapter | `com.google.android.material.slider.Slider` |
| TabItem | SimpleViewAdapter | `com.google.android.material.tabs.TabItem` |
| TabLayout | TabLayoutAdapter | `com.google.android.material.tabs.TabLayout` |
| TextInputLayout | TextInputLayoutAdapter | `com.google.android.material.textfield.TextInputLayout` |

### Other libraries and Morpho (26)

| Type | Adapter | Class |
|------|---------|-------|
| Barrier | BarrierAdapter | `androidx.constraintlayout.widget.Barrier` |
| BottomSheet | BottomSheetAdapter | `com.morpho.view.adapter.MorphoBottomSheet` |
| FragmentContainerView | SubclassAdapter | `androidx.fragment.app.FragmentContainerView` |
| CardView | CardViewAdapter | `androidx.cardview.widget.CardView` |
| CircularProgressIndicator | SubclassAdapter | `com.morpho.view.adapter.DelayedCircularProgress` |
| ConstraintLayout | ConstraintLayoutAdapter | `androidx.constraintlayout.widget.ConstraintLayout` |
| CoordinatorLayout | CoordinatorLayoutAdapter | `androidx.coordinatorlayout.widget.CoordinatorLayout` |
| DrawerLayout | DrawerLayoutAdapter | `androidx.drawerlayout.widget.DrawerLayout` |
| FlexboxLayout | FlexboxLayoutAdapter | `com.google.android.flexbox.FlexboxLayout` |
| Flow | SimpleViewAdapter | `androidx.constraintlayout.helper.widget.Flow` |
| Group | SimpleViewAdapter | `androidx.constraintlayout.widget.Group` |
| Guideline | SimpleViewAdapter | `androidx.constraintlayout.widget.Guideline` |
| Layer | SimpleViewAdapter | `androidx.constraintlayout.helper.widget.Layer` |
| LinearProgressIndicator | SubclassAdapter | `com.morpho.view.adapter.DelayedLinearProgress` |
| MorphoOptimizedViewGroup | MorphoOptimizedViewGroupAdapter | `com.morpho.core.view.MorphoOptimizedViewGroup` |
| MotionLayout | SubclassAdapter | `androidx.constraintlayout.motion.widget.MotionLayout` |
| NestedScrollView | NestedScrollViewAdapter | `androidx.core.widget.NestedScrollView` |
| PagerTabStrip | SimpleViewAdapter | `androidx.viewpager.widget.PagerTabStrip` |
| PagerTitleStrip | SimpleViewAdapter | `androidx.viewpager.widget.PagerTitleStrip` |
| Placeholder | SimpleViewAdapter | `androidx.constraintlayout.widget.Placeholder` |
| RecyclerView | RecyclerViewAdapter | `androidx.recyclerview.widget.RecyclerView` |
| SideSheet | SideSheetAdapter | `com.morpho.view.adapter.MorphoSideSheet` |
| Snackbar | SnackbarAdapter | `com.morpho.view.adapter.MorphoSnackbar` |
| SwipeRefreshLayout | SwipeRefreshLayoutAdapter | `androidx.swiperefreshlayout.widget.SwipeRefreshLayout` |
| ViewPager | SimpleViewAdapter | `androidx.viewpager.widget.ViewPager` |
| ViewPager2 | ViewPager2Adapter | `androidx.viewpager2.widget.ViewPager2` |

## Material versions and package-private access

Built and tested (unit tests) against Material 1.14.0 (`gradle/libs.versions.toml`). Other versions were checked by reading their classes with javap, not by running the tests:

- `TabLayout.getTabMaxWidth()` (package-private, `int`, no arguments) has the same signature in 1.9.0, 1.10.0, 1.11.0, 1.12.0, 1.13.0 and 1.14.0, so `MorphoTabLayout` (`tabMaxWidth`) lines up on all of them. On a version without the method the override is never called, so the attr is ignored and nothing crashes.
- Slider and RangeSlider rows (`BaseSliderRows.kt`) use `BaseSlider` members that exist only from Material 1.13.0 (a string check of the 1.11, 1.12, 1.13 and 1.14 class files shows `setCentered`, `setTickVisibilityMode`, `setTrackCornerSize`, the track icon setters and `setContinuousModeTickCount` are missing before 1.13; `setThumbHeight`/`setThumbWidth` are missing in 1.11). Every attribute row now skips itself when the library lacks a member it calls (`FamilyAttr` catches the `LinkageError`, drops that row for good and keeps the rest of the view), so an older Material should lose only those attributes. This is checked by a unit test that simulates a missing member (`FamilyAttrsTest.rowWithMissingLibraryMemberIsSkipped`), **not** by running the suite on Material 1.12: the app test sources use 1.13 members and do not compile against it. Until that is run on a device or a 1.12 app, **1.13.0 stays the tested minimum**.
- Chip `chipSurfaceColor` uses only public API (`chipBackgroundColor`, `MaterialColors.layer`), so it has no version limit.
- R8: run with the R8 in the Android command-line tools on Morpho plus Material (full mode, shrink and rename), with and without `morpho-material/consumer-rules.pro`. Both runs kept `MorphoTabLayout` and its `getTabMaxWidth()` override matched to the renamed Material method, in the same package. So the override survived minification in both runs; the rules in `consumer-rules.pro` pin the names anyway. This was an R8 run on the class files, not a full app build or a device.

## Not supported, with reasons

## Not supported, with reasons

Checked with javap against the Material 1.14.0 aar. Reflection was not shipped for any of these: a private final field changed after construction is not re-read by the view, and a renamed field in a minified app would silently stop working.

| View | Attribute or feature | Reason |
|------|----------------------|--------|
| NavigationRailView | contentMarginTop, headerMarginBottom, expandedMinWidth, expandedMaxWidth, scrollingEnabled | private final fields read at construction |
| BottomAppBar | addElevationShadow, removeEmbeddedFabElevation | private final fields read at construction |
| NavigationView | drawerLayoutCornerSize | private field, no setter |
| NavigationView | itemShapeInsetStart/End/Top/Bottom, itemShapeFillColor | exist only inside the generated default item background (use itemBackground instead) |
| NavigationBarView | measureBottomPaddingFromLabelBaseline | read at construction |
| Progress indicators | indicatorDirectionLinear, indicatorDirectionCircular, animation type attrs | already covered by indicatorDirection and the existing animation attrs |
| MaterialButtonGroup | buttonSizeChange, innerCornerSize | need state-list size objects |
| MaterialButtonGroup | overflowButtonIcon | a drawable |
| MaterialButtonGroup | layout_overflowIcon, layout_overflowText | per-child layout params |
| SearchBar | startSiblingViewId, endSiblingViewId | need a runtime view id |
| Badge | all | a BadgeDrawable attached to a menu item or anchor view, not a view, so no view to bind to |
| SwitchCompat | thumb, track, switchTextAppearance | drawable or style resources (see sweep 7 in `docs/SUPPORTED.md` for the reference-based workarounds that were added) |

Compose path: only the types in "Views, native Compose path" in `docs/SUPPORTED.md` draw natively. The rest are skipped there; use `MorphoLayout` to host real Views.

## Attribute names (646)

Names accepted in layouts (JSON, MorphoML, XML). Which view uses which attribute is defined by its adapter rows; each row is tested against the view's own getter.

`actionText`, `activeIndicatorLabelPadding`, `adjustViewBounds`, `alignContent`, `alignItems`, `alignSelf`, `alpha`, `animateLayoutChanges`, `animated`, `animatedNavigationIcon`, `autoLink`, `autoShowKeyboard`, `autoSizeMaxTextSize`, `autoSizeMinTextSize`, `autoSizeStepGranularity`, `autoSizeTextType`, `autoplay`, `background`, `backgroundChecked`, `backgroundDisabled`, `backgroundFocused`, `backgroundPressed`, `backgroundSelected`, `backgroundTint`, `backgroundTintList`, `backgroundTintMode`, `barrierDirection`, `baselineAligned`, `bottomInsetScrimEnabled`, `boxBackgroundColor`, `boxBackgroundMode`, `boxCornerRadiusBottomEnd`, `boxCornerRadiusBottomStart`, `boxCornerRadiusTopEnd`, `boxCornerRadiusTopStart`, `boxStrokeColor`, `boxStrokeErrorColor`, `boxStrokeWidth`, `boxStrokeWidthFocused`, `buttonIcon`, `buttonIconTint`, `buttonIconTintMode`, `buttonTint`, `buttonTintMode`, `cacheLayer`, `cardBackgroundColor`, `cardCheckable`, `cardCornerRadius`, `cardElevation`, `cardForegroundColor`, `cardMaxElevation`, `cardPreventCornerOverlap`, `cardRippleColor`, `cardStrokeColor`, `cardStrokeWidth`, `cardUseCompatPadding`, `centered`, `checkMarkTintMode`, `checkable`, `checked`, `checkedIcon`, `checkedIconEnabled`, `checkedIconGravity`, `checkedIconMargin`, `checkedIconSize`, `checkedIconTint`, `checkedIconVisible`, `checkedState`, `chipBackgroundColor`, `chipCornerRadius`, `chipEndPadding`, `chipGroupSingleLine`, `chipIcon`, `chipIconEnabled`, `chipIconSize`, `chipIconTint`, `chipIconVisible`, `chipMinHeight`, `chipMinTouchTargetSize`, `chipSpacing`, `chipSpacingHorizontal`, `chipSpacingVertical`, `chipStartPadding`, `chipStrokeColor`, `chipStrokeWidth`, `chipText`, `choiceMode`, `clickable`, `clipChildren`, `clipToPadding`, `closeIcon`, `closeIconEnabled`, `closeIconEndPadding`, `closeIconSize`, `closeIconStartPadding`, `closeIconTint`, `closeIconVisible`, `collapseContentDescription`, `collapseIcon`, `collapsedItemMinHeight`, `collapsedSubtitleTextAppearance`, `collapsedTitleGravity`, `collapsedTitleTextAppearance`, `collapsedTitleTextColor`, `collapsedTitleTextSize`, `colorScheme`, `columnWidth`, `completionHint`, `completionThreshold`, `constrainBaselineToBaseline`, `constrainBottomToBottom`, `constrainBottomToTop`, `constrainDimensionRatio`, `constrainEndToEnd`, `constrainEndToStart`, `constrainHeight`, `constrainHeightPercent`, `constrainHorizontalBias`, `constrainHorizontalChainStyle`, `constrainLeftToLeft`, `constrainLeftToRight`, `constrainRightToLeft`, `constrainRightToRight`, `constrainStartToEnd`, `constrainStartToStart`, `constrainTopToBottom`, `constrainTopToTop`, `constrainVerticalBias`, `constrainVerticalChainStyle`, `constrainWidth`, `constrainWidthPercent`, `contentDescription`, `contentInsetEnd`, `contentInsetEndWithActions`, `contentInsetLeft`, `contentInsetRight`, `contentInsetStart`, `contentInsetStartWithNavigation`, `contentPadding`, `contentPaddingBottom`, `contentPaddingEnd`, `contentPaddingLeft`, `contentPaddingRight`, `contentPaddingStart`, `contentPaddingTop`, `contentScrim`, `continuousModeTickCount`, `cornerRadius`, `counterEnabled`, `counterMaxLength`, `counterOverflowTextAppearance`, `counterOverflowTextColor`, `counterTextAppearance`, `counterTextColor`, `cropToPadding`, `cursorColor`, `cursorErrorColor`, `cursorVisible`, `date`, `defaultScrollFlagsEnabled`, `descendantFocusability`, `distanceToTrigger`, `dividerHeight`, `dividerInsetEnd`, `dividerInsetStart`, `dividerPadding`, `domStorageEnabled`, `draggable`, `drawableBottom`, `drawableEnd`, `drawableLeft`, `drawablePadding`, `drawableRight`, `drawableStart`, `drawableTintMode`, `drawableTop`, `drawerElevation`, `drawerLockMode`, `dropDownHorizontalOffset`, `dropDownVerticalOffset`, `dropDownWidth`, `duration`, `editable`, `elevation`, `elevationOverlayEnabled`, `ellipsize`, `enabled`, `endIconCheckable`, `endIconContentDescription`, `endIconDrawable`, `endIconMinSize`, `endIconMode`, `endIconScaleType`, `endIconTint`, `endIconTintMode`, `endInsetScrimEnabled`, `ensureMinTouchTargetSize`, `entries`, `errorAccessibilityLabel`, `errorContentDescription`, `errorEnabled`, `errorIconDrawable`, `errorIconTint`, `errorIconTintMode`, `errorShown`, `errorText`, `errorTextAppearance`, `errorTextColor`, `expanded`, `expandedHintEnabled`, `expandedItemMinHeight`, `expandedSubtitleTextAppearance`, `expandedTitleGravity`, `expandedTitleMarginBottom`, `expandedTitleMarginEnd`, `expandedTitleMarginStart`, `expandedTitleMarginTop`, `expandedTitleSpacing`, `expandedTitleTextAppearance`, `expandedTitleTextColor`, `expandedTitleTextSize`, `extraMultilineHeightEnabled`, `fabAlignmentMode`, `fabAlignmentModeEndMargin`, `fabAnchorMode`, `fabAnimationMode`, `fabCradleMargin`, `fabCradleRoundedCornerRadius`, `fabCradleVerticalOffset`, `fabCustomSize`, `fabSize`, `fastScrollEnabled`, `fillViewport`, `firstBaselineToTopHeight`, `firstDayOfWeek`, `fitsSystemWindows`, `flexBasisPercent`, `flexDirection`, `flexGrow`, `flexShrink`, `flexWrap`, `focusable`, `focusableInTouchMode`, `fontFamily`, `forceApplySystemWindowInsetTop`, `foreground`, `gradient`, `gravity`, `gridAlignmentMode`, `gridColumnCount`, `gridRowCount`, `haloColor`, `haloRadius`, `hapticFeedbackEnabled`, `hasFixedSize`, `headerLayout`, `helperText`, `helperTextEnabled`, `helperTextTextAppearance`, `helperTextTextColor`, `hideAnimationBehavior`, `hideFriction`, `hideOnScroll`, `hideable`, `hint`, `hintAnimationEnabled`, `hintEnabled`, `hintMaxLines`, `hintTextAppearance`, `hintTextColor`, `horizontalItemTextAppearanceActive`, `horizontalItemTextAppearanceInactive`, `horizontalScrollbarEnabled`, `horizontalSpacing`, `html`, `icon`, `iconEndPadding`, `iconGravity`, `iconLabelHorizontalSpacing`, `iconPadding`, `iconSize`, `iconStartPadding`, `iconTint`, `iconTintList`, `iconTintMode`, `iconified`, `imeOptions`, `importantForAccessibility`, `indeterminate`, `indeterminateTint`, `indicatorColor`, `indicatorDirection`, `indicatorInset`, `indicatorSize`, `inputType`, `insetBottom`, `insetLeft`, `insetRight`, `insetTop`, `isIndicator`, `itemAnimator`, `itemBackground`, `itemGravity`, `itemHorizontalPadding`, `itemIconGravity`, `itemIconPadding`, `itemIconSize`, `itemIconTint`, `itemMaxLines`, `itemMinHeight`, `itemPaddingBottom`, `itemPaddingTop`, `itemRippleColor`, `itemShapeAppearance`, `itemSpacing`, `itemTextAppearance`, `itemTextAppearanceActive`, `itemTextAppearanceActiveBoldEnabled`, `itemTextAppearanceInactive`, `itemTextColor`, `itemVerticalPadding`, `javaScriptEnabled`, `justificationMode`, `justifyContent`, `keepScreenOn`, `labelBehavior`, `labelFontScalingEnabled`, `labelMaxLines`, `labelVisibilityMode`, `lastBaselineToBottomHeight`, `layerType`, `layoutAnimation`, `layoutDirection`, `layoutGravity`, `layoutManager`, `layoutMargin`, `layoutMarginBottom`, `layoutMarginEnd`, `layoutMarginLeft`, `layoutMarginRight`, `layoutMarginStart`, `layoutMarginTop`, `letterSpacing`, `liftOnScroll`, `liftOnScrollColor`, `lineHeight`, `lineSpacingExtra`, `lineSpacingMultiplier`, `lines`, `logo`, `logoDescription`, `logoScaleType`, `longClickable`, `loop`, `maxDate`, `maxEms`, `maxHeight`, `maxImageSize`, `maxLength`, `maxLines`, `maxWidth`, `measureAllChildren`, `measureWithLargestChild`, `mediaController`, `menu`, `menuAlignmentMode`, `menuGravity`, `menuItems`, `menuItemsAnimated`, `minDate`, `minEms`, `minHeight`, `minHideDelay`, `minLines`, `minWidth`, `navigationContentDescription`, `navigationIcon`, `navigationIconTint`, `nestedScrollingEnabled`, `nextFocusDown`, `nextFocusForward`, `nextFocusLeft`, `nextFocusRight`, `nextFocusUp`, `numColumns`, `numStars`, `offscreenPageLimit`, `onAttach`, `onBlur`, `onCheckedChanged`, `onClick`, `onContextClick`, `onDetach`, `onDoubleClick`, `onDrag`, `onEditorAction`, `onFocusChange`, `onFocusGained`, `onGenericMotion`, `onHover`, `onItemSelected`, `onKey`, `onLayoutChange`, `onLoadAnimationFadeInEnabled`, `onLongClick`, `onProgressChanged`, `onRefresh`, `onScrollChanged`, `onTextChanged`, `onTouch`, `opticalCenterEnabled`, `order`, `orientation`, `overScrollMode`, `overflowButtonIcon`, `overflowMode`, `padding`, `paddingBottom`, `paddingBottomSystemWindowInsets`, `paddingEnd`, `paddingEndSystemWindowInsets`, `paddingHorizontal`, `paddingLeft`, `paddingRight`, `paddingStart`, `paddingStartSystemWindowInsets`, `paddingTop`, `paddingTopSystemWindowInsets`, `paddingVertical`, `passwordToggleTint`, `passwordToggleTintMode`, `peekHeight`, `placeholderText`, `placeholderTextAppearance`, `placeholderTextColor`, `prefixText`, `prefixTextAppearance`, `prefixTextColor`, `progress`, `progressBackgroundColor`, `progressMax`, `progressTint`, `prompt`, `query`, `queryHint`, `rating`, `referencedIds`, `refreshing`, `reverseLayout`, `rippleColor`, `rotation`, `rotationX`, `rotationY`, `scaleType`, `scaleX`, `scaleY`, `scrimAnimationDuration`, `scrimColor`, `scrimVisibleHeightTrigger`, `scrollbarFadeDuration`, `scrollbarStyle`, `searchPrefixText`, `secondaryIconGravity`, `secondaryIconTintMode`, `secondaryProgress`, `selectedItem`, `selectedTab`, `selectionRequired`, `shadowColor`, `shadowDx`, `shadowDy`, `shadowRadius`, `shapeAppearance`, `shapeAppearanceOverlay`, `sheetState`, `showAnimationBehavior`, `showDelay`, `showDividers`, `showText`, `simpleItemSelectedColor`, `singleLine`, `singleSelection`, `soundEffectsEnabled`, `spacing`, `spanCount`, `splitMotionEvents`, `splitTrack`, `src`, `stackFromBottom`, `startIconCheckable`, `startIconContentDescription`, `startIconDrawable`, `startIconMinSize`, `startIconScaleType`, `startIconTint`, `startIconTintMode`, `startInsetScrimEnabled`, `statusBarBackground`, `statusBarForeground`, `statusBarScrim`, `statusBarSpacerEnabled`, `stepSize`, `stretchMode`, `strokeColor`, `strokeTint`, `strokeWidth`, `stubLayout`, `subheaderInsetEnd`, `subheaderInsetStart`, `submenuDividersEnabled`, `submitButtonEnabled`, `subtitle`, `subtitleTextAppearance`, `subtitleTextColor`, `suffixText`, `suffixTextAppearance`, `suffixTextColor`, `supportZoom`, `switchMinWidth`, `switchPadding`, `switchTextOff`, `switchTextOn`, `tabBackground`, `tabGravity`, `tabIconTint`, `tabIndicatorAnimationDuration`, `tabIndicatorAnimationMode`, `tabIndicatorColor`, `tabIndicatorFullWidth`, `tabIndicatorGravity`, `tabIndicatorHeight`, `tabInlineLabel`, `tabMinWidth`, `tabMode`, `tabMultiSelect`, `tabPadding`, `tabPaddingBottom`, `tabPaddingEnd`, `tabPaddingStart`, `tabPaddingTop`, `tabRippleColor`, `tabSelectedTextColor`, `tabTextColor`, `tabUnboundedRipple`, `tabs`, `tabsAutoRefresh`, `tabsSmoothScroll`, `tag`, `text`, `textAlignment`, `textAllCaps`, `textAppearance`, `textCentered`, `textColor`, `textColorHint`, `textDirection`, `textEndPadding`, `textIsSelectable`, `textLocale`, `textOff`, `textOn`, `textScaleX`, `textSize`, `textStartPadding`, `textStyle`, `thumb`, `thumbColor`, `thumbElevation`, `thumbHeight`, `thumbIcon`, `thumbIconSize`, `thumbIconTint`, `thumbIconTintMode`, `thumbRadius`, `thumbStrokeColor`, `thumbStrokeWidth`, `thumbTextPadding`, `thumbTint`, `thumbTintMode`, `thumbTrackGapSize`, `thumbWidth`, `tickColor`, `tickColorActive`, `tickColorInactive`, `tickMarkTintMode`, `tickRadiusActive`, `tickRadiusInactive`, `tickVisibilityMode`, `tickVisible`, `tint`, `tintMode`, `title`, `titleCentered`, `titleCollapseMode`, `titleEnabled`, `titleMarginBottom`, `titleMarginEnd`, `titleMarginStart`, `titleMarginTop`, `titleMaxLines`, `titleTextAppearance`, `titleTextColor`, `toggleCheckedStateOnClick`, `topInsetScrimEnabled`, `track`, `trackColor`, `trackColorActive`, `trackColorInactive`, `trackCornerSize`, `trackDecoration`, `trackDecorationTint`, `trackDecorationTintMode`, `trackHeight`, `trackIconActiveColor`, `trackIconInactiveColor`, `trackIconSize`, `trackInnerCornerRadius`, `trackInsideCornerSize`, `trackStopIndicatorPadding`, `trackStopIndicatorSize`, `trackTint`, `trackTintMode`, `transcriptMode`, `transformPivotX`, `transformPivotY`, `transitionName`, `translationX`, `translationY`, `translationZ`, `url`, `useCompatPadding`, `useDefaultMargins`, `useMaterialThemeColors`, `useWindowInsetsController`, `userAgent`, `value`, `valueFrom`, `valueTo`, `values`, `verticalScrollbarEnabled`, `verticalSpacing`, `videoUri`, `viewPager`, `visibility`, `weight`, `weightSum`


## Running the tests on an older Material

`scripts/old-material.init.gradle` swaps only the unit-test runtime Material version, so the code is compiled against 1.14.0 and runs against the older jar, the way an app that pins an older Material runs it:

```
OLD_MATERIAL=1.12.0 ./gradlew -I scripts/old-material.init.gradle :app:testDebugUnitTest
```

The test app's own style `app/src/railStyle/res/values/morpho_test_rail_style.xml` uses two attrs that 1.12.0 lacks (`contentMarginTop`, `scrollingEnabled`), so resource linking fails; move that file away for the run.

Result on Material 1.12.0 (1135 tests): the run found one real failure in Morpho, `ButtonGroupAdapter` was bound to `MaterialButtonGroup` (a 1.13 class), which broke `MaterialButtonToggleGroup` with a `NoClassDefFoundError`. It is fixed (the bound is `LinearLayout`). The 55 remaining failures are all in test code that calls members or classes new in 1.13 and later (Slider `isCentered`, `MaterialButtonGroup`, rail and bar getters, the registry snapshot listing 1.13 views); none is in Morpho's main code. So on 1.12.0 Morpho loads, registers the views the library has, and skips the rest. Material 1.11.0 gives the same picture (1135 tests, 64 failures, all in test code, none in Morpho's main code). Both runs load Morpho and register the views the library has. What was not proven: that each skipped attribute row did nothing (the failing tests read back members the old library lacks, so they cannot tell); older than 1.11 was not run. Tested minimum: 1.11.0 for loading and the attributes the old library has; 1.13.0 for the full attribute set (Slider centered/track icons, MaterialButtonGroup, DockedToolbar and similar).
