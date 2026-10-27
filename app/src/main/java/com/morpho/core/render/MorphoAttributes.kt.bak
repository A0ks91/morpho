package com.morpho.core.render

import java.util.concurrent.ConcurrentHashMap

/**
 * Inline value class wrapping an integer attribute ID for type-safe attribute key usage.
 *
 * Prevents accidental mixing of attribute IDs with other integer parameters at compile time,
 * while having zero runtime overhead due to JVM inline class optimization.
 *
 * @property id The integer attribute ID (see [Attr] constants).
 */
@JvmInline
value class AttrKey(val id: Int)

/**
 * Inline value class representing a dimension in pixels for Morpho layout parameters.
 *
 * Provides named constants for special dimension values and a zero constant.
 *
 * @property px The dimension value in pixels.
 */
@JvmInline
value class Dim(val px: Int) {
    /** Companion object containing special dimension constants. */
    companion object {
        /** Sentinel value indicating the view should match its parent's size. */
        const val MATCH_PARENT = -1

        /** Sentinel value indicating the view should wrap its content. */
        const val WRAP_CONTENT = -2

        /** A zero-pixel dimension constant. */
        val ZERO = Dim(0)
    }
}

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
 * - **1000+**: Custom attributes (registered at runtime)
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
    // ── Common (1–99) ───────────────────────────────────────────────────────

    /** Attribute ID for view visibility (visible, invisible, gone). */
    const val VISIBILITY = 1

    /** Attribute ID for view alpha (0.0 – 1.0 opacity). */
    const val ALPHA = 2

    /** Attribute ID for the view's background drawable or color. */
    const val BACKGROUND = 3

    /** Attribute ID for uniform padding on all sides. */
    const val PADDING = 4

    /** Attribute ID for left padding in pixels. */
    const val PADDING_LEFT = 5

    /** Attribute ID for top padding in pixels. */
    const val PADDING_TOP = 6

    /** Attribute ID for right padding in pixels. */
    const val PADDING_RIGHT = 7

    /** Attribute ID for bottom padding in pixels. */
    const val PADDING_BOTTOM = 8

    /** Attribute ID for view enabled state. */
    const val ENABLED = 9

    /** Attribute ID for view clickability. */
    const val CLICKABLE = 10

    /** Attribute ID for view long-clickable state. */
    const val LONG_CLICKABLE = 11

    /** Attribute ID for view focusable state. */
    const val FOCUSABLE = 12

    /** Attribute ID for view focusable-in-touch-mode state. */
    const val FOCUSABLE_IN_TOUCH_MODE = 13

    /** Attribute ID for view elevation in pixels. */
    const val ELEVATION = 14

    /** Attribute ID for start padding in pixels. */
    const val PADDING_START = 15

    /** Attribute ID for end padding in pixels. */
    const val PADDING_END = 16

    /** Attribute ID for horizontal padding (start + end). */
    const val PADDING_HORIZONTAL = 17

    /** Attribute ID for vertical padding (top + bottom). */
    const val PADDING_VERTICAL = 18

    /** Attribute ID for the view's foreground drawable or color. */
    const val FOREGROUND = 19

    /** Attribute ID for minimum width in pixels. */
    const val MIN_WIDTH = 20

    /** Attribute ID for minimum height in pixels. */
    const val MIN_HEIGHT = 21

    /** Attribute ID for overscroll mode. */
    const val OVER_SCROLL_MODE = 22

    /** Attribute ID for importance for accessibility. */
    const val IMPORTANT_FOR_ACCESSIBILITY = 23

    /** Attribute ID for layer type (none, software, hardware). */
    const val LAYER_TYPE = 24

    /** Attribute ID for transition name (shared element transitions). */
    const val TRANSITION_NAME = 25

    /** Attribute ID for fitting system windows insets. */
    const val FITS_SYSTEM_WINDOWS = 26

    /** Attribute ID for clipping content to padding area. */
    const val CLIP_TO_PADDING = 27

    // ── Text (100–199) ──────────────────────────────────────────────────────

    /** Attribute ID for text content (CharSequence). */
    const val TEXT = 100

    /** Attribute ID for text size (in pixels or sp). */
    const val TEXT_SIZE = 101

    /** Attribute ID for text color (ARGB integer). */
    const val TEXT_COLOR = 102

    /** Attribute ID for text all-caps transformation. */
    const val TEXT_ALL_CAPS = 103

    /** Attribute ID for hint text (placeholder). */
    const val HINT = 104

    /** Attribute ID for hint text color (ARGB integer). */
    const val TEXT_COLOR_HINT = 105

    /** Attribute ID for font family (typeface). */
    const val FONT_FAMILY = 106

    /** Attribute ID for letter spacing in em units. */
    const val LETTER_SPACING = 107

    /** Attribute ID for extra line spacing in pixels. */
    const val LINE_SPACING_EXTRA = 108

    /** Attribute ID for line spacing multiplier. */
    const val LINE_SPACING_MULTIPLIER = 109

    /** Attribute ID for text shadow color (ARGB integer). */
    const val SHADOW_COLOR = 110

    /** Attribute ID for text shadow horizontal offset in pixels. */
    const val SHADOW_DX = 111

    /** Attribute ID for text shadow vertical offset in pixels. */
    const val SHADOW_DY = 112

    /** Attribute ID for text shadow blur radius in pixels. */
    const val SHADOW_RADIUS = 113

    /** Attribute ID for horizontal text scale factor. */
    const val TEXT_SCALE_X = 114

    /** Attribute ID for text style (normal, bold, italic). */
    const val TEXT_STYLE = 115

    /** Attribute ID for maximum number of lines. */
    const val MAX_LINES = 116

    /** Attribute ID for single-line mode. */
    const val SINGLE_LINE = 117

    /** Attribute ID for input type (text, number, password, etc.). */
    const val INPUT_TYPE = 118

    /** Attribute ID for cursor visibility state. */
    const val CURSOR_VISIBLE = 119

    /** Attribute ID for maximum character length. */
    const val MAX_LENGTH = 120

    /** Attribute ID for editability state. */
    const val EDITABLE = 121

    // ── Image (200–299) ─────────────────────────────────────────────────────

    /** Attribute ID for image scale type (centerCrop, fitCenter, etc.). */
    const val SCALE_TYPE = 200

    /** Attribute ID for image source (URL, resource reference). */
    const val SRC = 201

    /** Attribute ID for adjusting view bounds to match image aspect ratio. */
    const val ADJUST_VIEW_BOUNDS = 202

    /** Attribute ID for cropping image to padding area. */
    const val CROP_TO_PADDING = 203

    /** Attribute ID for maximum image width in pixels. */
    const val MAX_WIDTH = 204

    /** Attribute ID for maximum image height in pixels. */
    const val MAX_HEIGHT = 205

    // ── Layout (300–399) ────────────────────────────────────────────────────

    /** Attribute ID for layout orientation (horizontal, vertical). */
    const val ORIENTATION = 300

    /** Attribute ID for layout gravity or text alignment. */
    const val GRAVITY = 301

    /** Attribute ID for child layout gravity within a parent. */
    const val LAYOUT_GRAVITY = 302

    /** Attribute ID for uniform layout margin on all sides. */
    const val LAYOUT_MARGIN = 303

    /** Attribute ID for left layout margin in pixels. */
    const val LAYOUT_MARGIN_LEFT = 304

    /** Attribute ID for top layout margin in pixels. */
    const val LAYOUT_MARGIN_TOP = 305

    /** Attribute ID for right layout margin in pixels. */
    const val LAYOUT_MARGIN_RIGHT = 306

    /** Attribute ID for bottom layout margin in pixels. */
    const val LAYOUT_MARGIN_BOTTOM = 307

    /** Attribute ID for start layout margin in pixels. */
    const val LAYOUT_MARGIN_START = 308

    /** Attribute ID for end layout margin in pixels. */
    const val LAYOUT_MARGIN_END = 309

    /** Attribute ID for layout weight (LinearLayout). */
    const val WEIGHT = 310

    /** Attribute ID for filling the viewport (ScrollView). */
    const val FILL_VIEWPORT = 311

    /** Attribute ID for measuring all children during layout. */
    const val MEASURE_ALL_CHILDREN = 312

    // ── Events (400–499) ────────────────────────────────────────────────────

    /** Attribute ID for click event handler. */
    const val ON_CLICK = 400

    /** Attribute ID for long-click event handler. */
    const val ON_LONG_CLICK = 401

    /** Attribute ID for focus change event handler. */
    const val ON_FOCUS_CHANGE = 402

    /** Attribute ID for text changed event handler. */
    const val ON_TEXT_CHANGED = 403

    // ── Accessibility (500–599) ─────────────────────────────────────────────

    /** Attribute ID for content description (accessibility). */
    const val CONTENT_DESCRIPTION = 500

    /** Attribute ID for next focus-down navigation target. */
    const val NEXT_FOCUS_DOWN = 501

    /** Attribute ID for next focus-up navigation target. */
    const val NEXT_FOCUS_UP = 502

    /** Attribute ID for next focus-left navigation target. */
    const val NEXT_FOCUS_LEFT = 503

    /** Attribute ID for next focus-right navigation target. */
    const val NEXT_FOCUS_RIGHT = 504

    /** Attribute ID for next focus-forward navigation target. */
    const val NEXT_FOCUS_FORWARD = 505

    // ── Transforms (600–699) ────────────────────────────────────────────────

    /** Attribute ID for horizontal translation in pixels. */
    const val TRANSLATION_X = 600

    /** Attribute ID for vertical translation in pixels. */
    const val TRANSLATION_Y = 601

    /** Attribute ID for depth translation (elevation shadow). */
    const val TRANSLATION_Z = 602

    /** Attribute ID for horizontal scale factor. */
    const val SCALE_X = 603

    /** Attribute ID for vertical scale factor. */
    const val SCALE_Y = 604

    /** Attribute ID for Z-axis rotation in degrees. */
    const val ROTATION = 605

    /** Attribute ID for X-axis rotation in degrees. */
    const val ROTATION_X = 606

    /** Attribute ID for Y-axis rotation in degrees. */
    const val ROTATION_Y = 607

    /** Attribute ID for transform pivot X coordinate in pixels. */
    const val TRANSFORM_PIVOT_X = 608

    /** Attribute ID for transform pivot Y coordinate in pixels. */
    const val TRANSFORM_PIVOT_Y = 609

    // ── ViewGroup (700–799) ─────────────────────────────────────────────────

    /** Attribute ID for clipping children to parent bounds. */
    const val CLIP_CHILDREN = 700

    /** Attribute ID for animating layout changes (add/remove). */
    const val ANIMATE_LAYOUT_CHANGES = 701

    /** Attribute ID for splitting touch events across parents. */
    const val SPLIT_MOTION_EVENTS = 702

    /** Attribute ID for layout animation controller. */
    const val LAYOUT_ANIMATION = 703

    // ── Widget (800–899) ────────────────────────────────────────────────────

    /** Attribute ID for Switch text when in ON state. */
    const val SWITCH_TEXT_ON = 800

    /** Attribute ID for Switch text when in OFF state. */
    const val SWITCH_TEXT_OFF = 801

    /** Attribute ID for progress value. */
    const val PROGRESS = 802

    /** Attribute ID for maximum progress value. */
    const val PROGRESS_MAX = 803

    /** Attribute ID for number of columns (GridView). */
    const val NUM_COLUMNS = 804

    /** Attribute ID for column width (GridView). */
    const val COLUMN_WIDTH = 805

    /** Attribute ID for horizontal spacing between grid items. */
    const val HORIZONTAL_SPACING = 806

    /** Attribute ID for vertical spacing between grid items. */
    const val VERTICAL_SPACING = 807

    /** Attribute ID for stretch mode (GridView). */
    const val STRETCH_MODE = 808

    /** Attribute ID for checked state (CheckBox, RadioButton). */
    const val CHECKED = 809

    /** Attribute ID for rating value (RatingBar). */
    const val RATING = 810

    // ── ConstraintLayout (900–999) ──────────────────────────────────────────

    /** Attribute ID for constraining left edge to another view's left edge. */
    const val CONSTRAIN_LEFT_TO_LEFT = 900

    /** Attribute ID for constraining left edge to another view's right edge. */
    const val CONSTRAIN_LEFT_TO_RIGHT = 901

    /** Attribute ID for constraining right edge to another view's left edge. */
    const val CONSTRAIN_RIGHT_TO_LEFT = 902

    /** Attribute ID for constraining right edge to another view's right edge. */
    const val CONSTRAIN_RIGHT_TO_RIGHT = 903

    /** Attribute ID for constraining top edge to another view's top edge. */
    const val CONSTRAIN_TOP_TO_TOP = 904

    /** Attribute ID for constraining top edge to another view's bottom edge. */
    const val CONSTRAIN_TOP_TO_BOTTOM = 905

    /** Attribute ID for constraining bottom edge to another view's top edge. */
    const val CONSTRAIN_BOTTOM_TO_TOP = 906

    /** Attribute ID for constraining bottom edge to another view's bottom edge. */
    const val CONSTRAIN_BOTTOM_TO_BOTTOM = 907

    /** Attribute ID for constraining start edge to another view's start edge. */
    const val CONSTRAIN_START_TO_START = 908

    /** Attribute ID for constraining start edge to another view's end edge. */
    const val CONSTRAIN_START_TO_END = 909

    /** Attribute ID for constraining end edge to another view's start edge. */
    const val CONSTRAIN_END_TO_START = 910

    /** Attribute ID for constraining end edge to another view's end edge. */
    const val CONSTRAIN_END_TO_END = 911

    /** Attribute ID for constraining baseline to another view's baseline. */
    const val CONSTRAIN_BASELINE_TO_BASELINE = 912

    /** Attribute ID for horizontal bias (0.0 – 1.0) in constraint layout. */
    const val CONSTRAIN_HORIZONTAL_BIAS = 913

    /** Attribute ID for vertical bias (0.0 – 1.0) in constraint layout. */
    const val CONSTRAIN_VERTICAL_BIAS = 914

    /** Attribute ID for width percent constraint. */
    const val CONSTRAIN_WIDTH_PERCENT = 915

    /** Attribute ID for height percent constraint. */
    const val CONSTRAIN_HEIGHT_PERCENT = 916

    /** Attribute ID for dimension ratio (W:H or H:W). */
    const val CONSTRAIN_DIMENSION_RATIO = 917

    /** Attribute ID for horizontal chain style (spread, spread_inside, packed). */
    const val CONSTRAIN_HORIZONTAL_CHAIN_STYLE = 918

    /** Attribute ID for vertical chain style (spread, spread_inside, packed). */
    const val CONSTRAIN_VERTICAL_CHAIN_STYLE = 919

    /** Attribute ID for constrained width (wrap, match, fixed, percent). */
    const val CONSTRAIN_WIDTH = 920

    /** Attribute ID for constrained height (wrap, match, fixed, percent). */
    const val CONSTRAIN_HEIGHT = 921

    // ── Material (1300–1319) ────────────────────────────────────────────────

    /** Attribute ID for corner radius in pixels (MaterialButton, CardView). */
    const val CORNER_RADIUS = 1300

    /** Attribute ID for ripple color (MaterialButton, FAB, BottomNav). */
    const val RIPPLE_COLOR = 1301

    /** Attribute ID for background tint color (MaterialButton, FAB). */
    const val BACKGROUND_TINT = 1302

    /** Attribute ID for stroke color (MaterialButton, Chip). */
    const val STROKE_COLOR = 1303

    /** Attribute ID for stroke width in pixels (MaterialButton, Chip). */
    const val STROKE_WIDTH = 1304

    /** Attribute ID for icon drawable reference (MaterialButton, FAB). */
    const val ICON = 1305

    /** Attribute ID for icon gravity (MaterialButton: start/end/top/bottom). */
    const val ICON_GRAVITY = 1306

    /** Attribute ID for icon tint color (MaterialButton, FAB). */
    const val ICON_TINT = 1307

    /** Attribute ID for icon size in pixels (MaterialButton, FAB). */
    const val ICON_SIZE = 1308

    /** Attribute ID for FAB size mode (mini, normal, auto). */
    const val FAB_SIZE = 1309

    /** Attribute ID for shape appearance overlay style. */
    const val SHAPE_APPEARANCE = 1310

    /** Attribute ID for elevation overlay enabled state (Material components). */
    const val ELEVATION_OVERLAY_ENABLED = 1311

    /** Attribute ID for ensuring minimum touch target size (MaterialButton, Chip). */
    const val ENSURE_MIN_TOUCH_TARGET_SIZE = 1312

    /** Attribute ID for background tint list color state (MaterialButton, FAB). */
    const val BACKGROUND_TINT_LIST = 1313

    /** Attribute ID for stroke tint color (MaterialButton). */
    const val STROKE_TINT = 1314

    /** Attribute ID for icon tint list color state (MaterialButton). */
    const val ICON_TINT_LIST = 1315

    // ── TextInputLayout (1320–1339) ────────────────────────────────────────

    /** Attribute ID for helper text displayed below the input. */
    const val HELPER_TEXT = 1320

    /** Attribute ID for error text displayed below the input. */
    const val ERROR_TEXT = 1321

    /** Attribute ID for enabling the character counter. */
    const val COUNTER_ENABLED = 1322

    /** Attribute ID for maximum character count for the counter. */
    const val COUNTER_MAX_LENGTH = 1323

    /** Attribute ID for box background mode (none, outline, filled). */
    const val BOX_BACKGROUND_MODE = 1324

    /** Attribute ID for box corner radius top-start. */
    const val BOX_CORNER_RADIUS_TOP_START = 1325

    /** Attribute ID for box corner radius top-end. */
    const val BOX_CORNER_RADIUS_TOP_END = 1326

    /** Attribute ID for box corner radius bottom-start. */
    const val BOX_CORNER_RADIUS_BOTTOM_START = 1327

    /** Attribute ID for box corner radius bottom-end. */
    const val BOX_CORNER_RADIUS_BOTTOM_END = 1328

    /** Attribute ID for box background color. */
    const val BOX_BACKGROUND_COLOR = 1329

    /** Attribute ID for box stroke color. */
    const val BOX_STROKE_COLOR = 1330

    /** Attribute ID for box stroke width in pixels. */
    const val BOX_STROKE_WIDTH = 1331

    /** Attribute ID for enabling hint behavior. */
    const val HINT_ENABLED = 1332

    /** Attribute ID for enabling hint animation. */
    const val HINT_ANIMATION_ENABLED = 1333

    /** Attribute ID for placeholder text when input is empty. */
    const val PLACEHOLDER_TEXT = 1334

    /** Attribute ID for start icon drawable reference. */
    const val START_ICON_DRAWABLE = 1335

    /** Attribute ID for end icon drawable reference. */
    const val END_ICON_DRAWABLE = 1336

    /** Attribute ID for prefix text displayed before input. */
    const val PREFIX_TEXT = 1337

    /** Attribute ID for suffix text displayed after input. */
    const val SUFFIX_TEXT = 1338

    /** Attribute ID for box stroke width focused in pixels. */
    const val BOX_STROKE_WIDTH_FOCUSED = 1339

    // ── Chip (1340–1359) ──────────────────────────────────────────────────

    /** Attribute ID for chip text label. */
    const val CHIP_TEXT = 1340

    /** Attribute ID for chip icon drawable reference. */
    const val CHIP_ICON = 1341

    /** Attribute ID for chip icon visibility toggle. */
    const val CHIP_ICON_ENABLED = 1342

    /** Attribute ID for close icon drawable reference. */
    const val CLOSE_ICON = 1343

    /** Attribute ID for close icon visibility toggle. */
    const val CLOSE_ICON_ENABLED = 1344

    /** Attribute ID for chip background color. */
    const val CHIP_BACKGROUND_COLOR = 1345

    /** Attribute ID for chip stroke color. */
    const val CHIP_STROKE_COLOR = 1346

    /** Attribute ID for chip stroke width in pixels. */
    const val CHIP_STROKE_WIDTH = 1347

    /** Attribute ID for checked icon drawable reference. */
    const val CHECKED_ICON = 1348

    /** Attribute ID for checked icon visibility toggle. */
    const val CHECKED_ICON_VISIBLE = 1349

    /** Attribute ID for chip corner radius in pixels. */
    const val CHIP_CORNER_RADIUS = 1350

    /** Attribute ID for chip minimum height in pixels. */
    const val CHIP_MIN_HEIGHT = 1351

    /** Attribute ID for chip spacing in pixels. */
    const val CHIP_SPACING = 1352

    /** Attribute ID for close icon end padding in pixels. */
    const val CLOSE_ICON_END_PADDING = 1353

    /** Attribute ID for close icon start padding in pixels. */
    const val CLOSE_ICON_START_PADDING = 1354

    /** Attribute ID for close icon size in pixels. */
    const val CLOSE_ICON_SIZE = 1355

    /** Attribute ID for chip min touch target size in pixels. */
    const val CHIP_MIN_TOUCH_TARGET_SIZE = 1356

    /** Attribute ID for checked icon tint color state. */
    const val CHECKED_ICON_TINT = 1357

    // ── ChipGroup (1360–1369) ─────────────────────────────────────────────

    /** Attribute ID for horizontal spacing between chips. */
    const val CHIP_SPACING_HORIZONTAL = 1360

    /** Attribute ID for vertical spacing between chips. */
    const val CHIP_SPACING_VERTICAL = 1361

    /** Attribute ID for single selection mode toggle. */
    const val SINGLE_SELECTION = 1362

    /** Attribute ID for requiring a selection in the group. */
    const val SELECTION_REQUIRED = 1363

    /** Attribute ID for single line chip wrapping toggle. */
    const val CHIP_GROUP_SINGLE_LINE = 1364

    // ── BottomNavigationView (1370–1379) ──────────────────────────────────

    /** Attribute ID for item icon tint color state. */
    const val ITEM_ICON_TINT = 1370

    /** Attribute ID for item text color state. */
    const val ITEM_TEXT_COLOR = 1371

    /** Attribute ID for item ripple color. */
    const val ITEM_RIPPLE_COLOR = 1372

    /** Attribute ID for item background drawable. */
    const val ITEM_BACKGROUND = 1373

    /** Attribute ID for label visibility mode (selected, unlabeled, auto, labeled). */
    const val LABEL_VISIBILITY_MODE = 1374

    // ── TabLayout (1380–1399) ─────────────────────────────────────────────

    /** Attribute ID for tab gravity (center, fill). */
    const val TAB_GRAVITY = 1380

    /** Attribute ID for tab mode (fixed, scrollable). */
    const val TAB_MODE = 1381

    /** Attribute ID for tab indicator color. */
    const val TAB_INDICATOR_COLOR = 1382

    /** Attribute ID for tab indicator height in pixels. */
    const val TAB_INDICATOR_HEIGHT = 1383

    /** Attribute ID for tab text color state. */
    const val TAB_TEXT_COLOR = 1384

    /** Attribute ID for tab selected text color. */
    const val TAB_SELECTED_TEXT_COLOR = 1385

    /** Attribute ID for tab ripple color state. */
    const val TAB_RIPPLE_COLOR = 1386

    /** Attribute ID for tab indicator full width toggle. */
    const val TAB_INDICATOR_FULL_WIDTH = 1387

    /** Attribute ID for tab inline label toggle. */
    const val TAB_INLINE_LABEL = 1388

    /** Attribute ID for tab multi-select toggle. */
    const val TAB_MULTI_SELECT = 1389

    /** Attribute ID for tab indicator animation duration in milliseconds. */
    const val TAB_INDICATOR_ANIMATION_DURATION = 1390

    /** Attribute ID for tab background drawable. */
    const val TAB_BACKGROUND = 1391

    /** Attribute ID for tab unbounded ripple toggle. */
    const val TAB_UNBOUNDED_RIPPLE = 1392

    // ── CardView (1400–1419) ──────────────────────────────────────────────

    /** Attribute ID for card corner radius in pixels. */
    const val CARD_CORNER_RADIUS = 1400

    /** Attribute ID for card elevation in pixels. */
    const val CARD_ELEVATION = 1401

    /** Attribute ID for card background color. */
    const val CARD_BACKGROUND_COLOR = 1402

    /** Attribute ID for preventing corner overlap with content. */
    const val CARD_PREVENT_CORNER_OVERLAP = 1403

    /** Attribute ID for using compat padding on pre-Lollipop. */
    const val CARD_USE_COMPAT_PADDING = 1404

    /** Attribute ID for content padding in pixels. */
    const val CONTENT_PADDING = 1405

    /** Attribute ID for content left padding in pixels. */
    const val CONTENT_PADDING_LEFT = 1406

    /** Attribute ID for content top padding in pixels. */
    const val CONTENT_PADDING_TOP = 1407

    /** Attribute ID for content right padding in pixels. */
    const val CONTENT_PADDING_RIGHT = 1408

    /** Attribute ID for content bottom padding in pixels. */
    const val CONTENT_PADDING_BOTTOM = 1409

    /** Attribute ID for content start padding in pixels. */
    const val CONTENT_PADDING_START = 1410

    /** Attribute ID for content end padding in pixels. */
    const val CONTENT_PADDING_END = 1411

    /** Attribute ID for card max elevation in pixels. */
    const val CARD_MAX_ELEVATION = 1412

    // ── FlexboxLayout (1420–1439) ─────────────────────────────────────────

    /** Attribute ID for flex direction (row, row_reverse, column, column_reverse). */
    const val FLEX_DIRECTION = 1420

    /** Attribute ID for flex wrap (nowrap, wrap, wrap_reverse). */
    const val FLEX_WRAP = 1421

    /** Attribute ID for justify content (flex_start, flex_end, center, space_between, space_around, space_evenly). */
    const val JUSTIFY_CONTENT = 1422

    /** Attribute ID for align items (flex_start, flex_end, center, stretch, baseline). */
    const val ALIGN_ITEMS = 1423

    /** Attribute ID for align content (flex_start, flex_end, center, stretch, space_between, space_around). */
    const val ALIGN_CONTENT = 1424

    /** Attribute ID for child flex order. */
    const val ORDER = 1425

    /** Attribute ID for child flex grow factor. */
    const val FLEX_GROW = 1426

    /** Attribute ID for child flex shrink factor. */
    const val FLEX_SHRINK = 1427

    /** Attribute ID for child align self override. */
    const val ALIGN_SELF = 1428

    /** Attribute ID for child flex basis percent. */
    const val FLEX_BASIS_PERCENT = 1429

    // ── GridLayout (1440–1459) ────────────────────────────────────────────

    /** Attribute ID for grid column count. */
    const val GRID_COLUMN_COUNT = 1440

    /** Attribute ID for grid row count. */
    const val GRID_ROW_COUNT = 1441

    /** Attribute ID for grid alignment mode (bounds, margins). */
    const val GRID_ALIGNMENT_MODE = 1442

    /** Attribute ID for using default margins in grid. */
    const val USE_DEFAULT_MARGINS = 1443

    // ── Custom Attrs (1000+) ────────────────────────────────────────────────

    /** Starting ID for custom attributes. KSP-generated code uses this range. */
    const val CUSTOM_ATTR_START = 1000

    // attrMap (string→int forward lookup) was removed: fromStringInline() with a when-chain
    // is faster and zero-allocation. attrMap cost ~230 Entry objects at class-load time.

    /**
     * Reverse lookup map: integer ID → string attribute name.
     * Used for debugging, logging, and serialization back to JSON.
     */
    private val nameMap: HashMap<Int, String> by lazy(LazyThreadSafetyMode.NONE) {
        hashMapOf(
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
        FITS_SYSTEM_WINDOWS to "fitsSystemWindows",
        CLIP_TO_PADDING to "clipToPadding",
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
        SCALE_TYPE to "scaleType",
        SRC to "src",
        ADJUST_VIEW_BOUNDS to "adjustViewBounds",
        CROP_TO_PADDING to "cropToPadding",
        MAX_WIDTH to "maxWidth",
        MAX_HEIGHT to "maxHeight",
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
        ON_CLICK to "onClick",
        ON_LONG_CLICK to "onLongClick",
        ON_FOCUS_CHANGE to "onFocusChange",
        ON_TEXT_CHANGED to "onTextChanged",
        CONTENT_DESCRIPTION to "contentDescription",
        NEXT_FOCUS_DOWN to "nextFocusDown",
        NEXT_FOCUS_UP to "nextFocusUp",
        NEXT_FOCUS_LEFT to "nextFocusLeft",
        NEXT_FOCUS_RIGHT to "nextFocusRight",
        NEXT_FOCUS_FORWARD to "nextFocusForward",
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
        CLIP_CHILDREN to "clipChildren",
        ANIMATE_LAYOUT_CHANGES to "animateLayoutChanges",
        SPLIT_MOTION_EVENTS to "splitMotionEvents",
        LAYOUT_ANIMATION to "layoutAnimation",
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
        GRID_COLUMN_COUNT to "gridColumnCount",
        GRID_ROW_COUNT to "gridRowCount",
        GRID_ALIGNMENT_MODE to "gridAlignmentMode",
        USE_DEFAULT_MARGINS to "useDefaultMargins"
        )
    }

    /**
     * Thread-safe map for custom attribute registrations. Keys are string names, values are integer IDs.
     */
    private val customAttrMap = ConcurrentHashMap<String, Int>()

    /**
     * Thread-safe reverse map for custom attributes: integer ID → string name.
     */
    private val idToName = ConcurrentHashMap<Int, String>()

    /**
     * Atomic counter for generating unique custom attribute IDs starting from [CUSTOM_ATTR_START].
     */
    private val nextCustomId = java.util.concurrent.atomic.AtomicInteger(CUSTOM_ATTR_START)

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
    fun registerCustomAttr(name: String): Int = customAttrMap.getOrPut(name) {
        // Atomically generate the next available custom attribute ID.
        val id = nextCustomId.getAndIncrement()
        // Store the reverse mapping for name lookup.
        idToName[id] = name
        id
    }

    /**
     * Returns the string name for the given attribute ID.
     *
     * Checks built-in attributes first, then custom attributes.
     *
     * @param id The integer attribute ID.
     * @return The string name, or `null` if the ID is unknown.
     */
    @JvmStatic
    fun nameFor(id: Int): String? = nameMap[id] ?: idToName[id]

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
    fun getCustomAttrCount(): Int = customAttrMap.size

    /**
     * Clears all custom attribute registrations and resets the ID counter.
     *
     * Built-in attributes are unaffected. Typically called during teardown or reinitialization.
     */
    @JvmStatic
    fun clearCustomAttrs() {
        customAttrMap.clear()
        idToName.clear()
        nextCustomId.set(CUSTOM_ATTR_START)
    }

    /**
     * Resolves a string attribute name to its integer ID using an inlined `when` expression.
     *
     * This method is optimized for the JIT by avoiding hash map lookups for built-in attributes.
     * Falls back to [customAttrMap] for unknown names.
     *
     * @param key The string attribute name (e.g. "text", "visibility").
     * @return The integer attribute ID, or 0 if the attribute is unknown.
     */
    @JvmStatic
    fun fromStringInline(key: String): Int {
        return when (key) {
            // Common attributes
            "visibility" -> VISIBILITY
            "alpha" -> ALPHA
            "background" -> BACKGROUND
            "padding" -> PADDING
            "paddingLeft" -> PADDING_LEFT
            "paddingTop" -> PADDING_TOP
            "paddingRight" -> PADDING_RIGHT
            "paddingBottom" -> PADDING_BOTTOM
            "enabled" -> ENABLED
            "clickable" -> CLICKABLE
            "longClickable" -> LONG_CLICKABLE
            "focusable" -> FOCUSABLE
            "focusableInTouchMode" -> FOCUSABLE_IN_TOUCH_MODE
            "elevation" -> ELEVATION
            "paddingStart" -> PADDING_START
            "paddingEnd" -> PADDING_END
            "paddingHorizontal" -> PADDING_HORIZONTAL
            "paddingVertical" -> PADDING_VERTICAL
            "foreground" -> FOREGROUND
            "minWidth" -> MIN_WIDTH
            "minHeight" -> MIN_HEIGHT
            "overScrollMode" -> OVER_SCROLL_MODE
            "importantForAccessibility" -> IMPORTANT_FOR_ACCESSIBILITY
            "layerType" -> LAYER_TYPE
            "transitionName" -> TRANSITION_NAME
            "fitsSystemWindows" -> FITS_SYSTEM_WINDOWS
            "clipToPadding" -> CLIP_TO_PADDING
            // Text attributes
            "text" -> TEXT
            "textSize" -> TEXT_SIZE
            "textColor" -> TEXT_COLOR
            "textAllCaps" -> TEXT_ALL_CAPS
            "hint" -> HINT
            "textColorHint" -> TEXT_COLOR_HINT
            "fontFamily" -> FONT_FAMILY
            "letterSpacing" -> LETTER_SPACING
            "lineSpacingExtra" -> LINE_SPACING_EXTRA
            "lineSpacingMultiplier" -> LINE_SPACING_MULTIPLIER
            "shadowColor" -> SHADOW_COLOR
            "shadowDx" -> SHADOW_DX
            "shadowDy" -> SHADOW_DY
            "shadowRadius" -> SHADOW_RADIUS
            "textScaleX" -> TEXT_SCALE_X
            "textStyle" -> TEXT_STYLE
            "maxLines" -> MAX_LINES
            "singleLine" -> SINGLE_LINE
            "inputType" -> INPUT_TYPE
            "cursorVisible" -> CURSOR_VISIBLE
            "maxLength" -> MAX_LENGTH
            "editable" -> EDITABLE
            // Image attributes
            "scaleType" -> SCALE_TYPE
            "src" -> SRC
            "adjustViewBounds" -> ADJUST_VIEW_BOUNDS
            "cropToPadding" -> CROP_TO_PADDING
            "maxWidth" -> MAX_WIDTH
            "maxHeight" -> MAX_HEIGHT
            // Layout attributes
            "orientation" -> ORIENTATION
            "gravity" -> GRAVITY
            "layoutGravity" -> LAYOUT_GRAVITY
            "layoutMargin" -> LAYOUT_MARGIN
            "layoutMarginLeft" -> LAYOUT_MARGIN_LEFT
            "layoutMarginTop" -> LAYOUT_MARGIN_TOP
            "layoutMarginRight" -> LAYOUT_MARGIN_RIGHT
            "layoutMarginBottom" -> LAYOUT_MARGIN_BOTTOM
            "layoutMarginStart" -> LAYOUT_MARGIN_START
            "layoutMarginEnd" -> LAYOUT_MARGIN_END
            "weight" -> WEIGHT
            "fillViewport" -> FILL_VIEWPORT
            "measureAllChildren" -> MEASURE_ALL_CHILDREN
            // Event attributes
            "onClick" -> ON_CLICK
            "onLongClick" -> ON_LONG_CLICK
            "onFocusChange" -> ON_FOCUS_CHANGE
            "onTextChanged" -> ON_TEXT_CHANGED
            // Accessibility attributes
            "contentDescription" -> CONTENT_DESCRIPTION
            "nextFocusDown" -> NEXT_FOCUS_DOWN
            "nextFocusUp" -> NEXT_FOCUS_UP
            "nextFocusLeft" -> NEXT_FOCUS_LEFT
            "nextFocusRight" -> NEXT_FOCUS_RIGHT
            "nextFocusForward" -> NEXT_FOCUS_FORWARD
            // Transform attributes
            "translationX" -> TRANSLATION_X
            "translationY" -> TRANSLATION_Y
            "translationZ" -> TRANSLATION_Z
            "scaleX" -> SCALE_X
            "scaleY" -> SCALE_Y
            "rotation" -> ROTATION
            "rotationX" -> ROTATION_X
            "rotationY" -> ROTATION_Y
            "transformPivotX" -> TRANSFORM_PIVOT_X
            "transformPivotY" -> TRANSFORM_PIVOT_Y
            // ViewGroup attributes
            "clipChildren" -> CLIP_CHILDREN
            "animateLayoutChanges" -> ANIMATE_LAYOUT_CHANGES
            "splitMotionEvents" -> SPLIT_MOTION_EVENTS
            "layoutAnimation" -> LAYOUT_ANIMATION
            // Widget attributes
            "switchTextOn" -> SWITCH_TEXT_ON
            "switchTextOff" -> SWITCH_TEXT_OFF
            "progress" -> PROGRESS
            "progressMax" -> PROGRESS_MAX
            "numColumns" -> NUM_COLUMNS
            "columnWidth" -> COLUMN_WIDTH
            "horizontalSpacing" -> HORIZONTAL_SPACING
            "verticalSpacing" -> VERTICAL_SPACING
            "stretchMode" -> STRETCH_MODE
            "checked" -> CHECKED
            "rating" -> RATING
            // ConstraintLayout attributes
            "constrainLeftToLeft" -> CONSTRAIN_LEFT_TO_LEFT
            "constrainLeftToRight" -> CONSTRAIN_LEFT_TO_RIGHT
            "constrainRightToLeft" -> CONSTRAIN_RIGHT_TO_LEFT
            "constrainRightToRight" -> CONSTRAIN_RIGHT_TO_RIGHT
            "constrainTopToTop" -> CONSTRAIN_TOP_TO_TOP
            "constrainTopToBottom" -> CONSTRAIN_TOP_TO_BOTTOM
            "constrainBottomToTop" -> CONSTRAIN_BOTTOM_TO_TOP
            "constrainBottomToBottom" -> CONSTRAIN_BOTTOM_TO_BOTTOM
            "constrainStartToStart" -> CONSTRAIN_START_TO_START
            "constrainStartToEnd" -> CONSTRAIN_START_TO_END
            "constrainEndToStart" -> CONSTRAIN_END_TO_START
            "constrainEndToEnd" -> CONSTRAIN_END_TO_END
            "constrainBaselineToBaseline" -> CONSTRAIN_BASELINE_TO_BASELINE
            "constrainHorizontalBias" -> CONSTRAIN_HORIZONTAL_BIAS
            "constrainVerticalBias" -> CONSTRAIN_VERTICAL_BIAS
            "constrainWidthPercent" -> CONSTRAIN_WIDTH_PERCENT
            "constrainHeightPercent" -> CONSTRAIN_HEIGHT_PERCENT
            "constrainDimensionRatio" -> CONSTRAIN_DIMENSION_RATIO
            "constrainHorizontalChainStyle" -> CONSTRAIN_HORIZONTAL_CHAIN_STYLE
            "constrainVerticalChainStyle" -> CONSTRAIN_VERTICAL_CHAIN_STYLE
            "constrainWidth" -> CONSTRAIN_WIDTH
            "constrainHeight" -> CONSTRAIN_HEIGHT
            // Material attributes
            "cornerRadius" -> CORNER_RADIUS
            "rippleColor" -> RIPPLE_COLOR
            "backgroundTint" -> BACKGROUND_TINT
            "strokeColor" -> STROKE_COLOR
            "strokeWidth" -> STROKE_WIDTH
            "icon" -> ICON
            "iconGravity" -> ICON_GRAVITY
            "iconTint" -> ICON_TINT
            "iconSize" -> ICON_SIZE
            "fabSize" -> FAB_SIZE
            "shapeAppearance" -> SHAPE_APPEARANCE
            "elevationOverlayEnabled" -> ELEVATION_OVERLAY_ENABLED
            "ensureMinTouchTargetSize" -> ENSURE_MIN_TOUCH_TARGET_SIZE
            "backgroundTintList" -> BACKGROUND_TINT_LIST
            "strokeTint" -> STROKE_TINT
            "iconTintList" -> ICON_TINT_LIST
            // TextInputLayout attributes
            "helperText" -> HELPER_TEXT
            "errorText" -> ERROR_TEXT
            "counterEnabled" -> COUNTER_ENABLED
            "counterMaxLength" -> COUNTER_MAX_LENGTH
            "boxBackgroundMode" -> BOX_BACKGROUND_MODE
            "boxCornerRadiusTopStart" -> BOX_CORNER_RADIUS_TOP_START
            "boxCornerRadiusTopEnd" -> BOX_CORNER_RADIUS_TOP_END
            "boxCornerRadiusBottomStart" -> BOX_CORNER_RADIUS_BOTTOM_START
            "boxCornerRadiusBottomEnd" -> BOX_CORNER_RADIUS_BOTTOM_END
            "boxBackgroundColor" -> BOX_BACKGROUND_COLOR
            "boxStrokeColor" -> BOX_STROKE_COLOR
            "boxStrokeWidth" -> BOX_STROKE_WIDTH
            "hintEnabled" -> HINT_ENABLED
            "hintAnimationEnabled" -> HINT_ANIMATION_ENABLED
            "placeholderText" -> PLACEHOLDER_TEXT
            "startIconDrawable" -> START_ICON_DRAWABLE
            "endIconDrawable" -> END_ICON_DRAWABLE
            "prefixText" -> PREFIX_TEXT
            "suffixText" -> SUFFIX_TEXT
            "boxStrokeWidthFocused" -> BOX_STROKE_WIDTH_FOCUSED
            // Chip attributes
            "chipText" -> CHIP_TEXT
            "chipIcon" -> CHIP_ICON
            "chipIconEnabled" -> CHIP_ICON_ENABLED
            "closeIcon" -> CLOSE_ICON
            "closeIconEnabled" -> CLOSE_ICON_ENABLED
            "chipBackgroundColor" -> CHIP_BACKGROUND_COLOR
            "chipStrokeColor" -> CHIP_STROKE_COLOR
            "chipStrokeWidth" -> CHIP_STROKE_WIDTH
            "checkedIcon" -> CHECKED_ICON
            "checkedIconVisible" -> CHECKED_ICON_VISIBLE
            "chipCornerRadius" -> CHIP_CORNER_RADIUS
            "chipMinHeight" -> CHIP_MIN_HEIGHT
            "chipSpacing" -> CHIP_SPACING
            "closeIconEndPadding" -> CLOSE_ICON_END_PADDING
            "closeIconStartPadding" -> CLOSE_ICON_START_PADDING
            "closeIconSize" -> CLOSE_ICON_SIZE
            "chipMinTouchTargetSize" -> CHIP_MIN_TOUCH_TARGET_SIZE
            "checkedIconTint" -> CHECKED_ICON_TINT
            // ChipGroup attributes
            "chipSpacingHorizontal" -> CHIP_SPACING_HORIZONTAL
            "chipSpacingVertical" -> CHIP_SPACING_VERTICAL
            "singleSelection" -> SINGLE_SELECTION
            "selectionRequired" -> SELECTION_REQUIRED
            "chipGroupSingleLine" -> CHIP_GROUP_SINGLE_LINE
            // BottomNavigationView attributes
            "itemIconTint" -> ITEM_ICON_TINT
            "itemTextColor" -> ITEM_TEXT_COLOR
            "itemRippleColor" -> ITEM_RIPPLE_COLOR
            "itemBackground" -> ITEM_BACKGROUND
            "labelVisibilityMode" -> LABEL_VISIBILITY_MODE
            // TabLayout attributes
            "tabGravity" -> TAB_GRAVITY
            "tabMode" -> TAB_MODE
            "tabIndicatorColor" -> TAB_INDICATOR_COLOR
            "tabIndicatorHeight" -> TAB_INDICATOR_HEIGHT
            "tabTextColor" -> TAB_TEXT_COLOR
            "tabSelectedTextColor" -> TAB_SELECTED_TEXT_COLOR
            "tabRippleColor" -> TAB_RIPPLE_COLOR
            "tabIndicatorFullWidth" -> TAB_INDICATOR_FULL_WIDTH
            "tabInlineLabel" -> TAB_INLINE_LABEL
            "tabMultiSelect" -> TAB_MULTI_SELECT
            "tabIndicatorAnimationDuration" -> TAB_INDICATOR_ANIMATION_DURATION
            "tabBackground" -> TAB_BACKGROUND
            "tabUnboundedRipple" -> TAB_UNBOUNDED_RIPPLE
            // CardView attributes
            "cardCornerRadius" -> CARD_CORNER_RADIUS
            "cardElevation" -> CARD_ELEVATION
            "cardBackgroundColor" -> CARD_BACKGROUND_COLOR
            "cardPreventCornerOverlap" -> CARD_PREVENT_CORNER_OVERLAP
            "cardUseCompatPadding" -> CARD_USE_COMPAT_PADDING
            "contentPadding" -> CONTENT_PADDING
            "contentPaddingLeft" -> CONTENT_PADDING_LEFT
            "contentPaddingTop" -> CONTENT_PADDING_TOP
            "contentPaddingRight" -> CONTENT_PADDING_RIGHT
            "contentPaddingBottom" -> CONTENT_PADDING_BOTTOM
            "contentPaddingStart" -> CONTENT_PADDING_START
            "contentPaddingEnd" -> CONTENT_PADDING_END
            "cardMaxElevation" -> CARD_MAX_ELEVATION
            // FlexboxLayout attributes
            "flexDirection" -> FLEX_DIRECTION
            "flexWrap" -> FLEX_WRAP
            "justifyContent" -> JUSTIFY_CONTENT
            "alignItems" -> ALIGN_ITEMS
            "alignContent" -> ALIGN_CONTENT
            "order" -> ORDER
            "flexGrow" -> FLEX_GROW
            "flexShrink" -> FLEX_SHRINK
            "alignSelf" -> ALIGN_SELF
            "flexBasisPercent" -> FLEX_BASIS_PERCENT
            // GridLayout attributes
            "gridColumnCount" -> GRID_COLUMN_COUNT
            "gridRowCount" -> GRID_ROW_COUNT
            "gridAlignmentMode" -> GRID_ALIGNMENT_MODE
            "useDefaultMargins" -> USE_DEFAULT_MARGINS
            // Fall back to custom attribute registry, or 0 if unknown.
            else -> customAttrMap[key] ?: 0
        }
    }
}
