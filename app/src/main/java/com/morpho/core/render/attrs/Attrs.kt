package com.morpho.core.render.attrs

/**
 * Package-level re-export of all attribute constants.
 * This allows other files to import all constants with: import com.morpho.core.render.attrs.Attrs.*
 * or simply: import com.morpho.core.render.attrs.*
 */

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
const val TINT = 204
const val TINT_MODE = 205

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
const val CONSTRAIN_HORIZONTAL_CHain_STYLE = 918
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
const val PREFIX_TEXT = 1332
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