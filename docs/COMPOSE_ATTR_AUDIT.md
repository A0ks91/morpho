# Compose attribute audit

Attribute names the XML/View side registers (see COVERAGE.md) that no string literal in `morpho-compose` mentions, so the Compose renderer
does not read them. Found by searching the compose sources for each name; a name built at run time would show here wrongly, so check the
code before treating one as a gap. 320 of 646 names. Fixed so far: rotation, rotationX, rotationY, scaleX, scaleY, translationX, translationY,
translationZ, transformPivotX, transformPivotY (all views). Widget colours (sweep 2): Switch thumbTint/thumbColor/trackTint/trackColor, Slider and RangeSlider thumbColor/trackColor(Active/Inactive)/tickColor(Active/Inactive), Progress indicatorColor/progressTint/trackColor, Tabs tabTextColor/tabSelectedTextColor/tabIndicatorColor, Chip chipBackgroundColor/chipStrokeColor/chipStrokeWidth/textColor, CheckBox buttonTint, Card cardStrokeColor/cardStrokeWidth/cardElevation. Icons (sweep 3): Button icon, iconTint, iconGravity, iconPadding, iconSize; Chip chipIcon, checkedIcon, closeIcon (tap runs onCloseIconClick), their tints and sizes, and the Visible/Enabled flags. TextInputLayout (sweep 4): boxBackgroundMode (filled), boxBackgroundColor, boxStrokeColor, boxStrokeErrorColor, boxCornerRadius*, counterEnabled/counterMaxLength/counterTextColor, placeholderText/Color, cursorColor, errorTextColor, helperTextTextColor, prefix/suffixTextColor, start/endIconDrawable, start/endIconTint, endIconMode clear_text, hintEnabled, helperTextEnabled, errorEnabled. Text attrs (sweep 5): lineHeight, minEms, maxEms, autoSizeTextType/MinTextSize/MaxTextSize/StepGranularity, justificationMode, textIsSelectable, textScaleX, EditText cursorColor . boxStrokeWidth and boxStrokeWidthFocused (outlined box; the field is built from Material's own parts with the thickness passed in). Not done: counter overflow colours, endIcon modes other than clear_text and password_toggle. View flags (sweep 6): clickable, focusable, clipChildren, clipToOutline, foreground, backgroundTint (non-button views). Slider and RangeSlider shape (sweep 8): thumbWidth, thumbHeight, thumbTrackGapSize, trackInsideCornerSize, trackStopIndicatorSize, tickVisible. Switch (sweep 9): thumbIcon, thumbIconTint, thumbIconSize, thumbStrokeColor, switchPadding. Not done: thumbStrokeWidth, trackDecoration* and trackIcon* (Compose Switch has no setting for them). Toolbar (sweep 10): titleTextColor, subtitleTextColor, titleCentered, subtitleCentered, titleMargin Start/End/Top/Bottom, contentInset Start/End/Left/Right. Subtitle colour is mapper-tested only (small text has no solid pixel to sample). Not done: titleTextAppearance and subtitleTextAppearance (text appearance sweep), collapse*, expanded* and collapsed* (CollapsingToolbarLayout only). Text appearance (sweep 11): TextView textAppearance (size, colour, bold/italic, family, allCaps, letterSpacing from the style, read through Android's own style lookup; attrs on the view win). Not done yet: the per-part appearances on TextInputLayout, toolbar and navigation items. Per-part text appearances (sweep 12): toolbar titleTextAppearance and subtitleTextAppearance; TextInputLayout hint, helperText, errorText, counter, prefix, suffix and placeholder TextAppearance. Not done: counterOverflowTextAppearance, navigation item appearances. View events (sweep 13): onLongClick, onDoubleClick, onFocusChange, onFocusGained, onBlur, onAttach, onDetach, onLayoutChange, onTouch, onHover, onKey. Not done: onContextClick, onGenericMotion, onDrag, onScrollChanged, onEditorAction, onRefresh (need a mouse or stylus event, a drag source, a scroll container, a keyboard action or a SwipeRefreshLayout that Compose does not have as a plain view event). Navigation rail items (sweep 14): itemTextColor, itemIconTint, itemTextAppearance, itemTextAppearanceActive/Inactive, itemIconSize, itemMinHeight (NavigationRailView, BottomNavigationView, NavigationView). BottomNavigationView and NavigationView draw as a plain text bar here, so their item* attrs are not applied; the remaining item* names (padding, ripple, shape, background, gravity, spacing, maxLines, activeIndicator) have no Compose setting on NavigationRailItem or were not wired. Bottom navigation and navigation drawer (sweep 15): BottomNavigationView is now a Material NavigationBar and NavigationView a column of drawer items (menu titles and icons, selection from selectedItem, labelVisibilityMode on the bar), with the rail's item attrs (itemTextColor, itemIconTint, itemTextAppearance*, itemIconSize, itemMinHeight). NavigationView headerLayout is not drawn. Navigation item details (sweep 16): NavigationView headerLayout (the real layout is inflated above the items), itemActiveIndicatorStyle colour (its android:color), itemPaddingTop/Bottom, itemHorizontalPadding, itemVerticalPadding, itemRippleColor, itemShapeAppearance (drawer items only; the bar and rail indicator shape has no Compose setting), itemMaxLines, itemSpacing (rail and drawer). Not done: itemBackground, itemGravity, itemIconGravity, itemIconPadding, itemAnimator, itemTextAppearanceActiveBoldEnabled, menuGravity, menuAlignmentMode, menuItemsAnimated. Navigation item remaining limits (sweep 17): itemBackground (colour only), itemIconGravity start (a Material short navigation bar with the icon beside the label), itemIconPadding, itemGravity and menuGravity (rail items top, center or bottom), itemTextAppearanceActiveBoldEnabled (default true like Material). Not possible: itemAnimator (a RecyclerView item animator class, not a navigation attr). Shape is pixel-checked (cut versus pill corners); the ripple colour could not be checked on screen in Robolectric because the pressed ripple is not captured by a software draw. Chips (sweep 18): chipCornerRadius, chipMinHeight, chipStartPadding, chipEndPadding, chipMinTouchTargetSize, chipText; ChipGroup chipSpacing, chipSpacingHorizontal, chipSpacingVertical and singleLine (a scrollable single row). Chips inside a ChipGroup are still drawn from their labels only, so per-chip attrs there are not applied. ChipGroup (sweep 8): each chip inside a ChipGroup now renders its own attrs (background, stroke, icon, text colour, shape, size); selection and action strings unchanged. Tabs (sweep 7): tabIndicatorHeight, tabIndicatorFullWidth, tabMinWidth, tabPadding*, tabBackground (colour). The constrain* names are read in lower case by the constraint solver (`constrainBottomToBottom` as `bottomtobottom`), so they are no longer listed. Largest groups left: TextInputLayout box and counter attrs, text attrs (lineHeight,
maxEms, autoSize*, cursorColor, justificationMode), view flags (clickable, focusable, clipChildren).

```
activeIndicatorLabelPadding, adjustViewBounds, alignContent, alignItems, alignSelf, animateLayoutChanges, animated, animatedNavigationIcon,
autoShowKeyboard, backgroundChecked, backgroundDisabled, backgroundFocused, backgroundSelected, backgroundTintList, backgroundTintMode,
barrierDirection, baselineAligned, bottomInsetScrimEnabled, buttonIcon, buttonIconTint, buttonIconTintMode, buttonTintMode, cacheLayer, cardCheckable,
cardForegroundColor, cardMaxElevation, cardPreventCornerOverlap, cardRippleColor, cardUseCompatPadding, centered, checkMarkTintMode,
checkedIconGravity, checkedIconMargin, checkedIconSize, checkedState, choiceMode, clipToPadding, closeIconEndPadding, closeIconStartPadding,
collapseContentDescription, collapseIcon, collapsedItemMinHeight, collapsedSubtitleTextAppearance, collapsedTitleGravity, collapsedTitleTextAppearance,
collapsedTitleTextColor, collapsedTitleTextSize, colorScheme, columnWidth, completionHint, completionThreshold, contentInsetEndWithActions,
contentInsetStartWithNavigation, contentPadding, contentPaddingBottom, contentPaddingEnd, contentPaddingLeft, contentPaddingRight, contentPaddingStart,
contentPaddingTop, contentScrim, continuousModeTickCount, counterOverflowTextAppearance, counterOverflowTextColor, cropToPadding, cursorErrorColor,
cursorVisible, defaultScrollFlagsEnabled, descendantFocusability, distanceToTrigger, dividerHeight, dividerInsetEnd, dividerInsetStart, dividerPadding,
domStorageEnabled, drawableTintMode, drawerElevation, drawerLockMode, dropDownHorizontalOffset, dropDownVerticalOffset, dropDownWidth, duration,
editable, elevationOverlayEnabled, endIconCheckable, endIconContentDescription, endIconMinSize, endIconScaleType, endIconTintMode,
endInsetScrimEnabled, ensureMinTouchTargetSize, errorAccessibilityLabel, errorContentDescription, errorIconDrawable, errorIconTint, errorIconTintMode,
errorShown, expandedHintEnabled, expandedItemMinHeight, expandedSubtitleTextAppearance, expandedTitleGravity, expandedTitleMarginBottom,
expandedTitleMarginEnd, expandedTitleMarginStart, expandedTitleMarginTop, expandedTitleSpacing, expandedTitleTextAppearance, expandedTitleTextColor,
expandedTitleTextSize, extraMultilineHeightEnabled, fabAlignmentMode, fabAlignmentModeEndMargin, fabAnchorMode, fabAnimationMode, fabCradleMargin,
fabCradleRoundedCornerRadius, fabCradleVerticalOffset, fabCustomSize, fabSize, fastScrollEnabled, fillViewport, firstBaselineToTopHeight,
fitsSystemWindows, flexBasisPercent, flexGrow, flexShrink, flexWrap, focusableInTouchMode, forceApplySystemWindowInsetTop, gridAlignmentMode,
gridColumnCount, gridRowCount, haloColor, haloRadius, hapticFeedbackEnabled, hasFixedSize, hideAnimationBehavior, hideFriction, hideOnScroll, hideable,
hintAnimationEnabled, hintMaxLines, horizontalItemTextAppearanceActive, horizontalItemTextAppearanceInactive, horizontalScrollbarEnabled,
horizontalSpacing, html, iconEndPadding, iconLabelHorizontalSpacing, iconStartPadding, iconTintList, iconTintMode, iconified, imeOptions,
importantForAccessibility, indicatorDirection, indicatorInset, indicatorSize, insetBottom, insetLeft, insetRight, insetTop, itemAnimator,
javaScriptEnabled, justifyContent, keepScreenOn, labelBehavior, labelFontScalingEnabled, labelMaxLines, lastBaselineToBottomHeight, layerType,
layoutAnimation, layoutGravity, layoutMargin, layoutMarginBottom, layoutMarginEnd, layoutMarginLeft, layoutMarginRight, layoutMarginStart,
layoutMarginTop, liftOnScroll, liftOnScrollColor, logo, logoDescription, logoScaleType, longClickable, maxImageSize, measureAllChildren,
measureWithLargestChild, menuAlignmentMode, menuItemsAnimated, minHideDelay, navigationContentDescription, navigationIcon, navigationIconTint,
nestedScrollingEnabled, nextFocusDown, nextFocusForward, nextFocusLeft, nextFocusRight, nextFocusUp, offscreenPageLimit, onContextClick, onDrag,
onEditorAction, onGenericMotion, onLoadAnimationFadeInEnabled, onRefresh, onScrollChanged, opticalCenterEnabled, order, overScrollMode,
overflowButtonIcon, overflowMode, paddingBottomSystemWindowInsets, paddingEndSystemWindowInsets, paddingStartSystemWindowInsets,
paddingTopSystemWindowInsets, passwordToggleTint, passwordToggleTintMode, progressBackgroundColor, progressMax, referencedIds, refreshing, rippleColor,
scrimAnimationDuration, scrimColor, scrimVisibleHeightTrigger, scrollbarFadeDuration, scrollbarStyle, searchPrefixText, secondaryIconGravity,
secondaryIconTintMode, secondaryProgress, selectionRequired, showAnimationBehavior, showDelay, showDividers, showText, simpleItemSelectedColor,
soundEffectsEnabled, spacing, splitMotionEvents, splitTrack, stackFromBottom, startIconCheckable, startIconContentDescription, startIconMinSize,
startIconScaleType, startIconTintMode, startInsetScrimEnabled, statusBarBackground, statusBarForeground, statusBarScrim, statusBarSpacerEnabled,
stretchMode, strokeTint, stubLayout, subheaderInsetEnd, subheaderInsetStart, submenuDividersEnabled, submitButtonEnabled, supportZoom, switchMinWidth,
switchTextOff, switchTextOn, tabGravity, tabIndicatorAnimationDuration, tabIndicatorAnimationMode, tabIndicatorGravity, tabInlineLabel, tabMultiSelect,
tabRippleColor, tabUnboundedRipple, tabsAutoRefresh, tabsSmoothScroll, tag, textCentered, textDirection, textEndPadding, textLocale, textOff, textOn,
textStartPadding, thumbElevation, thumbIconTintMode, thumbRadius, thumbStrokeWidth, thumbTextPadding, thumbTintMode, tickMarkTintMode,
tickRadiusActive, tickRadiusInactive, titleCollapseMode, titleEnabled, titleMaxLines, toggleCheckedStateOnClick, topInsetScrimEnabled, trackCornerSize,
trackDecoration, trackDecorationTint, trackDecorationTintMode, trackHeight, trackIconActiveColor, trackIconInactiveColor, trackIconSize,
trackInnerCornerRadius, trackStopIndicatorPadding, trackTintMode, transcriptMode, transitionName, useCompatPadding, useDefaultMargins,
useMaterialThemeColors, useWindowInsetsController, userAgent, verticalScrollbarEnabled, verticalSpacing, viewPager, weightSum
```












