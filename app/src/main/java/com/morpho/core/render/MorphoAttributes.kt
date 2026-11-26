package com.morpho.core.render

import com.morpho.core.render.attrs.CustomAttributes

/**
 * Central registry of all Morpho attribute IDs, mapping string attribute names to integer IDs
 * and vice versa.
 *
 * Attribute IDs enable O(1) lookup via integer indexing instead of string comparison. The system
 * supports both built-in attributes (IDs 1–999) and custom attributes (IDs ≥ 1000, dynamically
 * allocated via [registerCustomAttr]).
 *
 * ## Attribute Ranges
 *
 * - **1–99**: Common view properties (visibility, alpha, background, padding, etc.)
 * - **100–199**: Text-related attributes (text, textSize, textColor, hint, etc.)
 * - **200–299**: Image attributes (scaleType, src)
 * - **300–399**: Layout-specific attributes (orientation, gravity, margins)
 * - **400–499**: Event attributes (onClick, onLongClick, onFocusChange, onTextChanged)
 * - **500–599**: Accessibility attributes (contentDescription, nextFocusDown, nextFocusUp, etc.)
 * - **600–699**: Transform attributes (translationX/Y/Z, scaleX/Y, rotationX/Y, pivot)
 * - **700–799**: ViewGroup attributes (clipChildren, animateLayoutChanges, etc.)
 * - **800–899**: Widget attributes (switchText, progress, columns, checked, rating)
 * - **900–999**: ConstraintLayout attributes (constraints, bias, chains, etc.)
 * - **1000+**: Custom attributes (registered at runtime via [CustomAttributes])
 * - **1300–1399**: Material attributes (cornerRadius, rippleColor, chip, textInputLayout, etc.)
 * - **1400–1419**: CardView attributes
 * - **1420–1439**: FlexboxLayout attributes
 * - **1440–1459**: GridLayout attributes
 *
 * ## Lookup Methods
 *
 * - [fromString] / [fromStringInline]: String → Int (for compilation/decoding)
 * - [nameFor] / [getName]: Int → String (for debugging/serialization)
 *
 * @see AttrKey
 * @see DirectAttributeSetters
 */
object Attr {
    // Define all attribute constants directly in this object for external access
    // Common attributes (1-99)
    const val VISIBILITY = 1
    const val ALPHA = 2
    const val BACKGROUND = 3
    const val PADDING = 4
    const val PADDING_LEFT = 5
    const val PADDING_TOP = 6
    const val PADDING_RIGHT = 7
    const val PADDING_BOTTOM = 8
    const val ENABLED = 9
    const val CLICKABLE = 10
    const val LONG_CLICKABLE = 11
    const val FOCUSABLE = 12
    const val FOCUSABLE_IN_TOUCH_MODE = 13
    const val ELEVATION = 14
    const val PADDING_START = 15
    const val PADDING_END = 16
    const val PADDING_HORIZONTAL = 17
    const val PADDING_VERTICAL = 18
    const val FOREGROUND = 19
    const val MIN_WIDTH = 20
    const val MIN_HEIGHT = 21
    const val OVER_SCROLL_MODE = 22
    const val IMPORTANT_FOR_ACCESSIBILITY = 23
    const val LAYER_TYPE = 24
    const val TRANSITION_NAME = 25
    const val FITS_SYSTEM_WINDOWS = 26
    const val CLIP_TO_PADDING = 27
    const val TAG = 28

    // Text attributes (100-199)
    const val TEXT = 100
    const val TEXT_SIZE = 101
    const val TEXT_COLOR = 102
    const val TEXT_ALL_CAPS = 103
    const val HINT = 104
    const val TEXT_COLOR_HINT = 105
    const val FONT_FAMILY = 106
    const val LETTER_SPACING = 107
    const val LINE_SPACING_EXTRA = 108
    const val LINE_SPACING_MULTIPLIER = 109
    const val SHADOW_COLOR = 110
    const val SHADOW_DX = 111
    const val SHADOW_DY = 112
    const val SHADOW_RADIUS = 113
    const val TEXT_SCALE_X = 114
    const val TEXT_STYLE = 115
    const val MAX_LINES = 116
    const val SINGLE_LINE = 117
    const val INPUT_TYPE = 118
    const val CURSOR_VISIBLE = 119
    const val MAX_LENGTH = 120
    const val EDITABLE = 121

    // Image attributes (200-299)
    const val SCALE_TYPE = 200
    const val SRC = 201
    const val ADJUST_VIEW_BOUNDS = 202
    const val CROP_TO_PADDING = 203
    const val MAX_WIDTH = 204
    const val MAX_HEIGHT = 205

    // Layout attributes (300-399)
    const val ORIENTATION = 300
    const val GRAVITY = 301
    const val LAYOUT_GRAVITY = 302
    const val LAYOUT_MARGIN = 303
    const val LAYOUT_MARGIN_LEFT = 304
    const val LAYOUT_MARGIN_TOP = 305
    const val LAYOUT_MARGIN_RIGHT = 306
    const val LAYOUT_MARGIN_BOTTOM = 307
    const val LAYOUT_MARGIN_START = 308
    const val LAYOUT_MARGIN_END = 309
    const val WEIGHT = 310
    const val FILL_VIEWPORT = 311
    const val MEASURE_ALL_CHILDREN = 312

    // Event attributes (400-499)
    const val ON_CLICK = 400
    const val ON_LONG_CLICK = 401
    const val ON_FOCUS_CHANGE = 402
    const val ON_TEXT_CHANGED = 403

    // Accessibility attributes (500-599)
    const val CONTENT_DESCRIPTION = 500
    const val NEXT_FOCUS_DOWN = 501
    const val NEXT_FOCUS_UP = 502
    const val NEXT_FOCUS_LEFT = 503
    const val NEXT_FOCUS_RIGHT = 504
    const val NEXT_FOCUS_FORWARD = 505

    // Transform attributes (600-699)
    const val TRANSLATION_X = 600
    const val TRANSLATION_Y = 601
    const val TRANSLATION_Z = 602
    const val SCALE_X = 603
    const val SCALE_Y = 604
    const val ROTATION = 605
    const val ROTATION_X = 606
    const val ROTATION_Y = 607
    const val TRANSFORM_PIVOT_X = 608
    const val TRANSFORM_PIVOT_Y = 609

    // ViewGroup attributes (700-799)
    const val CLIP_CHILDREN = 700
    const val ANIMATE_LAYOUT_CHANGES = 701
    const val SPLIT_MOTION_EVENTS = 702
    const val LAYOUT_ANIMATION = 703
    const val STATUS_BAR_BACKGROUND = 704
    const val NESTED_SCROLLING_ENABLED = 705

    // Widget attributes (800-899)
    const val SWITCH_TEXT_ON = 800
    const val SWITCH_TEXT_OFF = 801
    const val PROGRESS = 802
    const val PROGRESS_MAX = 803
    const val NUM_COLUMNS = 804
    const val COLUMN_WIDTH = 805
    const val HORIZONTAL_SPACING = 806
    const val VERTICAL_SPACING = 807
    const val STRETCH_MODE = 808
    const val CHECKED = 809
    const val RATING = 810
    const val OFFSCREEN_PAGE_LIMIT = 811
    const val TITLE = 812
    const val SUBTITLE = 813
    const val TITLE_TEXT_COLOR = 814
    const val SUBTITLE_TEXT_COLOR = 815
    const val NAVIGATION_ICON = 816
    const val LOGO = 817

    // ConstraintLayout attributes (900-999)
    const val CONSTRAIN_LEFT_TO_LEFT = 900
    const val CONSTRAIN_LEFT_TO_RIGHT = 901
    const val CONSTRAIN_RIGHT_TO_LEFT = 902
    const val CONSTRAIN_RIGHT_TO_RIGHT = 903
    const val CONSTRAIN_TOP_TO_TOP = 904
    const val CONSTRAIN_TOP_TO_BOTTOM = 905
    const val CONSTRAIN_BOTTOM_TO_TOP = 906
    const val CONSTRAIN_BOTTOM_TO_BOTTOM = 907
    const val CONSTRAIN_START_TO_START = 908
    const val CONSTRAIN_START_TO_END = 909
    const val CONSTRAIN_END_TO_START = 910
    const val CONSTRAIN_END_TO_END = 911
    const val CONSTRAIN_BASELINE_TO_BASELINE = 912
    const val CONSTRAIN_HORIZONTAL_BIAS = 913
    const val CONSTRAIN_VERTICAL_BIAS = 914
    const val CONSTRAIN_WIDTH_PERCENT = 915
    const val CONSTRAIN_HEIGHT_PERCENT = 916
    const val CONSTRAIN_DIMENSION_RATIO = 917
    const val CONSTRAIN_HORIZONTAL_CHAIN_STYLE = 918
    const val CONSTRAIN_VERTICAL_CHAIN_STYLE = 919
    const val CONSTRAIN_WIDTH = 920
    const val CONSTRAIN_HEIGHT = 921

    // Material attributes (1300-1399)
    const val CORNER_RADIUS = 1300
    const val RIPPLE_COLOR = 1301
    const val BACKGROUND_TINT = 1302
    const val STROKE_COLOR = 1303
    const val STROKE_WIDTH = 1304
    const val ICON = 1305
    const val ICON_GRAVITY = 1306
    const val ICON_TINT = 1307
    const val ICON_SIZE = 1308
    const val FAB_SIZE = 1309
    const val SHAPE_APPEARANCE = 1310
    const val ELEVATION_OVERLAY_ENABLED = 1311
    const val ENSURE_MIN_TOUCH_TARGET_SIZE = 1312
    const val BACKGROUND_TINT_LIST = 1313
    const val STROKE_TINT = 1314
    const val ICON_TINT_LIST = 1315
    const val HELPER_TEXT = 1316
    const val ERROR_TEXT = 1317
    const val COUNTER_ENABLED = 1318
    const val COUNTER_MAX_LENGTH = 1319
    const val BOX_BACKGROUND_MODE = 1320
    const val BOX_CORNER_RADIUS_TOP_START = 1321
    const val BOX_CORNER_RADIUS_TOP_END = 1322
    const val BOX_CORNER_RADIUS_BOTTOM_START = 1323
    const val BOX_CORNER_RADIUS_BOTTOM_END = 1324
    const val BOX_BACKGROUND_COLOR = 1325
    const val BOX_STROKE_COLOR = 1326
    const val BOX_STROKE_WIDTH = 1327
    const val HINT_ENABLED = 1328
    const val HINT_ANIMATION_ENABLED = 1329
    const val PLACEHOLDER_TEXT = 1330
    const val START_ICON_DRAWABLE = 1331
    const val END_ICON_DRAWABLE = 1332
    const val PREFIX_TEXT = 1444  // was 1332, collided with END_ICON_DRAWABLE (review r3 attr-ids)
    const val SUFFIX_TEXT = 1333
    const val BOX_STROKE_WIDTH_FOCUSED = 1334
    const val CHIP_TEXT = 1335
    const val CHIP_ICON = 1336
    const val CHIP_ICON_ENABLED = 1337
    const val CLOSE_ICON = 1338
    const val CLOSE_ICON_ENABLED = 1339
    const val CHIP_BACKGROUND_COLOR = 1340
    const val CHIP_STROKE_COLOR = 1341
    const val CHIP_STROKE_WIDTH = 1342
    const val CHECKED_ICON = 1343
    const val CHECKED_ICON_VISIBLE = 1344
    const val CHIP_CORNER_RADIUS = 1345
    const val CHIP_MIN_HEIGHT = 1346
    const val CHIP_SPACING = 1347
    const val CLOSE_ICON_END_PADDING = 1348
    const val CLOSE_ICON_START_PADDING = 1349
    const val CLOSE_ICON_SIZE = 1350
    const val CHIP_MIN_TOUCH_TARGET_SIZE = 1351
    const val CHECKED_ICON_TINT = 1352
    const val CHIP_SPACING_HORIZONTAL = 1353
    const val CHIP_SPACING_VERTICAL = 1354
    const val SINGLE_SELECTION = 1355
    const val SELECTION_REQUIRED = 1356
    const val CHIP_GROUP_SINGLE_LINE = 1357
    const val ITEM_ICON_TINT = 1358
    const val ITEM_TEXT_COLOR = 1359
    const val ITEM_RIPPLE_COLOR = 1360
    const val ITEM_BACKGROUND = 1361
    const val LABEL_VISIBILITY_MODE = 1362
    const val TAB_GRAVITY = 1363
    const val TAB_MODE = 1364
    const val TAB_INDICATOR_COLOR = 1365
    const val TAB_INDICATOR_HEIGHT = 1366
    const val TAB_TEXT_COLOR = 1367
    const val TAB_SELECTED_TEXT_COLOR = 1368
    const val TAB_RIPPLE_COLOR = 1369
    const val TAB_INDICATOR_FULL_WIDTH = 1370
    const val TAB_INLINE_LABEL = 1371
    const val TAB_MULTI_SELECT = 1372
    const val TAB_INDICATOR_ANIMATION_DURATION = 1373
    const val TAB_BACKGROUND = 1374
    const val TAB_UNBOUNDED_RIPPLE = 1375

    // CardView attributes (1400-1419)
    const val CARD_CORNER_RADIUS = 1400
    const val CARD_ELEVATION = 1401
    const val CARD_BACKGROUND_COLOR = 1402
    const val CARD_PREVENT_CORNER_OVERLAP = 1403
    const val CARD_USE_COMPAT_PADDING = 1404
    const val CONTENT_PADDING = 1405
    const val CONTENT_PADDING_LEFT = 1406
    const val CONTENT_PADDING_TOP = 1407
    const val CONTENT_PADDING_RIGHT = 1408
    const val CONTENT_PADDING_BOTTOM = 1409
    const val CONTENT_PADDING_START = 1410
    const val CONTENT_PADDING_END = 1411
    const val CARD_MAX_ELEVATION = 1412

    // FlexboxLayout attributes (1420-1439)
    const val FLEX_DIRECTION = 1420
    const val FLEX_WRAP = 1421
    const val JUSTIFY_CONTENT = 1422
    const val ALIGN_ITEMS = 1423
    const val ALIGN_CONTENT = 1424
    const val ORDER = 1425
    const val FLEX_GROW = 1426
    const val FLEX_SHRINK = 1427
    const val ALIGN_SELF = 1428
    const val FLEX_BASIS_PERCENT = 1429

    // GridLayout attributes (1440-1459)
    const val GRID_COLUMN_COUNT = 1440
    const val GRID_ROW_COUNT = 1441
    const val GRID_ALIGNMENT_MODE = 1442
    const val USE_DEFAULT_MARGINS = 1443

    const val CUSTOM_ATTR_START = CustomAttributes.CUSTOM_ATTR_START

    /**
     * Reverse lookup map: integer ID → string attribute name.
     * Used for debugging, logging, and serialization back to JSON.
     */
    /** Reverse of [nameMap]: one table is the single source of truth. */
    private val idMap: HashMap<String, Int> by lazy {
        HashMap<String, Int>(nameMap.size * 2).also { m -> nameMap.forEach { (id, n) -> m[n] = id } }
    }

    private val nameMap: HashMap<Int, String> by lazy {
        hashMapOf(
            // Common (1-27)
            VISIBILITY to "visibility",
            ALPHA to "alpha",
            BACKGROUND to "background",
            PADDING to "padding",
            PADDING_LEFT to "paddingLeft",
            PADDING_TOP to "paddingTop",
            PADDING_RIGHT to "paddingRight",
            PADDING_BOTTOM to "paddingBottom",
            ENABLED to "enabled",
            CLICKABLE to "clickable",
            LONG_CLICKABLE to "longClickable",
            FOCUSABLE to "focusable",
            FOCUSABLE_IN_TOUCH_MODE to "focusableInTouchMode",
            ELEVATION to "elevation",
            PADDING_START to "paddingStart",
            PADDING_END to "paddingEnd",
            PADDING_HORIZONTAL to "paddingHorizontal",
            PADDING_VERTICAL to "paddingVertical",
            FOREGROUND to "foreground",
            MIN_WIDTH to "minWidth",
            MIN_HEIGHT to "minHeight",
            OVER_SCROLL_MODE to "overScrollMode",
            IMPORTANT_FOR_ACCESSIBILITY to "importantForAccessibility",
            LAYER_TYPE to "layerType",
            TRANSITION_NAME to "transitionName",
            TAG to "tag",
            FITS_SYSTEM_WINDOWS to "fitsSystemWindows",
            CLIP_TO_PADDING to "clipToPadding",

            // Text (100-121)
            TEXT to "text",
            TEXT_SIZE to "textSize",
            TEXT_COLOR to "textColor",
            TEXT_ALL_CAPS to "textAllCaps",
            HINT to "hint",
            TEXT_COLOR_HINT to "textColorHint",
            FONT_FAMILY to "fontFamily",
            LETTER_SPACING to "letterSpacing",
            LINE_SPACING_EXTRA to "lineSpacingExtra",
            LINE_SPACING_MULTIPLIER to "lineSpacingMultiplier",
            SHADOW_COLOR to "shadowColor",
            SHADOW_DX to "shadowDx",
            SHADOW_DY to "shadowDy",
            SHADOW_RADIUS to "shadowRadius",
            TEXT_SCALE_X to "textScaleX",
            TEXT_STYLE to "textStyle",
            MAX_LINES to "maxLines",
            SINGLE_LINE to "singleLine",
            INPUT_TYPE to "inputType",
            CURSOR_VISIBLE to "cursorVisible",
            MAX_LENGTH to "maxLength",
            EDITABLE to "editable",

            // Image (200-205)
            SCALE_TYPE to "scaleType",
            SRC to "src",
            ADJUST_VIEW_BOUNDS to "adjustViewBounds",
            CROP_TO_PADDING to "cropToPadding",
            MAX_WIDTH to "maxWidth",
            MAX_HEIGHT to "maxHeight",

            // Layout (300-312)
            ORIENTATION to "orientation",
            GRAVITY to "gravity",
            LAYOUT_GRAVITY to "layoutGravity",
            LAYOUT_MARGIN to "layoutMargin",
            LAYOUT_MARGIN_LEFT to "layoutMarginLeft",
            LAYOUT_MARGIN_TOP to "layoutMarginTop",
            LAYOUT_MARGIN_RIGHT to "layoutMarginRight",
            LAYOUT_MARGIN_BOTTOM to "layoutMarginBottom",
            LAYOUT_MARGIN_START to "layoutMarginStart",
            LAYOUT_MARGIN_END to "layoutMarginEnd",
            WEIGHT to "weight",
            FILL_VIEWPORT to "fillViewport",
            MEASURE_ALL_CHILDREN to "measureAllChildren",

            // Events (400-403)
            ON_CLICK to "onClick",
            ON_LONG_CLICK to "onLongClick",
            ON_FOCUS_CHANGE to "onFocusChange",
            ON_TEXT_CHANGED to "onTextChanged",

            // Accessibility (500-505)
            CONTENT_DESCRIPTION to "contentDescription",
            NEXT_FOCUS_DOWN to "nextFocusDown",
            NEXT_FOCUS_UP to "nextFocusUp",
            NEXT_FOCUS_LEFT to "nextFocusLeft",
            NEXT_FOCUS_RIGHT to "nextFocusRight",
            NEXT_FOCUS_FORWARD to "nextFocusForward",

            // Transforms (600-609)
            TRANSLATION_X to "translationX",
            TRANSLATION_Y to "translationY",
            TRANSLATION_Z to "translationZ",
            SCALE_X to "scaleX",
            SCALE_Y to "scaleY",
            ROTATION to "rotation",
            ROTATION_X to "rotationX",
            ROTATION_Y to "rotationY",
            TRANSFORM_PIVOT_X to "transformPivotX",
            TRANSFORM_PIVOT_Y to "transformPivotY",

            // ViewGroup (700-705)
            CLIP_CHILDREN to "clipChildren",
            ANIMATE_LAYOUT_CHANGES to "animateLayoutChanges",
            SPLIT_MOTION_EVENTS to "splitMotionEvents",
            LAYOUT_ANIMATION to "layoutAnimation",
            STATUS_BAR_BACKGROUND to "statusBarBackground",
            NESTED_SCROLLING_ENABLED to "nestedScrollingEnabled",

            // Widget (800-817)
            SWITCH_TEXT_ON to "switchTextOn",
            SWITCH_TEXT_OFF to "switchTextOff",
            PROGRESS to "progress",
            PROGRESS_MAX to "progressMax",
            NUM_COLUMNS to "numColumns",
            COLUMN_WIDTH to "columnWidth",
            HORIZONTAL_SPACING to "horizontalSpacing",
            VERTICAL_SPACING to "verticalSpacing",
            STRETCH_MODE to "stretchMode",
            CHECKED to "checked",
            RATING to "rating",
            OFFSCREEN_PAGE_LIMIT to "offscreenPageLimit",
            TITLE to "title",
            SUBTITLE to "subtitle",
            TITLE_TEXT_COLOR to "titleTextColor",
            SUBTITLE_TEXT_COLOR to "subtitleTextColor",
            NAVIGATION_ICON to "navigationIcon",
            LOGO to "logo",

            // ConstraintLayout (900-921)
            CONSTRAIN_LEFT_TO_LEFT to "constrainLeftToLeft",
            CONSTRAIN_LEFT_TO_RIGHT to "constrainLeftToRight",
            CONSTRAIN_RIGHT_TO_LEFT to "constrainRightToLeft",
            CONSTRAIN_RIGHT_TO_RIGHT to "constrainRightToRight",
            CONSTRAIN_TOP_TO_TOP to "constrainTopToTop",
            CONSTRAIN_TOP_TO_BOTTOM to "constrainTopToBottom",
            CONSTRAIN_BOTTOM_TO_TOP to "constrainBottomToTop",
            CONSTRAIN_BOTTOM_TO_BOTTOM to "constrainBottomToBottom",
            CONSTRAIN_START_TO_START to "constrainStartToStart",
            CONSTRAIN_START_TO_END to "constrainStartToEnd",
            CONSTRAIN_END_TO_START to "constrainEndToStart",
            CONSTRAIN_END_TO_END to "constrainEndToEnd",
            CONSTRAIN_BASELINE_TO_BASELINE to "constrainBaselineToBaseline",
            CONSTRAIN_HORIZONTAL_BIAS to "constrainHorizontalBias",
            CONSTRAIN_VERTICAL_BIAS to "constrainVerticalBias",
            CONSTRAIN_WIDTH_PERCENT to "constrainWidthPercent",
            CONSTRAIN_HEIGHT_PERCENT to "constrainHeightPercent",
            CONSTRAIN_DIMENSION_RATIO to "constrainDimensionRatio",
            CONSTRAIN_HORIZONTAL_CHAIN_STYLE to "constrainHorizontalChainStyle",
            CONSTRAIN_VERTICAL_CHAIN_STYLE to "constrainVerticalChainStyle",
            CONSTRAIN_WIDTH to "constrainWidth",
            CONSTRAIN_HEIGHT to "constrainHeight",

            // Material (1300-1399)
            CORNER_RADIUS to "cornerRadius",
            RIPPLE_COLOR to "rippleColor",
            BACKGROUND_TINT to "backgroundTint",
            STROKE_COLOR to "strokeColor",
            STROKE_WIDTH to "strokeWidth",
            ICON to "icon",
            ICON_GRAVITY to "iconGravity",
            ICON_TINT to "iconTint",
            ICON_SIZE to "iconSize",
            FAB_SIZE to "fabSize",
            SHAPE_APPEARANCE to "shapeAppearance",
            ELEVATION_OVERLAY_ENABLED to "elevationOverlayEnabled",
            ENSURE_MIN_TOUCH_TARGET_SIZE to "ensureMinTouchTargetSize",
            BACKGROUND_TINT_LIST to "backgroundTintList",
            STROKE_TINT to "strokeTint",
            ICON_TINT_LIST to "iconTintList",
            HELPER_TEXT to "helperText",
            ERROR_TEXT to "errorText",
            COUNTER_ENABLED to "counterEnabled",
            COUNTER_MAX_LENGTH to "counterMaxLength",
            BOX_BACKGROUND_MODE to "boxBackgroundMode",
            BOX_CORNER_RADIUS_TOP_START to "boxCornerRadiusTopStart",
            BOX_CORNER_RADIUS_TOP_END to "boxCornerRadiusTopEnd",
            BOX_CORNER_RADIUS_BOTTOM_START to "boxCornerRadiusBottomStart",
            BOX_CORNER_RADIUS_BOTTOM_END to "boxCornerRadiusBottomEnd",
            BOX_BACKGROUND_COLOR to "boxBackgroundColor",
            BOX_STROKE_COLOR to "boxStrokeColor",
            BOX_STROKE_WIDTH to "boxStrokeWidth",
            HINT_ENABLED to "hintEnabled",
            HINT_ANIMATION_ENABLED to "hintAnimationEnabled",
            PLACEHOLDER_TEXT to "placeholderText",
            START_ICON_DRAWABLE to "startIconDrawable",
            END_ICON_DRAWABLE to "endIconDrawable",
            PREFIX_TEXT to "prefixText",
            SUFFIX_TEXT to "suffixText",
            BOX_STROKE_WIDTH_FOCUSED to "boxStrokeWidthFocused",
            CHIP_TEXT to "chipText",
            CHIP_ICON to "chipIcon",
            CHIP_ICON_ENABLED to "chipIconEnabled",
            CLOSE_ICON to "closeIcon",
            CLOSE_ICON_ENABLED to "closeIconEnabled",
            CHIP_BACKGROUND_COLOR to "chipBackgroundColor",
            CHIP_STROKE_COLOR to "chipStrokeColor",
            CHIP_STROKE_WIDTH to "chipStrokeWidth",
            CHECKED_ICON to "checkedIcon",
            CHECKED_ICON_VISIBLE to "checkedIconVisible",
            CHIP_CORNER_RADIUS to "chipCornerRadius",
            CHIP_MIN_HEIGHT to "chipMinHeight",
            CHIP_SPACING to "chipSpacing",
            CLOSE_ICON_END_PADDING to "closeIconEndPadding",
            CLOSE_ICON_START_PADDING to "closeIconStartPadding",
            CLOSE_ICON_SIZE to "closeIconSize",
            CHIP_MIN_TOUCH_TARGET_SIZE to "chipMinTouchTargetSize",
            CHECKED_ICON_TINT to "checkedIconTint",
            CHIP_SPACING_HORIZONTAL to "chipSpacingHorizontal",
            CHIP_SPACING_VERTICAL to "chipSpacingVertical",
            SINGLE_SELECTION to "singleSelection",
            SELECTION_REQUIRED to "selectionRequired",
            CHIP_GROUP_SINGLE_LINE to "chipGroupSingleLine",
            ITEM_ICON_TINT to "itemIconTint",
            ITEM_TEXT_COLOR to "itemTextColor",
            ITEM_RIPPLE_COLOR to "itemRippleColor",
            ITEM_BACKGROUND to "itemBackground",
            LABEL_VISIBILITY_MODE to "labelVisibilityMode",
            TAB_GRAVITY to "tabGravity",
            TAB_MODE to "tabMode",
            TAB_INDICATOR_COLOR to "tabIndicatorColor",
            TAB_INDICATOR_HEIGHT to "tabIndicatorHeight",
            TAB_TEXT_COLOR to "tabTextColor",
            TAB_SELECTED_TEXT_COLOR to "tabSelectedTextColor",
            TAB_RIPPLE_COLOR to "tabRippleColor",
            TAB_INDICATOR_FULL_WIDTH to "tabIndicatorFullWidth",
            TAB_INLINE_LABEL to "tabInlineLabel",
            TAB_MULTI_SELECT to "tabMultiSelect",
            TAB_INDICATOR_ANIMATION_DURATION to "tabIndicatorAnimationDuration",
            TAB_BACKGROUND to "tabBackground",
            TAB_UNBOUNDED_RIPPLE to "tabUnboundedRipple",

            // CardView (1400-1412)
            CARD_CORNER_RADIUS to "cardCornerRadius",
            CARD_ELEVATION to "cardElevation",
            CARD_BACKGROUND_COLOR to "cardBackgroundColor",
            CARD_PREVENT_CORNER_OVERLAP to "cardPreventCornerOverlap",
            CARD_USE_COMPAT_PADDING to "cardUseCompatPadding",
            CONTENT_PADDING to "contentPadding",
            CONTENT_PADDING_LEFT to "contentPaddingLeft",
            CONTENT_PADDING_TOP to "contentPaddingTop",
            CONTENT_PADDING_RIGHT to "contentPaddingRight",
            CONTENT_PADDING_BOTTOM to "contentPaddingBottom",
            CONTENT_PADDING_START to "contentPaddingStart",
            CONTENT_PADDING_END to "contentPaddingEnd",
            CARD_MAX_ELEVATION to "cardMaxElevation",

            // FlexboxLayout (1420-1429)
            FLEX_DIRECTION to "flexDirection",
            FLEX_WRAP to "flexWrap",
            JUSTIFY_CONTENT to "justifyContent",
            ALIGN_ITEMS to "alignItems",
            ALIGN_CONTENT to "alignContent",
            ORDER to "order",
            FLEX_GROW to "flexGrow",
            FLEX_SHRINK to "flexShrink",
            ALIGN_SELF to "alignSelf",
            FLEX_BASIS_PERCENT to "flexBasisPercent",

            // GridLayout (1440-1443)
            GRID_COLUMN_COUNT to "gridColumnCount",
            GRID_ROW_COUNT to "gridRowCount",
            GRID_ALIGNMENT_MODE to "gridAlignmentMode",
            USE_DEFAULT_MARGINS to "useDefaultMargins"
        )
    }

    /**
     * Resolves a string attribute name to its integer ID.
     *
     * Checks built-in attributes first via [fromStringInline], then falls back to
     * the custom attribute registry.
     *
     * @param key The string attribute name (e.g. "text", "visibility").
     * @return The integer attribute ID, or 0 if the attribute is unknown.
     */
    @JvmStatic
    fun fromString(key: String): Int = fromStringInline(key)

    /**
     * Alias for [fromString]. Resolves a string attribute name to its integer ID.
     *
     * @param name The string attribute name.
     * @return The integer attribute ID, or 0 if unknown.
     */
    @JvmStatic
    fun forName(name: String): Int = fromString(name)

    /**
     * Registers a custom attribute and returns its unique integer ID.
     *
     * If the attribute was previously registered, returns the existing ID. Custom IDs
     * are assigned sequentially starting from [CUSTOM_ATTR_START].
     *
     * @param name The custom attribute name.
     * @return The unique integer ID for this custom attribute.
     */
    @JvmStatic
    fun registerCustomAttr(name: String): Int = CustomAttributes.registerCustomAttr(name)

    /**
     * Returns the string name for the given attribute ID.
     *
     * Checks built-in attributes first, then custom attributes.
     *
     * @param id The integer attribute ID.
     * @return The string name, or `null` if the ID is unknown.
     */
    @JvmStatic
    fun nameFor(id: Int): String? = nameMap[id] ?: CustomAttributes.getCustomAttrName(id)

    /**
     * Alias for [nameFor]. Returns the string name for the given attribute ID.
     *
     * @param id The integer attribute ID.
     * @return The string name, or `null` if unknown.
     */
    @JvmStatic
    fun getName(id: Int): String? = nameFor(id)

    /**
     * Returns the number of registered custom attributes.
     *
     * @return The count of custom attributes currently registered.
     */
    @JvmStatic
    fun getCustomAttrCount(): Int = CustomAttributes.getCustomAttrCount()

    /**
     * Clears all custom attribute registrations and resets the ID counter.
     *
     * Built-in attributes are unaffected. Typically called during teardown or reinitialization.
     */
    @JvmStatic
    fun clearCustomAttrs() {
        CustomAttributes.clearCustomAttrs()
    }

    /**
     * Resolves a string attribute name to its integer ID with a hash lookup in the
     * same table that [nameFor] uses. Falls back to [CustomAttributes] for unknown names.
     *
     * @param key The string attribute name (e.g. "text", "visibility").
     * @return The integer attribute ID, or 0 if the attribute is unknown.
     */
    @JvmStatic
    fun fromStringInline(key: String): Int =
        idMap[key] ?: CustomAttributes.getCustomAttrId(key) ?: 0
}
