package com.morpho.core.render

import com.morpho.core.render.attrs.CustomAttributes

/**
 * Central registry of all Morpho attribute IDs, mapping string attribute names to integer IDs
 * and vice versa.
 *
 * Attribute IDs enable O(1) lookup via integer indexing instead of string comparison. The system
 * supports both built-in attributes (IDs 1–999) and custom attributes (IDs ≥ 10000, dynamically
 * allocated via [registerCustomAttr]).
 *
 * ## Attribute Ranges
 *
 * - **1–99**: Common view properties (visibility, alpha, background, padding, etc.)
 * - **100–199**: Text-related attributes (text, textSize, textColor, hint, etc.)
 * - **200–299**: Image attributes (scaleType, src)
 * - **300–399**: Layout-specific attributes (orientation, gravity, margins)
 * - **400–499**: Event attributes (onClick, onLongClick, onFocusChange, onTextChanged, onTouch, onKey, onScrollChanged, ... see Attr.ON_*)
 * - **500–599**: Accessibility attributes (contentDescription, nextFocusDown, nextFocusUp, etc.)
 * - **600–699**: Transform attributes (translationX/Y/Z, scaleX/Y, rotationX/Y, pivot)
 * - **700–799**: ViewGroup attributes (clipChildren, animateLayoutChanges, etc.)
 * - **800–899**: Widget attributes (switchText, progress, columns, checked, rating)
 * - **900–999**: ConstraintLayout attributes (constraints, bias, chains, etc.)
 * - **10000+**: Custom attributes (registered at runtime via [CustomAttributes])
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
public object Attr {
    // Define all attribute constants directly in this object for external access
    // Common attributes (1-99)
    public const val VISIBILITY: Int = 1
    public const val ALPHA: Int = 2
    public const val BACKGROUND: Int = 3
    public const val PADDING: Int = 4
    public const val PADDING_LEFT: Int = 5
    public const val PADDING_TOP: Int = 6
    public const val PADDING_RIGHT: Int = 7
    public const val PADDING_BOTTOM: Int = 8
    public const val ENABLED: Int = 9
    public const val CLICKABLE: Int = 10
    public const val LONG_CLICKABLE: Int = 11
    public const val FOCUSABLE: Int = 12
    public const val FOCUSABLE_IN_TOUCH_MODE: Int = 13
    public const val ELEVATION: Int = 14
    public const val PADDING_START: Int = 15
    public const val PADDING_END: Int = 16
    public const val PADDING_HORIZONTAL: Int = 17
    public const val PADDING_VERTICAL: Int = 18
    public const val FOREGROUND: Int = 19
    public const val MIN_WIDTH: Int = 20
    public const val MIN_HEIGHT: Int = 21
    public const val OVER_SCROLL_MODE: Int = 22
    public const val IMPORTANT_FOR_ACCESSIBILITY: Int = 23
    public const val LAYER_TYPE: Int = 24
    public const val TRANSITION_NAME: Int = 25
    public const val FITS_SYSTEM_WINDOWS: Int = 26
    public const val CLIP_TO_PADDING: Int = 27
    public const val TAG: Int = 28

    /** Opt-in: mark a static view for the RenderNode fast path (hardware layer). */
    public const val CACHE_LAYER: Int = 29

    // Text attributes (100-199)
    public const val TEXT: Int = 100
    public const val TEXT_SIZE: Int = 101
    public const val TEXT_COLOR: Int = 102
    public const val TEXT_ALL_CAPS: Int = 103
    public const val HINT: Int = 104
    public const val TEXT_COLOR_HINT: Int = 105
    public const val FONT_FAMILY: Int = 106
    public const val LETTER_SPACING: Int = 107
    public const val LINE_SPACING_EXTRA: Int = 108
    public const val LINE_SPACING_MULTIPLIER: Int = 109
    public const val SHADOW_COLOR: Int = 110
    public const val SHADOW_DX: Int = 111
    public const val SHADOW_DY: Int = 112
    public const val SHADOW_RADIUS: Int = 113
    public const val TEXT_SCALE_X: Int = 114
    public const val TEXT_STYLE: Int = 115
    public const val MAX_LINES: Int = 116
    public const val SINGLE_LINE: Int = 117
    public const val INPUT_TYPE: Int = 118
    public const val CURSOR_VISIBLE: Int = 119
    public const val MAX_LENGTH: Int = 120
    public const val EDITABLE: Int = 121

    // Image attributes (200-299)
    public const val SCALE_TYPE: Int = 200
    public const val SRC: Int = 201
    public const val ADJUST_VIEW_BOUNDS: Int = 202
    public const val CROP_TO_PADDING: Int = 203
    public const val MAX_WIDTH: Int = 204
    public const val MAX_HEIGHT: Int = 205

    // Layout attributes (300-399)
    public const val ORIENTATION: Int = 300
    public const val GRAVITY: Int = 301
    public const val LAYOUT_GRAVITY: Int = 302
    public const val LAYOUT_MARGIN: Int = 303
    public const val LAYOUT_MARGIN_LEFT: Int = 304
    public const val LAYOUT_MARGIN_TOP: Int = 305
    public const val LAYOUT_MARGIN_RIGHT: Int = 306
    public const val LAYOUT_MARGIN_BOTTOM: Int = 307
    public const val LAYOUT_MARGIN_START: Int = 308
    public const val LAYOUT_MARGIN_END: Int = 309
    public const val WEIGHT: Int = 310
    public const val FILL_VIEWPORT: Int = 311
    public const val MEASURE_ALL_CHILDREN: Int = 312

    // Event attributes (400-499)
    public const val ON_CLICK: Int = 400
    public const val ON_LONG_CLICK: Int = 401
    public const val ON_FOCUS_CHANGE: Int = 402
    public const val ON_TEXT_CHANGED: Int = 403
    public const val ON_TOUCH: Int = 404
    public const val ON_KEY: Int = 405
    public const val ON_SCROLL_CHANGED: Int = 406
    public const val ON_DOUBLE_CLICK: Int = 407
    public const val ON_DRAG: Int = 408
    public const val ON_HOVER: Int = 409
    public const val ON_GENERIC_MOTION: Int = 410
    public const val ON_CHECKED_CHANGED: Int = 411
    public const val ON_EDITOR_ACTION: Int = 412
    public const val ON_PROGRESS_CHANGED: Int = 413
    public const val ON_ITEM_SELECTED: Int = 414
    public const val ON_BLUR: Int = 415
    public const val ON_FOCUS_GAINED: Int = 416
    public const val ON_ATTACH: Int = 417
    public const val ON_DETACH: Int = 418
    public const val ON_LAYOUT_CHANGE: Int = 419
    public const val ON_CONTEXT_CLICK: Int = 420
    public const val ON_REFRESH: Int = 421
    public const val ON_CLOSE_ICON_CLICK: Int = 422

    // Accessibility attributes (500-599)
    public const val CONTENT_DESCRIPTION: Int = 500
    public const val NEXT_FOCUS_DOWN: Int = 501
    public const val NEXT_FOCUS_UP: Int = 502
    public const val NEXT_FOCUS_LEFT: Int = 503
    public const val NEXT_FOCUS_RIGHT: Int = 504
    public const val NEXT_FOCUS_FORWARD: Int = 505

    // Transform attributes (600-699)
    public const val TRANSLATION_X: Int = 600
    public const val TRANSLATION_Y: Int = 601
    public const val TRANSLATION_Z: Int = 602
    public const val SCALE_X: Int = 603
    public const val SCALE_Y: Int = 604
    public const val ROTATION: Int = 605
    public const val ROTATION_X: Int = 606
    public const val ROTATION_Y: Int = 607
    public const val TRANSFORM_PIVOT_X: Int = 608
    public const val TRANSFORM_PIVOT_Y: Int = 609

    // ViewGroup attributes (700-799)
    public const val CLIP_CHILDREN: Int = 700
    public const val ANIMATE_LAYOUT_CHANGES: Int = 701
    public const val SPLIT_MOTION_EVENTS: Int = 702
    public const val LAYOUT_ANIMATION: Int = 703
    public const val STATUS_BAR_BACKGROUND: Int = 704
    public const val NESTED_SCROLLING_ENABLED: Int = 705

    // Widget attributes (800-899)
    public const val SWITCH_TEXT_ON: Int = 800
    public const val SWITCH_TEXT_OFF: Int = 801
    public const val PROGRESS: Int = 802
    public const val PROGRESS_MAX: Int = 803
    public const val NUM_COLUMNS: Int = 804
    public const val COLUMN_WIDTH: Int = 805
    public const val HORIZONTAL_SPACING: Int = 806
    public const val VERTICAL_SPACING: Int = 807
    public const val STRETCH_MODE: Int = 808
    public const val CHECKED: Int = 809
    public const val RATING: Int = 810
    public const val OFFSCREEN_PAGE_LIMIT: Int = 811
    public const val TITLE: Int = 812
    public const val SUBTITLE: Int = 813
    public const val TITLE_TEXT_COLOR: Int = 814
    public const val SUBTITLE_TEXT_COLOR: Int = 815
    public const val NAVIGATION_ICON: Int = 816
    public const val LOGO: Int = 817

    // ConstraintLayout attributes (900-999)
    public const val CONSTRAIN_LEFT_TO_LEFT: Int = 900
    public const val CONSTRAIN_LEFT_TO_RIGHT: Int = 901
    public const val CONSTRAIN_RIGHT_TO_LEFT: Int = 902
    public const val CONSTRAIN_RIGHT_TO_RIGHT: Int = 903
    public const val CONSTRAIN_TOP_TO_TOP: Int = 904
    public const val CONSTRAIN_TOP_TO_BOTTOM: Int = 905
    public const val CONSTRAIN_BOTTOM_TO_TOP: Int = 906
    public const val CONSTRAIN_BOTTOM_TO_BOTTOM: Int = 907
    public const val CONSTRAIN_START_TO_START: Int = 908
    public const val CONSTRAIN_START_TO_END: Int = 909
    public const val CONSTRAIN_END_TO_START: Int = 910
    public const val CONSTRAIN_END_TO_END: Int = 911
    public const val CONSTRAIN_BASELINE_TO_BASELINE: Int = 912
    public const val CONSTRAIN_HORIZONTAL_BIAS: Int = 913
    public const val CONSTRAIN_VERTICAL_BIAS: Int = 914
    public const val CONSTRAIN_WIDTH_PERCENT: Int = 915
    public const val CONSTRAIN_HEIGHT_PERCENT: Int = 916
    public const val CONSTRAIN_DIMENSION_RATIO: Int = 917
    public const val CONSTRAIN_HORIZONTAL_CHAIN_STYLE: Int = 918
    public const val CONSTRAIN_VERTICAL_CHAIN_STYLE: Int = 919
    public const val CONSTRAIN_WIDTH: Int = 920
    public const val CONSTRAIN_HEIGHT: Int = 921

    // Material attributes (1300-1399)
    public const val CORNER_RADIUS: Int = 1300
    public const val RIPPLE_COLOR: Int = 1301
    public const val BACKGROUND_TINT: Int = 1302
    public const val STROKE_COLOR: Int = 1303
    public const val STROKE_WIDTH: Int = 1304
    public const val ICON: Int = 1305
    public const val ICON_GRAVITY: Int = 1306
    public const val ICON_TINT: Int = 1307
    public const val ICON_SIZE: Int = 1308
    public const val FAB_SIZE: Int = 1309
    public const val SHAPE_APPEARANCE: Int = 1310
    public const val S8_TAB_PADDING_START: Int = 1923
    public const val S8_TAB_PADDING_TOP: Int = 1924
    public const val S8_TAB_PADDING_END: Int = 1925
    public const val S8_TAB_PADDING_BOTTOM: Int = 1926
    public const val S8_TAB_PADDING: Int = 1927
    public const val S8_TAB_MIN_WIDTH: Int = 1928
    public const val S9_AUTO_SIZE_PRESET_SIZES: Int = 1929
    public const val S9_BASELINE_ALIGNED_CHILD_INDEX: Int = 1930
    public const val S9_ADD_ELEVATION_SHADOW: Int = 1931
    public const val S9_REMOVE_EMBEDDED_FAB_ELEVATION: Int = 1932
    public const val S9_SCROLLING_ENABLED: Int = 1933
    public const val S9_MEASURE_BOTTOM_PADDING_FROM_LABEL_BASELINE: Int = 1934
    public const val S9_CONTENT_MARGIN_TOP: Int = 1935
    public const val RV_SNAP: Int = 1936
    public const val RV_ITEM_SPACING: Int = 1937
    public const val RV_ITEM_VIEW_CACHE_SIZE: Int = 1938
    public const val RV_STACK_FROM_END: Int = 1939
    public const val VP_USER_INPUT_ENABLED: Int = 1940
    public const val V_TOOLTIP_TEXT: Int = 1941
    public const val V_CLIP_TO_OUTLINE: Int = 1942
    public const val V_PIVOT_X: Int = 1943
    public const val V_PIVOT_Y: Int = 1944
    public const val V_SCREEN_READER_FOCUSABLE: Int = 1945
    public const val V_ACCESSIBILITY_HEADING: Int = 1946
    public const val V_KEYBOARD_NAV_CLUSTER: Int = 1947
    public const val V_FOCUSED_BY_DEFAULT: Int = 1948
    public const val TV_BREAK_STRATEGY: Int = 1949
    public const val TV_HYPHENATION_FREQUENCY: Int = 1950
    public const val TV_FONT_FEATURE_SETTINGS: Int = 1951
    public const val TV_FONT_VARIATION_SETTINGS: Int = 1952
    public const val TV_FALLBACK_LINE_SPACING: Int = 1953
    public const val V_FOREGROUND_GRAVITY: Int = 1954
    public const val V_FOREGROUND_TINT: Int = 1955
    public const val V_AUTOFILL_HINTS: Int = 1956
    public const val V_IMPORTANT_FOR_AUTOFILL: Int = 1957
    public const val V_SCROLLBARS: Int = 1958
    public const val V_FADE_SCROLLBARS: Int = 1959
    public const val V_SCROLLBAR_SIZE: Int = 1960
    public const val V_SCROLLBAR_FADE_DELAY: Int = 1961
    public const val V_VERTICAL_SCROLLBAR_POSITION: Int = 1962
    public const val V_FORCE_DARK_ALLOWED: Int = 1963
    public const val V_ACCESSIBILITY_LIVE_REGION: Int = 1964
    public const val V_SCROLL_CONTAINER: Int = 1965
    public const val V_DEFAULT_FOCUS_HIGHLIGHT: Int = 1966
    public const val V_SCROLL_INDICATORS: Int = 1967
    public const val V_FADING_EDGE_LENGTH: Int = 1968
    public const val V_REQUIRES_FADING_EDGE: Int = 1969
    public const val V_CONTEXT_CLICKABLE: Int = 1970
    public const val V_SAVE_ENABLED: Int = 1971
    public const val V_FILTER_TOUCHES_OBSCURED: Int = 1972
    public const val TV_LINKS_CLICKABLE: Int = 1973
    public const val TV_FREEZES_TEXT: Int = 1974
    public const val TV_INCLUDE_FONT_PADDING: Int = 1975
    public const val TV_HIGHLIGHT_COLOR: Int = 1976
    public const val TV_LINK_TEXT_COLOR: Int = 1977
    public const val V_IMPORTANT_FOR_CONTENT_CAPTURE: Int = 1978
    public const val V_AUTO_HANDWRITING_ENABLED: Int = 1979
    public const val V_ACCESSIBILITY_PANE_TITLE: Int = 1980
    public const val VG_TOUCHSCREEN_BLOCKS_FOCUS: Int = 1981
    public const val V_STATE_DESCRIPTION: Int = 1982
    public const val TV_PRIVATE_IME_OPTIONS: Int = 1983
    public const val TV_LINE_BREAK_STYLE: Int = 1984
    public const val TV_LINE_BREAK_WORD_STYLE: Int = 1985
    public const val S8_TRACK_ICON_ACTIVE_START: Int = 1986
    public const val S8_TRACK_ICON_ACTIVE_END: Int = 1987
    public const val S8_TRACK_ICON_INACTIVE_START: Int = 1988
    public const val S8_TRACK_ICON_INACTIVE_END: Int = 1989
    public const val S8_COMPAT_PRESSED_TRANSLATION_Z: Int = 1990
    public const val S8_COMPAT_HOVERED_FOCUSED_TRANSLATION_Z: Int = 1991
    public const val S8_SHOW_MOTION_SPEC: Int = 1992
    public const val S8_HIDE_MOTION_SPEC: Int = 1993
    public const val S8_TAB_MAX_WIDTH: Int = 1994
    public const val S8_CHIP_SURFACE_COLOR: Int = 1995
    public const val S8_ITEM_MIN_HEIGHT: Int = 1919
    public const val S8_COLLAPSED_ITEM_MIN_HEIGHT: Int = 1920
    public const val S8_EXPANDED_ITEM_MIN_HEIGHT: Int = 1921
    public const val S8_FAB_CRADLE_VERTICAL_OFFSET: Int = 1922
    public const val S7_THUMB: Int = 1917
    public const val S7_TRACK: Int = 1918
    public const val S7_THUMB_ICON: Int = 1891
    public const val S7_TRACK_DECORATION: Int = 1892
    public const val S7_BUTTON_ICON: Int = 1893
    public const val S7_ERROR_ICON_DRAWABLE: Int = 1894
    public const val S7_COLLAPSE_ICON: Int = 1895
    public const val S7_STATUS_BAR_FOREGROUND: Int = 1896
    public const val S7_OVERFLOW_BUTTON_ICON: Int = 1897
    public const val S7_ITEM_TEXT_APPEARANCE_ACTIVE: Int = 1898
    public const val S7_ITEM_TEXT_APPEARANCE_INACTIVE: Int = 1899
    public const val S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_ACTIVE: Int = 1900
    public const val S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_INACTIVE: Int = 1901
    public const val S7_ITEM_TEXT_APPEARANCE: Int = 1902
    public const val S7_PLACEHOLDER_TEXT_APPEARANCE: Int = 1903
    public const val S7_ERROR_TEXT_APPEARANCE: Int = 1904
    public const val S7_HELPER_TEXT_TEXT_APPEARANCE: Int = 1905
    public const val S7_HINT_TEXT_APPEARANCE: Int = 1906
    public const val S7_COUNTER_TEXT_APPEARANCE: Int = 1907
    public const val S7_COUNTER_OVERFLOW_TEXT_APPEARANCE: Int = 1908
    public const val S7_PREFIX_TEXT_APPEARANCE: Int = 1909
    public const val S7_SUFFIX_TEXT_APPEARANCE: Int = 1910
    public const val S7_COLLAPSED_TITLE_TEXT_APPEARANCE: Int = 1911
    public const val S7_EXPANDED_TITLE_TEXT_APPEARANCE: Int = 1912
    public const val S7_COLLAPSED_SUBTITLE_TEXT_APPEARANCE: Int = 1913
    public const val S7_EXPANDED_SUBTITLE_TEXT_APPEARANCE: Int = 1914
    public const val S7_TITLE_TEXT_APPEARANCE: Int = 1915
    public const val S7_SUBTITLE_TEXT_APPEARANCE: Int = 1916
    public const val S6_ITEM_HORIZONTAL_PADDING: Int = 1881
    public const val S6_ITEM_VERTICAL_PADDING: Int = 1882
    public const val S6_ITEM_ICON_PADDING: Int = 1883
    public const val S6_ITEM_MAX_LINES: Int = 1884
    public const val S6_TOP_INSET_SCRIM_ENABLED: Int = 1885
    public const val S6_BOTTOM_INSET_SCRIM_ENABLED: Int = 1886
    public const val S6_START_INSET_SCRIM_ENABLED: Int = 1887
    public const val S6_END_INSET_SCRIM_ENABLED: Int = 1888
    public const val S6_SUBHEADER_INSET_START: Int = 1889
    public const val S6_SUBHEADER_INSET_END: Int = 1890
    public const val S5_WEIGHT_SUM: Int = 1868
    public const val S5_BASELINE_ALIGNED: Int = 1869
    public const val S5_MEASURE_WITH_LARGEST_CHILD: Int = 1871
    public const val S5_DIVIDER_PADDING: Int = 1872
    public const val S5_SHOW_DIVIDERS: Int = 1873
    public const val S5_AUTO_SIZE_TEXT_TYPE: Int = 1874
    public const val S5_AUTO_SIZE_MIN_TEXT_SIZE: Int = 1875
    public const val S5_AUTO_SIZE_MAX_TEXT_SIZE: Int = 1876
    public const val S5_AUTO_SIZE_STEP_GRANULARITY: Int = 1877
    public const val S5_FIRST_BASELINE_TO_TOP_HEIGHT: Int = 1878
    public const val S5_LAST_BASELINE_TO_BOTTOM_HEIGHT: Int = 1879
    public const val S5_TEXT_LOCALE: Int = 1880
    public const val S4B_SWITCH_PADDING: Int = 1863
    public const val S4B_SWITCH_MIN_WIDTH: Int = 1864
    public const val S4B_THUMB_TEXT_PADDING: Int = 1865
    public const val S4B_SPLIT_TRACK: Int = 1866
    public const val S4B_SHOW_TEXT: Int = 1867
    public const val S4_TRACK_INNER_CORNER_RADIUS: Int = 1859
    public const val S4_TRACK_STOP_INDICATOR_PADDING: Int = 1860
    public const val S4_INDICATOR_INSET: Int = 1861
    public const val S4_OVERFLOW_MODE: Int = 1862
    public const val S3_THUMB_ICON_SIZE: Int = 1829
    public const val S3_THUMB_ICON_TINT: Int = 1830
    public const val S3_TRACK_DECORATION_TINT: Int = 1831
    public const val S3_ERROR_SHOWN: Int = 1832
    public const val S3_ERROR_ACCESSIBILITY_LABEL: Int = 1833
    public const val S3_BUTTON_ICON_TINT: Int = 1834
    public const val S3_EXPANDED_TITLE_MARGIN_START: Int = 1835
    public const val S3_EXPANDED_TITLE_MARGIN_TOP: Int = 1836
    public const val S3_EXPANDED_TITLE_MARGIN_END: Int = 1837
    public const val S3_EXPANDED_TITLE_MARGIN_BOTTOM: Int = 1838
    public const val S3_EXPANDED_TITLE_SPACING: Int = 1839
    public const val S3_TITLE_MAX_LINES: Int = 1840
    public const val S3_EXTRA_MULTILINE_HEIGHT_ENABLED: Int = 1841
    public const val S3_FORCE_APPLY_SYSTEM_WINDOW_INSET_TOP: Int = 1842
    public const val S3_SCRIM_VISIBLE_HEIGHT_TRIGGER: Int = 1843
    public const val S3_SCRIM_ANIMATION_DURATION: Int = 1844
    public const val S3_MIN_EMS: Int = 1845
    public const val S3_MAX_EMS: Int = 1846
    public const val S3_HINT_MAX_LINES: Int = 1847
    public const val S3_ERROR_ENABLED: Int = 1848
    public const val S3_HELPER_TEXT_ENABLED: Int = 1849
    public const val S3_START_ICON_MIN_SIZE: Int = 1850
    public const val S3_END_ICON_MIN_SIZE: Int = 1851
    public const val S3_TITLE_MARGIN_START: Int = 1852
    public const val S3_TITLE_MARGIN_TOP: Int = 1853
    public const val S3_TITLE_MARGIN_END: Int = 1854
    public const val S3_TITLE_MARGIN_BOTTOM: Int = 1855
    public const val S3_LOGO_DESCRIPTION: Int = 1856
    public const val S3_COLLAPSE_CONTENT_DESCRIPTION: Int = 1857
    public const val S3_SIMPLE_ITEM_SELECTED_COLOR: Int = 1858
    public const val S2_SUBMENU_DIVIDERS_ENABLED: Int = 1814
    public const val S2_ITEM_SPACING: Int = 1815
    public const val S2_FAB_CRADLE_MARGIN: Int = 1816
    public const val S2_FAB_CRADLE_ROUNDED_CORNER_RADIUS: Int = 1817
    public const val S2_FAB_ALIGNMENT_MODE_END_MARGIN: Int = 1818
    public const val S2_HIDE_ON_SCROLL: Int = 1819
    public const val S2_CARD_FOREGROUND_COLOR: Int = 1820
    public const val S2_CHECKED_ICON_SIZE: Int = 1821
    public const val S2_CHECKED_ICON_MARGIN: Int = 1822
    public const val S2_ITEM_PADDING_TOP: Int = 1823
    public const val S2_ITEM_PADDING_BOTTOM: Int = 1824
    public const val S2_LABEL_MAX_LINES: Int = 1825
    public const val S2_LABEL_FONT_SCALING_ENABLED: Int = 1826
    public const val S2_ACTIVE_INDICATOR_LABEL_PADDING: Int = 1827
    public const val S2_ICON_LABEL_HORIZONTAL_SPACING: Int = 1828
    public const val STUB_LAYOUT: Int = 1813
    public const val ITEM_SHAPE_APPEARANCE: Int = 1812
    public const val SW_CENTERED: Int = 1775
    public const val SW_CONTINUOUS_MODE_TICK_COUNT: Int = 1776
    public const val SW_HALO_COLOR: Int = 1777
    public const val SW_HALO_RADIUS: Int = 1778
    public const val SW_THUMB_ELEVATION: Int = 1779
    public const val SW_THUMB_HEIGHT: Int = 1780
    public const val SW_THUMB_WIDTH: Int = 1781
    public const val SW_THUMB_STROKE_COLOR: Int = 1782
    public const val SW_THUMB_STROKE_WIDTH: Int = 1783
    public const val SW_THUMB_TRACK_GAP_SIZE: Int = 1784
    public const val SW_TICK_COLOR: Int = 1785
    public const val SW_TICK_COLOR_ACTIVE: Int = 1786
    public const val SW_TICK_COLOR_INACTIVE: Int = 1787
    public const val SW_TICK_RADIUS_ACTIVE: Int = 1788
    public const val SW_TICK_RADIUS_INACTIVE: Int = 1789
    public const val SW_TICK_VISIBLE: Int = 1790
    public const val SW_TICK_VISIBILITY_MODE: Int = 1791
    public const val SW_TRACK_CORNER_SIZE: Int = 1792
    public const val SW_TRACK_INSIDE_CORNER_SIZE: Int = 1793
    public const val SW_TRACK_ICON_SIZE: Int = 1794
    public const val SW_TRACK_ICON_ACTIVE_COLOR: Int = 1795
    public const val SW_TRACK_ICON_INACTIVE_COLOR: Int = 1796
    public const val SW_CHIP_ICON_SIZE: Int = 1797
    public const val SW_CHIP_ICON_VISIBLE: Int = 1798
    public const val SW_CLOSE_ICON_VISIBLE: Int = 1799
    public const val SW_CLOSE_ICON_TINT: Int = 1800
    public const val SW_CHECKED_ICON_ENABLED: Int = 1801
    public const val SW_ICON_START_PADDING: Int = 1802
    public const val SW_ICON_END_PADDING: Int = 1803
    public const val SW_USE_COMPAT_PADDING: Int = 1804
    public const val SW_FAB_CUSTOM_SIZE: Int = 1805
    public const val FAB_BORDER_WIDTH: Int = 1997
    public const val SW_ICON_PADDING: Int = 1806
    public const val SW_OPTICAL_CENTER_ENABLED: Int = 1807
    public const val SW_TOGGLE_CHECKED_STATE_ON_CLICK: Int = 1808
    public const val SW_TAB_ICON_TINT: Int = 1809
    public const val SW_TAB_INDICATOR_ANIMATION_MODE: Int = 1810
    public const val SW_TAB_INDICATOR_GRAVITY: Int = 1811
    public const val SHAPE_APPEARANCE_OVERLAY: Int = 1769
    public const val TEXT_APPEARANCE: Int = 1770
    public const val PADDING_TOP_SYSTEM_INSETS: Int = 1771
    public const val PADDING_BOTTOM_SYSTEM_INSETS: Int = 1772
    public const val PADDING_START_SYSTEM_INSETS: Int = 1773
    public const val PADDING_END_SYSTEM_INSETS: Int = 1774
    public const val ELEVATION_OVERLAY_ENABLED: Int = 1311
    public const val ENSURE_MIN_TOUCH_TARGET_SIZE: Int = 1312
    public const val BACKGROUND_TINT_LIST: Int = 1313
    public const val STROKE_TINT: Int = 1314
    public const val ICON_TINT_LIST: Int = 1315
    public const val HELPER_TEXT: Int = 1316
    public const val ERROR_TEXT: Int = 1317
    public const val COUNTER_ENABLED: Int = 1318
    public const val COUNTER_MAX_LENGTH: Int = 1319
    public const val BOX_BACKGROUND_MODE: Int = 1320
    public const val BOX_CORNER_RADIUS_TOP_START: Int = 1321
    public const val BOX_CORNER_RADIUS_TOP_END: Int = 1322
    public const val BOX_CORNER_RADIUS_BOTTOM_START: Int = 1323
    public const val BOX_CORNER_RADIUS_BOTTOM_END: Int = 1324
    public const val BOX_BACKGROUND_COLOR: Int = 1325
    public const val BOX_STROKE_COLOR: Int = 1326
    public const val BOX_STROKE_WIDTH: Int = 1327
    public const val HINT_ENABLED: Int = 1328
    public const val HINT_ANIMATION_ENABLED: Int = 1329
    public const val PLACEHOLDER_TEXT: Int = 1330
    public const val START_ICON_DRAWABLE: Int = 1331
    public const val END_ICON_DRAWABLE: Int = 1332
    public const val PREFIX_TEXT: Int = 1444 // was 1332, collided with END_ICON_DRAWABLE (review r3 attr-ids)
    public const val SUFFIX_TEXT: Int = 1333
    public const val BOX_STROKE_WIDTH_FOCUSED: Int = 1334
    public const val CHIP_TEXT: Int = 1335
    public const val CHIP_ICON: Int = 1336
    public const val CHIP_ICON_ENABLED: Int = 1337
    public const val CLOSE_ICON: Int = 1338
    public const val CLOSE_ICON_ENABLED: Int = 1339
    public const val CHIP_BACKGROUND_COLOR: Int = 1340
    public const val CHIP_STROKE_COLOR: Int = 1341
    public const val CHIP_STROKE_WIDTH: Int = 1342
    public const val CHECKED_ICON: Int = 1343
    public const val CHECKED_ICON_VISIBLE: Int = 1344
    public const val CHIP_CORNER_RADIUS: Int = 1345
    public const val CHIP_MIN_HEIGHT: Int = 1346
    public const val CHIP_SPACING: Int = 1347
    public const val CLOSE_ICON_END_PADDING: Int = 1348
    public const val CLOSE_ICON_START_PADDING: Int = 1349
    public const val CLOSE_ICON_SIZE: Int = 1350
    public const val CHIP_MIN_TOUCH_TARGET_SIZE: Int = 1351
    public const val CHECKED_ICON_TINT: Int = 1352
    public const val CHIP_SPACING_HORIZONTAL: Int = 1353
    public const val CHIP_SPACING_VERTICAL: Int = 1354
    public const val SINGLE_SELECTION: Int = 1355
    public const val SELECTION_REQUIRED: Int = 1356
    public const val CHIP_GROUP_SINGLE_LINE: Int = 1357
    public const val ITEM_ICON_TINT: Int = 1358
    public const val ITEM_TEXT_COLOR: Int = 1359
    public const val ITEM_RIPPLE_COLOR: Int = 1360
    public const val ITEM_BACKGROUND: Int = 1361
    public const val LABEL_VISIBILITY_MODE: Int = 1362
    public const val TAB_GRAVITY: Int = 1363
    public const val TAB_MODE: Int = 1364
    public const val TAB_INDICATOR_COLOR: Int = 1365
    public const val TAB_INDICATOR_HEIGHT: Int = 1366
    public const val TAB_TEXT_COLOR: Int = 1367
    public const val TAB_SELECTED_TEXT_COLOR: Int = 1368
    public const val TAB_RIPPLE_COLOR: Int = 1369
    public const val TAB_INDICATOR_FULL_WIDTH: Int = 1370
    public const val TAB_INLINE_LABEL: Int = 1371
    public const val TAB_MULTI_SELECT: Int = 1372
    public const val TAB_INDICATOR_ANIMATION_DURATION: Int = 1373
    public const val TAB_BACKGROUND: Int = 1374
    public const val TAB_UNBOUNDED_RIPPLE: Int = 1375

    // CardView attributes (1400-1419)
    public const val CARD_CORNER_RADIUS: Int = 1400
    public const val CARD_ELEVATION: Int = 1401
    public const val CARD_BACKGROUND_COLOR: Int = 1402
    public const val CARD_PREVENT_CORNER_OVERLAP: Int = 1403
    public const val CARD_USE_COMPAT_PADDING: Int = 1404
    public const val CONTENT_PADDING: Int = 1405
    public const val CONTENT_PADDING_LEFT: Int = 1406
    public const val CONTENT_PADDING_TOP: Int = 1407
    public const val CONTENT_PADDING_RIGHT: Int = 1408
    public const val CONTENT_PADDING_BOTTOM: Int = 1409
    public const val CONTENT_PADDING_START: Int = 1410
    public const val CONTENT_PADDING_END: Int = 1411
    public const val CARD_MAX_ELEVATION: Int = 1412

    // FlexboxLayout attributes (1420-1439)
    public const val FLEX_DIRECTION: Int = 1420
    public const val FLEX_WRAP: Int = 1421
    public const val JUSTIFY_CONTENT: Int = 1422
    public const val ALIGN_ITEMS: Int = 1423
    public const val ALIGN_CONTENT: Int = 1424
    public const val ORDER: Int = 1425
    public const val FLEX_GROW: Int = 1426
    public const val FLEX_SHRINK: Int = 1427
    public const val ALIGN_SELF: Int = 1428
    public const val FLEX_BASIS_PERCENT: Int = 1429

    // GridLayout attributes (1440-1459)
    public const val GRID_COLUMN_COUNT: Int = 1440
    public const val GRID_ROW_COUNT: Int = 1441
    public const val GRID_ALIGNMENT_MODE: Int = 1442
    public const val USE_DEFAULT_MARGINS: Int = 1443

    // SwipeRefreshLayout attributes (1460-1479)
    public const val SWIPE_REFRESHING: Int = 1460
    public const val SWIPE_COLOR_SCHEME: Int = 1461
    public const val SWIPE_PROGRESS_BACKGROUND: Int = 1462
    public const val SWIPE_DISTANCE_TO_TRIGGER: Int = 1463

    // RecyclerView attributes (1480-1489)
    public const val RV_LAYOUT_MANAGER: Int = 1480
    public const val RV_SPAN_COUNT: Int = 1481
    public const val RV_REVERSE_LAYOUT: Int = 1482
    public const val RV_FIXED_SIZE: Int = 1483
    public const val RV_ITEM_ANIMATOR: Int = 1484

    // ListView attributes (1490-1499)
    public const val LIST_DIVIDER_HEIGHT: Int = 1490
    public const val LIST_CHOICE_MODE: Int = 1491
    public const val LIST_FAST_SCROLL: Int = 1492
    public const val LIST_STACK_FROM_BOTTOM: Int = 1493

    // Slider / RangeSlider attributes (1500-1509)
    public const val SLIDER_VALUE_FROM: Int = 1500
    public const val SLIDER_VALUE_TO: Int = 1501
    public const val SLIDER_STEP_SIZE: Int = 1502
    public const val SLIDER_VALUE: Int = 1503
    public const val SLIDER_VALUES: Int = 1504

    // CalendarView attributes (1510-1519)
    public const val CAL_DATE: Int = 1510
    public const val CAL_MIN_DATE: Int = 1511
    public const val CAL_MAX_DATE: Int = 1512
    public const val CAL_FIRST_DAY_OF_WEEK: Int = 1513

    // SearchView attributes (1520-1529)
    public const val SEARCH_QUERY_HINT: Int = 1520
    public const val SEARCH_QUERY: Int = 1521
    public const val SEARCH_ICONIFIED: Int = 1522
    public const val SEARCH_SUBMIT_ENABLED: Int = 1523

    // AutoCompleteTextView attributes (1530-1539)
    public const val AC_COMPLETION_HINT: Int = 1530
    public const val AC_THRESHOLD: Int = 1531

    // VideoView attributes (1540-1549)
    public const val VIDEO_URI: Int = 1540

    // Common view attributes, second batch (1550-1569)
    public const val KEEP_SCREEN_ON: Int = 1550
    public const val SOUND_EFFECTS_ENABLED: Int = 1551
    public const val HAPTIC_FEEDBACK_ENABLED: Int = 1552
    public const val SCROLLBAR_FADE_DURATION: Int = 1553
    public const val SCROLLBAR_STYLE: Int = 1554
    public const val TEXT_DIRECTION: Int = 1555
    public const val TEXT_ALIGNMENT: Int = 1556
    public const val VERTICAL_SCROLLBAR_ENABLED: Int = 1557
    public const val HORIZONTAL_SCROLLBAR_ENABLED: Int = 1558
    public const val DESCENDANT_FOCUSABILITY: Int = 1559
    public const val JUSTIFICATION_MODE: Int = 1560
    public const val LAYOUT_DIRECTION: Int = 1561
    public const val DRAWABLE_START: Int = 1562
    public const val DRAWABLE_END: Int = 1563
    public const val DRAWABLE_LEFT: Int = 1564
    public const val DRAWABLE_RIGHT: Int = 1565
    public const val DRAWABLE_TOP: Int = 1566
    public const val DRAWABLE_BOTTOM: Int = 1567
    public const val DRAWABLE_PADDING: Int = 1568

    // ConstraintLayout helpers (1580-1589)
    public const val BARRIER_DIRECTION: Int = 1580
    public const val REFERENCED_IDS: Int = 1581

    // Shape and state backgrounds on any view (1590-1599)
    public const val GRADIENT: Int = 1590
    public const val BACKGROUND_DISABLED: Int = 1591
    public const val BACKGROUND_PRESSED: Int = 1592
    public const val BACKGROUND_FOCUSED: Int = 1593
    public const val BACKGROUND_SELECTED: Int = 1594
    public const val BACKGROUND_CHECKED: Int = 1595
    public const val TAB_TITLES: Int = 1596
    public const val SELECTED_TAB: Int = 1597
    public const val MENU_ITEMS: Int = 1598
    public const val SELECTED_ITEM: Int = 1599
    public const val VIEW_PAGER: Int = 1600
    public const val DRAWER_ELEVATION: Int = 1601
    public const val SCRIM_COLOR: Int = 1602
    public const val DRAWER_LOCK_MODE: Int = 1603
    public const val PEEK_HEIGHT: Int = 1604
    public const val HIDEABLE: Int = 1605
    public const val SHEET_STATE: Int = 1606
    public const val ELLIPSIZE: Int = 1607
    public const val MIN_LINES: Int = 1608
    public const val LINES: Int = 1609
    public const val AUTO_LINK: Int = 1610
    public const val TEXT_IS_SELECTABLE: Int = 1611
    public const val LINE_HEIGHT: Int = 1612
    public const val TINT: Int = 1613
    public const val NUM_STARS: Int = 1614
    public const val IS_INDICATOR: Int = 1615
    public const val THUMB_TINT: Int = 1616
    public const val TRACK_TINT: Int = 1617
    public const val CONTENT_INSET_START: Int = 1618
    public const val CONTENT_INSET_END: Int = 1619
    public const val NAV_CONTENT_DESCRIPTION: Int = 1620
    public const val TITLE_CENTERED: Int = 1621
    public const val PROGRESS_TINT: Int = 1622
    public const val INDETERMINATE_TINT: Int = 1623
    public const val IME_OPTIONS: Int = 1624
    public const val TRACK_HEIGHT: Int = 1625
    public const val THUMB_RADIUS: Int = 1626
    public const val TRACK_COLOR_ACTIVE: Int = 1627
    public const val TRACK_COLOR_INACTIVE: Int = 1628
    public const val THUMB_COLOR: Int = 1629
    public const val END_ICON_MODE: Int = 1630
    public const val CARD_CHECKABLE: Int = 1631
    public const val ACTION_TEXT: Int = 1632
    public const val JAVASCRIPT_ENABLED: Int = 1633
    public const val DOM_STORAGE: Int = 1634
    public const val USER_AGENT: Int = 1635
    public const val WEB_URL: Int = 1636
    public const val WEB_HTML: Int = 1637
    /** The base url a WebView's inline `html` loads against, so relative links and images inside it resolve. */
    public const val WEB_BASE_URL: Int = 1996
    public const val SUPPORT_ZOOM: Int = 1638
    public const val VIDEO_LOOP: Int = 1639
    public const val VIDEO_AUTOPLAY: Int = 1640
    public const val MEDIA_CONTROLLER: Int = 1641
    public const val CHIP_ICON_TINT: Int = 1642
    public const val CHIP_START_PADDING: Int = 1643
    public const val CHIP_END_PADDING: Int = 1644
    public const val TEXT_START_PADDING: Int = 1645
    public const val TEXT_END_PADDING: Int = 1646
    public const val CARD_RIPPLE_COLOR: Int = 1647
    public const val CARD_STROKE_COLOR: Int = 1648
    public const val CARD_STROKE_WIDTH: Int = 1649
    public const val SNACK_ANIMATED: Int = 1650
    public const val SNACK_DURATION: Int = 1651
    public const val LIST_TRANSCRIPT_MODE: Int = 1652
    public const val FAB_MAX_IMAGE_SIZE: Int = 1653
    public const val APPBAR_LIFT_ON_SCROLL: Int = 1654
    public const val TAB_AUTO_REFRESH: Int = 1655
    public const val TAB_SMOOTH_SCROLL: Int = 1656
    public const val FAMILY_CHECKABLE: Int = 1657
    public const val INSET_TOP: Int = 1658
    public const val INSET_BOTTOM: Int = 1659
    public const val INSET_LEFT: Int = 1660
    public const val INSET_RIGHT: Int = 1661
    public const val ICON_TINT_MODE: Int = 1662
    public const val BACKGROUND_TINT_MODE: Int = 1663
    public const val SECONDARY_ICON_GRAVITY: Int = 1664
    public const val SECONDARY_ICON_TINT_MODE: Int = 1665
    public const val GROUP_SPACING: Int = 1666
    public const val CHECKED_ICON_GRAVITY: Int = 1667
    public const val USE_MATERIAL_THEME_COLORS: Int = 1668
    public const val CHECKED_STATE: Int = 1669
    public const val BUTTON_ICON_TINT_MODE: Int = 1670
    public const val BUTTON_TINT: Int = 1671
    public const val BUTTON_TINT_MODE: Int = 1672
    public const val DIVIDER_INSET_START: Int = 1673
    public const val DIVIDER_INSET_END: Int = 1674
    public const val THUMB_ICON_TINT_MODE: Int = 1675
    public const val TRACK_DECORATION_TINT_MODE: Int = 1676
    public const val INDICATOR_COLOR: Int = 1677
    public const val TRACK_COLOR: Int = 1678
    public const val SHOW_ANIMATION_BEHAVIOR: Int = 1679
    public const val HIDE_ANIMATION_BEHAVIOR: Int = 1680
    public const val INDICATOR_SIZE: Int = 1683
    public const val INDICATOR_DIRECTION: Int = 1684
    public const val TRACK_STOP_INDICATOR_SIZE: Int = 1685
    public const val LABEL_BEHAVIOR: Int = 1686
    public const val ITEM_ICON_SIZE: Int = 1687
    public const val ITEM_ACTIVE_BOLD: Int = 1688
    public const val ITEM_ICON_GRAVITY: Int = 1689
    public const val MENU_GRAVITY: Int = 1690
    public const val RAIL_EXPANDED: Int = 1691
    public const val FAB_ALIGNMENT_MODE: Int = 1692
    public const val FAB_ANCHOR_MODE: Int = 1693
    public const val FAB_ANIMATION_MODE: Int = 1694
    public const val MENU_ALIGNMENT_MODE: Int = 1695
    public const val THUMB_TINT_MODE: Int = 1696
    public const val TRACK_TINT_MODE: Int = 1697
    public const val TEXT_ON: Int = 1698
    public const val TEXT_OFF: Int = 1699
    public const val IMAGE_TINT_MODE: Int = 1700
    public const val DRAWABLE_TINT_MODE: Int = 1701
    public const val TICK_MARK_TINT_MODE: Int = 1702
    public const val CHECK_MARK_TINT_MODE: Int = 1703
    public const val CONTENT_INSET_LEFT: Int = 1704
    public const val CONTENT_INSET_RIGHT: Int = 1705
    public const val CONTENT_INSET_START_WITH_NAV: Int = 1706
    public const val CONTENT_INSET_END_WITH_ACTIONS: Int = 1707
    public const val NAVIGATION_ICON_TINT: Int = 1708
    public const val LOGO_SCALE_TYPE: Int = 1709
    public const val SPINNER_PROMPT: Int = 1710
    public const val DROP_DOWN_WIDTH: Int = 1711
    public const val DROP_DOWN_VERTICAL_OFFSET: Int = 1712
    public const val DROP_DOWN_HORIZONTAL_OFFSET: Int = 1713
    public const val CTL_TITLE_ENABLED: Int = 1715
    public const val CTL_TITLE_COLLAPSE_MODE: Int = 1716
    public const val CTL_EXPANDED_TITLE_GRAVITY: Int = 1717
    public const val CTL_COLLAPSED_TITLE_GRAVITY: Int = 1718
    public const val CTL_EXPANDED_TITLE_TEXT_SIZE: Int = 1719
    public const val CTL_COLLAPSED_TITLE_TEXT_SIZE: Int = 1720
    public const val CTL_CONTENT_SCRIM: Int = 1721
    public const val CTL_STATUS_BAR_SCRIM: Int = 1722
    public const val CTL_EXPANDED_TITLE_COLOR: Int = 1723
    public const val CTL_COLLAPSED_TITLE_COLOR: Int = 1724
    public const val SHOW_DELAY: Int = 1725
    public const val MIN_HIDE_DELAY: Int = 1726
    public const val TIL_BOX_STROKE_ERROR_COLOR: Int = 1727
    public const val TIL_HINT_TEXT_COLOR: Int = 1728
    public const val TIL_ERROR_TEXT_COLOR: Int = 1729
    public const val TIL_HELPER_TEXT_COLOR: Int = 1730
    public const val TIL_ERROR_CONTENT_DESC: Int = 1731
    public const val TIL_ERROR_ICON_TINT: Int = 1732
    public const val TIL_ERROR_ICON_TINT_MODE: Int = 1733
    public const val TIL_COUNTER_TEXT_COLOR: Int = 1734
    public const val TIL_COUNTER_OVERFLOW_TEXT_COLOR: Int = 1735
    public const val TIL_PLACEHOLDER_TEXT_COLOR: Int = 1736
    public const val TIL_CURSOR_COLOR: Int = 1737
    public const val TIL_CURSOR_ERROR_COLOR: Int = 1738
    public const val TIL_PREFIX_TEXT_COLOR: Int = 1739
    public const val TIL_SUFFIX_TEXT_COLOR: Int = 1740
    public const val TIL_EXPANDED_HINT_ENABLED: Int = 1741
    public const val TIL_START_ICON_CHECKABLE: Int = 1742
    public const val TIL_START_ICON_DESC: Int = 1743
    public const val TIL_START_ICON_TINT: Int = 1744
    public const val TIL_START_ICON_TINT_MODE: Int = 1745
    public const val TIL_START_ICON_SCALE_TYPE: Int = 1746
    public const val TIL_END_ICON_CHECKABLE: Int = 1747
    public const val TIL_END_ICON_DESC: Int = 1748
    public const val TIL_END_ICON_TINT: Int = 1749
    public const val TIL_END_ICON_TINT_MODE: Int = 1750
    public const val TIL_END_ICON_SCALE_TYPE: Int = 1751
    public const val TIL_PASSWORD_TOGGLE_TINT: Int = 1752
    public const val TIL_PASSWORD_TOGGLE_TINT_MODE: Int = 1753
    public const val LIFT_ON_SCROLL_COLOR: Int = 1754
    public const val NAV_HEADER_LAYOUT: Int = 1755
    public const val SB_TEXT_CENTERED: Int = 1756
    public const val SB_DEFAULT_SCROLL_FLAGS: Int = 1757
    public const val SB_ONLOAD_FADE_IN: Int = 1758
    public const val SV_SEARCH_PREFIX: Int = 1759
    public const val SV_ANIMATED_NAV_ICON: Int = 1760
    public const val SV_MENU_ITEMS_ANIMATED: Int = 1761
    public const val SV_AUTO_SHOW_KEYBOARD: Int = 1762
    public const val SV_USE_WINDOW_INSETS: Int = 1763
    public const val SV_STATUS_BAR_SPACER: Int = 1764
    public const val SIDE_DRAGGABLE: Int = 1765
    public const val SIDE_HIDE_FRICTION: Int = 1766
    public const val NAVBAR_ITEM_GRAVITY: Int = 1767
    public const val NAVBAR_MENU: Int = 1768
    public const val SPINNER_ENTRIES: Int = 1714

    // ProgressBar extras (1570-1579)
    public const val INDETERMINATE: Int = 1570
    public const val SECONDARY_PROGRESS: Int = 1571

    public const val CUSTOM_ATTR_START: Int = CustomAttributes.CUSTOM_ATTR_START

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
            CACHE_LAYER to "cacheLayer",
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
            ON_TOUCH to "onTouch",
            ON_KEY to "onKey",
            ON_SCROLL_CHANGED to "onScrollChanged",
            ON_DOUBLE_CLICK to "onDoubleClick",
            ON_DRAG to "onDrag",
            ON_HOVER to "onHover",
            ON_GENERIC_MOTION to "onGenericMotion",
            ON_CHECKED_CHANGED to "onCheckedChanged",
            ON_EDITOR_ACTION to "onEditorAction",
            ON_PROGRESS_CHANGED to "onProgressChanged",
            ON_ITEM_SELECTED to "onItemSelected",
            ON_BLUR to "onBlur",
            ON_FOCUS_GAINED to "onFocusGained",
            ON_ATTACH to "onAttach",
            ON_DETACH to "onDetach",
            ON_LAYOUT_CHANGE to "onLayoutChange",
            ON_CONTEXT_CLICK to "onContextClick",
            ON_REFRESH to "onRefresh",
            ON_CLOSE_ICON_CLICK to "onCloseIconClick",
            CAL_DATE to "date",
            CAL_MIN_DATE to "minDate",
            CAL_MAX_DATE to "maxDate",
            CAL_FIRST_DAY_OF_WEEK to "firstDayOfWeek",
            SEARCH_QUERY_HINT to "queryHint",
            SEARCH_QUERY to "query",
            SEARCH_ICONIFIED to "iconified",
            SEARCH_SUBMIT_ENABLED to "submitButtonEnabled",
            AC_COMPLETION_HINT to "completionHint",
            AC_THRESHOLD to "completionThreshold",
            VIDEO_URI to "videoUri",
            KEEP_SCREEN_ON to "keepScreenOn",
            SOUND_EFFECTS_ENABLED to "soundEffectsEnabled",
            HAPTIC_FEEDBACK_ENABLED to "hapticFeedbackEnabled",
            SCROLLBAR_FADE_DURATION to "scrollbarFadeDuration",
            SCROLLBAR_STYLE to "scrollbarStyle",
            TEXT_DIRECTION to "textDirection",
            LAYOUT_DIRECTION to "layoutDirection",
            BARRIER_DIRECTION to "barrierDirection",
            REFERENCED_IDS to "referencedIds",
            GRADIENT to "gradient",
            BACKGROUND_DISABLED to "backgroundDisabled",
            BACKGROUND_PRESSED to "backgroundPressed",
            BACKGROUND_FOCUSED to "backgroundFocused",
            BACKGROUND_SELECTED to "backgroundSelected",
            BACKGROUND_CHECKED to "backgroundChecked",
            TAB_TITLES to "tabs",
            MENU_ITEMS to "menuItems",
            SELECTED_ITEM to "selectedItem",
            VIEW_PAGER to "viewPager",
            DRAWER_ELEVATION to "drawerElevation",
            SCRIM_COLOR to "scrimColor",
            DRAWER_LOCK_MODE to "drawerLockMode",
            PEEK_HEIGHT to "peekHeight",
            HIDEABLE to "hideable",
            SHEET_STATE to "sheetState",
            ELLIPSIZE to "ellipsize",
            MIN_LINES to "minLines",
            LINES to "lines",
            AUTO_LINK to "autoLink",
            TEXT_IS_SELECTABLE to "textIsSelectable",
            LINE_HEIGHT to "lineHeight",
            TINT to "tint",
            NUM_STARS to "numStars",
            IS_INDICATOR to "isIndicator",
            THUMB_TINT to "thumbTint",
            TRACK_TINT to "trackTint",
            CONTENT_INSET_START to "contentInsetStart",
            CONTENT_INSET_END to "contentInsetEnd",
            NAV_CONTENT_DESCRIPTION to "navigationContentDescription",
            TITLE_CENTERED to "titleCentered",
            PROGRESS_TINT to "progressTint",
            INDETERMINATE_TINT to "indeterminateTint",
            IME_OPTIONS to "imeOptions",
            TRACK_HEIGHT to "trackHeight",
            THUMB_RADIUS to "thumbRadius",
            TRACK_COLOR_ACTIVE to "trackColorActive",
            TRACK_COLOR_INACTIVE to "trackColorInactive",
            THUMB_COLOR to "thumbColor",
            END_ICON_MODE to "endIconMode",
            CARD_CHECKABLE to "cardCheckable",
            ACTION_TEXT to "actionText",
            JAVASCRIPT_ENABLED to "javaScriptEnabled",
            DOM_STORAGE to "domStorageEnabled",
            USER_AGENT to "userAgent",
            WEB_URL to "url",
            WEB_HTML to "html",
            WEB_BASE_URL to "baseUrl",
            SUPPORT_ZOOM to "supportZoom",
            VIDEO_LOOP to "loop",
            VIDEO_AUTOPLAY to "autoplay",
            MEDIA_CONTROLLER to "mediaController",
            CHIP_ICON_TINT to "chipIconTint",
            CHIP_START_PADDING to "chipStartPadding",
            CHIP_END_PADDING to "chipEndPadding",
            TEXT_START_PADDING to "textStartPadding",
            TEXT_END_PADDING to "textEndPadding",
            CARD_RIPPLE_COLOR to "cardRippleColor",
            CARD_STROKE_COLOR to "cardStrokeColor",
            CARD_STROKE_WIDTH to "cardStrokeWidth",
            SNACK_ANIMATED to "animated",
            SNACK_DURATION to "duration",
            LIST_TRANSCRIPT_MODE to "transcriptMode",
            FAB_MAX_IMAGE_SIZE to "maxImageSize",
            APPBAR_LIFT_ON_SCROLL to "liftOnScroll",
            TAB_AUTO_REFRESH to "tabsAutoRefresh",
            TAB_SMOOTH_SCROLL to "tabsSmoothScroll",
            FAMILY_CHECKABLE to "checkable",
            INSET_TOP to "insetTop",
            INSET_BOTTOM to "insetBottom",
            INSET_LEFT to "insetLeft",
            INSET_RIGHT to "insetRight",
            ICON_TINT_MODE to "iconTintMode",
            BACKGROUND_TINT_MODE to "backgroundTintMode",
            SECONDARY_ICON_GRAVITY to "secondaryIconGravity",
            SECONDARY_ICON_TINT_MODE to "secondaryIconTintMode",
            GROUP_SPACING to "spacing",
            CHECKED_ICON_GRAVITY to "checkedIconGravity",
            USE_MATERIAL_THEME_COLORS to "useMaterialThemeColors",
            CHECKED_STATE to "checkedState",
            BUTTON_ICON_TINT_MODE to "buttonIconTintMode",
            BUTTON_TINT to "buttonTint",
            BUTTON_TINT_MODE to "buttonTintMode",
            DIVIDER_INSET_START to "dividerInsetStart",
            DIVIDER_INSET_END to "dividerInsetEnd",
            THUMB_ICON_TINT_MODE to "thumbIconTintMode",
            TRACK_DECORATION_TINT_MODE to "trackDecorationTintMode",
            INDICATOR_COLOR to "indicatorColor",
            TRACK_COLOR to "trackColor",
            SHOW_ANIMATION_BEHAVIOR to "showAnimationBehavior",
            HIDE_ANIMATION_BEHAVIOR to "hideAnimationBehavior",
            INDICATOR_SIZE to "indicatorSize",
            INDICATOR_DIRECTION to "indicatorDirection",
            TRACK_STOP_INDICATOR_SIZE to "trackStopIndicatorSize",
            LABEL_BEHAVIOR to "labelBehavior",
            ITEM_ICON_SIZE to "itemIconSize",
            ITEM_ACTIVE_BOLD to "itemTextAppearanceActiveBoldEnabled",
            ITEM_ICON_GRAVITY to "itemIconGravity",
            MENU_GRAVITY to "menuGravity",
            RAIL_EXPANDED to "expanded",
            FAB_ALIGNMENT_MODE to "fabAlignmentMode",
            FAB_ANCHOR_MODE to "fabAnchorMode",
            FAB_ANIMATION_MODE to "fabAnimationMode",
            MENU_ALIGNMENT_MODE to "menuAlignmentMode",
            THUMB_TINT_MODE to "thumbTintMode",
            TRACK_TINT_MODE to "trackTintMode",
            TEXT_ON to "textOn",
            TEXT_OFF to "textOff",
            IMAGE_TINT_MODE to "tintMode",
            DRAWABLE_TINT_MODE to "drawableTintMode",
            TICK_MARK_TINT_MODE to "tickMarkTintMode",
            CHECK_MARK_TINT_MODE to "checkMarkTintMode",
            CONTENT_INSET_LEFT to "contentInsetLeft",
            CONTENT_INSET_RIGHT to "contentInsetRight",
            CONTENT_INSET_START_WITH_NAV to "contentInsetStartWithNavigation",
            CONTENT_INSET_END_WITH_ACTIONS to "contentInsetEndWithActions",
            NAVIGATION_ICON_TINT to "navigationIconTint",
            LOGO_SCALE_TYPE to "logoScaleType",
            SPINNER_PROMPT to "prompt",
            DROP_DOWN_WIDTH to "dropDownWidth",
            DROP_DOWN_VERTICAL_OFFSET to "dropDownVerticalOffset",
            DROP_DOWN_HORIZONTAL_OFFSET to "dropDownHorizontalOffset",
            CTL_TITLE_ENABLED to "titleEnabled",
            CTL_TITLE_COLLAPSE_MODE to "titleCollapseMode",
            CTL_EXPANDED_TITLE_GRAVITY to "expandedTitleGravity",
            CTL_COLLAPSED_TITLE_GRAVITY to "collapsedTitleGravity",
            CTL_EXPANDED_TITLE_TEXT_SIZE to "expandedTitleTextSize",
            CTL_COLLAPSED_TITLE_TEXT_SIZE to "collapsedTitleTextSize",
            CTL_CONTENT_SCRIM to "contentScrim",
            CTL_STATUS_BAR_SCRIM to "statusBarScrim",
            CTL_EXPANDED_TITLE_COLOR to "expandedTitleTextColor",
            CTL_COLLAPSED_TITLE_COLOR to "collapsedTitleTextColor",
            SHOW_DELAY to "showDelay",
            MIN_HIDE_DELAY to "minHideDelay",
            TIL_BOX_STROKE_ERROR_COLOR to "boxStrokeErrorColor",
            TIL_HINT_TEXT_COLOR to "hintTextColor",
            TIL_ERROR_TEXT_COLOR to "errorTextColor",
            TIL_HELPER_TEXT_COLOR to "helperTextTextColor",
            TIL_ERROR_CONTENT_DESC to "errorContentDescription",
            TIL_ERROR_ICON_TINT to "errorIconTint",
            TIL_ERROR_ICON_TINT_MODE to "errorIconTintMode",
            TIL_COUNTER_TEXT_COLOR to "counterTextColor",
            TIL_COUNTER_OVERFLOW_TEXT_COLOR to "counterOverflowTextColor",
            TIL_PLACEHOLDER_TEXT_COLOR to "placeholderTextColor",
            TIL_CURSOR_COLOR to "cursorColor",
            TIL_CURSOR_ERROR_COLOR to "cursorErrorColor",
            TIL_PREFIX_TEXT_COLOR to "prefixTextColor",
            TIL_SUFFIX_TEXT_COLOR to "suffixTextColor",
            TIL_EXPANDED_HINT_ENABLED to "expandedHintEnabled",
            TIL_START_ICON_CHECKABLE to "startIconCheckable",
            TIL_START_ICON_DESC to "startIconContentDescription",
            TIL_START_ICON_TINT to "startIconTint",
            TIL_START_ICON_TINT_MODE to "startIconTintMode",
            TIL_START_ICON_SCALE_TYPE to "startIconScaleType",
            TIL_END_ICON_CHECKABLE to "endIconCheckable",
            TIL_END_ICON_DESC to "endIconContentDescription",
            TIL_END_ICON_TINT to "endIconTint",
            TIL_END_ICON_TINT_MODE to "endIconTintMode",
            TIL_END_ICON_SCALE_TYPE to "endIconScaleType",
            TIL_PASSWORD_TOGGLE_TINT to "passwordToggleTint",
            TIL_PASSWORD_TOGGLE_TINT_MODE to "passwordToggleTintMode",
            LIFT_ON_SCROLL_COLOR to "liftOnScrollColor",
            NAV_HEADER_LAYOUT to "headerLayout",
            SB_TEXT_CENTERED to "textCentered",
            SB_DEFAULT_SCROLL_FLAGS to "defaultScrollFlagsEnabled",
            SB_ONLOAD_FADE_IN to "onLoadAnimationFadeInEnabled",
            SV_SEARCH_PREFIX to "searchPrefixText",
            SV_ANIMATED_NAV_ICON to "animatedNavigationIcon",
            SV_MENU_ITEMS_ANIMATED to "menuItemsAnimated",
            SV_AUTO_SHOW_KEYBOARD to "autoShowKeyboard",
            SV_USE_WINDOW_INSETS to "useWindowInsetsController",
            SV_STATUS_BAR_SPACER to "statusBarSpacerEnabled",
            SIDE_DRAGGABLE to "draggable",
            SIDE_HIDE_FRICTION to "hideFriction",
            NAVBAR_ITEM_GRAVITY to "itemGravity",
            NAVBAR_MENU to "menu",
            SPINNER_ENTRIES to "entries",
            SELECTED_TAB to "selectedTab",
            DRAWABLE_START to "drawableStart",
            DRAWABLE_END to "drawableEnd",
            DRAWABLE_LEFT to "drawableLeft",
            DRAWABLE_RIGHT to "drawableRight",
            DRAWABLE_TOP to "drawableTop",
            DRAWABLE_BOTTOM to "drawableBottom",
            DRAWABLE_PADDING to "drawablePadding",
            TEXT_ALIGNMENT to "textAlignment",
            VERTICAL_SCROLLBAR_ENABLED to "verticalScrollbarEnabled",
            HORIZONTAL_SCROLLBAR_ENABLED to "horizontalScrollbarEnabled",
            DESCENDANT_FOCUSABILITY to "descendantFocusability",
            JUSTIFICATION_MODE to "justificationMode",
            INDETERMINATE to "indeterminate",
            SECONDARY_PROGRESS to "secondaryProgress",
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
            S8_TAB_PADDING_START to "tabPaddingStart",
            S8_TAB_PADDING_TOP to "tabPaddingTop",
            S8_TAB_PADDING_END to "tabPaddingEnd",
            S8_TAB_PADDING_BOTTOM to "tabPaddingBottom",
            S8_TAB_PADDING to "tabPadding",
            S8_TAB_MIN_WIDTH to "tabMinWidth",
            S9_AUTO_SIZE_PRESET_SIZES to "autoSizePresetSizes",
            S9_BASELINE_ALIGNED_CHILD_INDEX to "baselineAlignedChildIndex",
            S9_ADD_ELEVATION_SHADOW to "addElevationShadow",
            S9_REMOVE_EMBEDDED_FAB_ELEVATION to "removeEmbeddedFabElevation",
            S9_SCROLLING_ENABLED to "scrollingEnabled",
            S9_MEASURE_BOTTOM_PADDING_FROM_LABEL_BASELINE to "measureBottomPaddingFromLabelBaseline",
            S9_CONTENT_MARGIN_TOP to "contentMarginTop",
            RV_SNAP to "snap",
            RV_ITEM_SPACING to "listItemSpacing",
            RV_ITEM_VIEW_CACHE_SIZE to "itemViewCacheSize",
            RV_STACK_FROM_END to "stackFromEnd",
            VP_USER_INPUT_ENABLED to "userInputEnabled",
            V_TOOLTIP_TEXT to "tooltipText",
            V_CLIP_TO_OUTLINE to "clipToOutline",
            V_PIVOT_X to "pivotX",
            V_PIVOT_Y to "pivotY",
            V_SCREEN_READER_FOCUSABLE to "screenReaderFocusable",
            V_ACCESSIBILITY_HEADING to "accessibilityHeading",
            V_KEYBOARD_NAV_CLUSTER to "keyboardNavigationCluster",
            V_FOCUSED_BY_DEFAULT to "focusedByDefault",
            TV_BREAK_STRATEGY to "breakStrategy",
            TV_HYPHENATION_FREQUENCY to "hyphenationFrequency",
            TV_FONT_FEATURE_SETTINGS to "fontFeatureSettings",
            TV_FONT_VARIATION_SETTINGS to "fontVariationSettings",
            TV_FALLBACK_LINE_SPACING to "fallbackLineSpacing",
            V_FOREGROUND_GRAVITY to "foregroundGravity",
            V_FOREGROUND_TINT to "foregroundTint",
            V_AUTOFILL_HINTS to "autofillHints",
            V_IMPORTANT_FOR_AUTOFILL to "importantForAutofill",
            V_SCROLLBARS to "scrollbars",
            V_FADE_SCROLLBARS to "fadeScrollbars",
            V_SCROLLBAR_SIZE to "scrollbarSize",
            V_SCROLLBAR_FADE_DELAY to "scrollbarDefaultDelayBeforeFade",
            V_VERTICAL_SCROLLBAR_POSITION to "verticalScrollbarPosition",
            V_FORCE_DARK_ALLOWED to "forceDarkAllowed",
            V_ACCESSIBILITY_LIVE_REGION to "accessibilityLiveRegion",
            V_SCROLL_CONTAINER to "isScrollContainer",
            V_DEFAULT_FOCUS_HIGHLIGHT to "defaultFocusHighlightEnabled",
            V_SCROLL_INDICATORS to "scrollIndicators",
            V_FADING_EDGE_LENGTH to "fadingEdgeLength",
            V_REQUIRES_FADING_EDGE to "requiresFadingEdge",
            V_CONTEXT_CLICKABLE to "contextClickable",
            V_SAVE_ENABLED to "saveEnabled",
            V_FILTER_TOUCHES_OBSCURED to "filterTouchesWhenObscured",
            TV_LINKS_CLICKABLE to "linksClickable",
            TV_FREEZES_TEXT to "freezesText",
            TV_INCLUDE_FONT_PADDING to "includeFontPadding",
            TV_HIGHLIGHT_COLOR to "highlightColor",
            TV_LINK_TEXT_COLOR to "linkTextColor",
            V_IMPORTANT_FOR_CONTENT_CAPTURE to "importantForContentCapture",
            V_AUTO_HANDWRITING_ENABLED to "autoHandwritingEnabled",
            V_ACCESSIBILITY_PANE_TITLE to "accessibilityPaneTitle",
            VG_TOUCHSCREEN_BLOCKS_FOCUS to "touchscreenBlocksFocus",
            V_STATE_DESCRIPTION to "stateDescription",
            TV_PRIVATE_IME_OPTIONS to "privateImeOptions",
            TV_LINE_BREAK_STYLE to "lineBreakStyle",
            TV_LINE_BREAK_WORD_STYLE to "lineBreakWordStyle",
            S8_TRACK_ICON_ACTIVE_START to "trackIconActiveStart",
            S8_TRACK_ICON_ACTIVE_END to "trackIconActiveEnd",
            S8_TRACK_ICON_INACTIVE_START to "trackIconInactiveStart",
            S8_TRACK_ICON_INACTIVE_END to "trackIconInactiveEnd",
            S8_COMPAT_PRESSED_TRANSLATION_Z to "compatPressedTranslationZ",
            S8_COMPAT_HOVERED_FOCUSED_TRANSLATION_Z to "compatHoveredFocusedTranslationZ",
            S8_SHOW_MOTION_SPEC to "showMotionSpec",
            S8_HIDE_MOTION_SPEC to "hideMotionSpec",
            S8_TAB_MAX_WIDTH to "tabMaxWidth",
            S8_CHIP_SURFACE_COLOR to "chipSurfaceColor",
            S8_ITEM_MIN_HEIGHT to "itemMinHeight",
            S8_COLLAPSED_ITEM_MIN_HEIGHT to "collapsedItemMinHeight",
            S8_EXPANDED_ITEM_MIN_HEIGHT to "expandedItemMinHeight",
            S8_FAB_CRADLE_VERTICAL_OFFSET to "fabCradleVerticalOffset",
            S7_THUMB to "thumb",
            S7_TRACK to "track",
            S7_THUMB_ICON to "thumbIcon",
            S7_TRACK_DECORATION to "trackDecoration",
            S7_BUTTON_ICON to "buttonIcon",
            S7_ERROR_ICON_DRAWABLE to "errorIconDrawable",
            S7_COLLAPSE_ICON to "collapseIcon",
            S7_STATUS_BAR_FOREGROUND to "statusBarForeground",
            S7_OVERFLOW_BUTTON_ICON to "overflowButtonIcon",
            S7_ITEM_TEXT_APPEARANCE_ACTIVE to "itemTextAppearanceActive",
            S7_ITEM_TEXT_APPEARANCE_INACTIVE to "itemTextAppearanceInactive",
            S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_ACTIVE to "horizontalItemTextAppearanceActive",
            S7_HORIZONTAL_ITEM_TEXT_APPEARANCE_INACTIVE to "horizontalItemTextAppearanceInactive",
            S7_ITEM_TEXT_APPEARANCE to "itemTextAppearance",
            S7_PLACEHOLDER_TEXT_APPEARANCE to "placeholderTextAppearance",
            S7_ERROR_TEXT_APPEARANCE to "errorTextAppearance",
            S7_HELPER_TEXT_TEXT_APPEARANCE to "helperTextTextAppearance",
            S7_HINT_TEXT_APPEARANCE to "hintTextAppearance",
            S7_COUNTER_TEXT_APPEARANCE to "counterTextAppearance",
            S7_COUNTER_OVERFLOW_TEXT_APPEARANCE to "counterOverflowTextAppearance",
            S7_PREFIX_TEXT_APPEARANCE to "prefixTextAppearance",
            S7_SUFFIX_TEXT_APPEARANCE to "suffixTextAppearance",
            S7_COLLAPSED_TITLE_TEXT_APPEARANCE to "collapsedTitleTextAppearance",
            S7_EXPANDED_TITLE_TEXT_APPEARANCE to "expandedTitleTextAppearance",
            S7_COLLAPSED_SUBTITLE_TEXT_APPEARANCE to "collapsedSubtitleTextAppearance",
            S7_EXPANDED_SUBTITLE_TEXT_APPEARANCE to "expandedSubtitleTextAppearance",
            S7_TITLE_TEXT_APPEARANCE to "titleTextAppearance",
            S7_SUBTITLE_TEXT_APPEARANCE to "subtitleTextAppearance",
            S6_ITEM_HORIZONTAL_PADDING to "itemHorizontalPadding",
            S6_ITEM_VERTICAL_PADDING to "itemVerticalPadding",
            S6_ITEM_ICON_PADDING to "itemIconPadding",
            S6_ITEM_MAX_LINES to "itemMaxLines",
            S6_TOP_INSET_SCRIM_ENABLED to "topInsetScrimEnabled",
            S6_BOTTOM_INSET_SCRIM_ENABLED to "bottomInsetScrimEnabled",
            S6_START_INSET_SCRIM_ENABLED to "startInsetScrimEnabled",
            S6_END_INSET_SCRIM_ENABLED to "endInsetScrimEnabled",
            S6_SUBHEADER_INSET_START to "subheaderInsetStart",
            S6_SUBHEADER_INSET_END to "subheaderInsetEnd",
            S5_WEIGHT_SUM to "weightSum",
            S5_BASELINE_ALIGNED to "baselineAligned",
            S5_MEASURE_WITH_LARGEST_CHILD to "measureWithLargestChild",
            S5_DIVIDER_PADDING to "dividerPadding",
            S5_SHOW_DIVIDERS to "showDividers",
            S5_AUTO_SIZE_TEXT_TYPE to "autoSizeTextType",
            S5_AUTO_SIZE_MIN_TEXT_SIZE to "autoSizeMinTextSize",
            S5_AUTO_SIZE_MAX_TEXT_SIZE to "autoSizeMaxTextSize",
            S5_AUTO_SIZE_STEP_GRANULARITY to "autoSizeStepGranularity",
            S5_FIRST_BASELINE_TO_TOP_HEIGHT to "firstBaselineToTopHeight",
            S5_LAST_BASELINE_TO_BOTTOM_HEIGHT to "lastBaselineToBottomHeight",
            S5_TEXT_LOCALE to "textLocale",
            S4B_SWITCH_PADDING to "switchPadding",
            S4B_SWITCH_MIN_WIDTH to "switchMinWidth",
            S4B_THUMB_TEXT_PADDING to "thumbTextPadding",
            S4B_SPLIT_TRACK to "splitTrack",
            S4B_SHOW_TEXT to "showText",
            S4_TRACK_INNER_CORNER_RADIUS to "trackInnerCornerRadius",
            S4_TRACK_STOP_INDICATOR_PADDING to "trackStopIndicatorPadding",
            S4_INDICATOR_INSET to "indicatorInset",
            S4_OVERFLOW_MODE to "overflowMode",
            S3_THUMB_ICON_SIZE to "thumbIconSize",
            S3_THUMB_ICON_TINT to "thumbIconTint",
            S3_TRACK_DECORATION_TINT to "trackDecorationTint",
            S3_ERROR_SHOWN to "errorShown",
            S3_ERROR_ACCESSIBILITY_LABEL to "errorAccessibilityLabel",
            S3_BUTTON_ICON_TINT to "buttonIconTint",
            S3_EXPANDED_TITLE_MARGIN_START to "expandedTitleMarginStart",
            S3_EXPANDED_TITLE_MARGIN_TOP to "expandedTitleMarginTop",
            S3_EXPANDED_TITLE_MARGIN_END to "expandedTitleMarginEnd",
            S3_EXPANDED_TITLE_MARGIN_BOTTOM to "expandedTitleMarginBottom",
            S3_EXPANDED_TITLE_SPACING to "expandedTitleSpacing",
            S3_TITLE_MAX_LINES to "titleMaxLines",
            S3_EXTRA_MULTILINE_HEIGHT_ENABLED to "extraMultilineHeightEnabled",
            S3_FORCE_APPLY_SYSTEM_WINDOW_INSET_TOP to "forceApplySystemWindowInsetTop",
            S3_SCRIM_VISIBLE_HEIGHT_TRIGGER to "scrimVisibleHeightTrigger",
            S3_SCRIM_ANIMATION_DURATION to "scrimAnimationDuration",
            S3_MIN_EMS to "minEms",
            S3_MAX_EMS to "maxEms",
            S3_HINT_MAX_LINES to "hintMaxLines",
            S3_ERROR_ENABLED to "errorEnabled",
            S3_HELPER_TEXT_ENABLED to "helperTextEnabled",
            S3_START_ICON_MIN_SIZE to "startIconMinSize",
            S3_END_ICON_MIN_SIZE to "endIconMinSize",
            S3_TITLE_MARGIN_START to "titleMarginStart",
            S3_TITLE_MARGIN_TOP to "titleMarginTop",
            S3_TITLE_MARGIN_END to "titleMarginEnd",
            S3_TITLE_MARGIN_BOTTOM to "titleMarginBottom",
            S3_LOGO_DESCRIPTION to "logoDescription",
            S3_COLLAPSE_CONTENT_DESCRIPTION to "collapseContentDescription",
            S3_SIMPLE_ITEM_SELECTED_COLOR to "simpleItemSelectedColor",
            S2_SUBMENU_DIVIDERS_ENABLED to "submenuDividersEnabled",
            S2_ITEM_SPACING to "itemSpacing",
            S2_FAB_CRADLE_MARGIN to "fabCradleMargin",
            S2_FAB_CRADLE_ROUNDED_CORNER_RADIUS to "fabCradleRoundedCornerRadius",
            S2_FAB_ALIGNMENT_MODE_END_MARGIN to "fabAlignmentModeEndMargin",
            S2_HIDE_ON_SCROLL to "hideOnScroll",
            S2_CARD_FOREGROUND_COLOR to "cardForegroundColor",
            S2_CHECKED_ICON_SIZE to "checkedIconSize",
            S2_CHECKED_ICON_MARGIN to "checkedIconMargin",
            S2_ITEM_PADDING_TOP to "itemPaddingTop",
            S2_ITEM_PADDING_BOTTOM to "itemPaddingBottom",
            S2_LABEL_MAX_LINES to "labelMaxLines",
            S2_LABEL_FONT_SCALING_ENABLED to "labelFontScalingEnabled",
            S2_ACTIVE_INDICATOR_LABEL_PADDING to "activeIndicatorLabelPadding",
            S2_ICON_LABEL_HORIZONTAL_SPACING to "iconLabelHorizontalSpacing",
            STUB_LAYOUT to "stubLayout",
            ITEM_SHAPE_APPEARANCE to "itemShapeAppearance",
            SW_CENTERED to "centered",
            SW_CONTINUOUS_MODE_TICK_COUNT to "continuousModeTickCount",
            SW_HALO_COLOR to "haloColor",
            SW_HALO_RADIUS to "haloRadius",
            SW_THUMB_ELEVATION to "thumbElevation",
            SW_THUMB_HEIGHT to "thumbHeight",
            SW_THUMB_WIDTH to "thumbWidth",
            SW_THUMB_STROKE_COLOR to "thumbStrokeColor",
            SW_THUMB_STROKE_WIDTH to "thumbStrokeWidth",
            SW_THUMB_TRACK_GAP_SIZE to "thumbTrackGapSize",
            SW_TICK_COLOR to "tickColor",
            SW_TICK_COLOR_ACTIVE to "tickColorActive",
            SW_TICK_COLOR_INACTIVE to "tickColorInactive",
            SW_TICK_RADIUS_ACTIVE to "tickRadiusActive",
            SW_TICK_RADIUS_INACTIVE to "tickRadiusInactive",
            SW_TICK_VISIBLE to "tickVisible",
            SW_TICK_VISIBILITY_MODE to "tickVisibilityMode",
            SW_TRACK_CORNER_SIZE to "trackCornerSize",
            SW_TRACK_INSIDE_CORNER_SIZE to "trackInsideCornerSize",
            SW_TRACK_ICON_SIZE to "trackIconSize",
            SW_TRACK_ICON_ACTIVE_COLOR to "trackIconActiveColor",
            SW_TRACK_ICON_INACTIVE_COLOR to "trackIconInactiveColor",
            SW_CHIP_ICON_SIZE to "chipIconSize",
            SW_CHIP_ICON_VISIBLE to "chipIconVisible",
            SW_CLOSE_ICON_VISIBLE to "closeIconVisible",
            SW_CLOSE_ICON_TINT to "closeIconTint",
            SW_CHECKED_ICON_ENABLED to "checkedIconEnabled",
            SW_ICON_START_PADDING to "iconStartPadding",
            SW_ICON_END_PADDING to "iconEndPadding",
            SW_USE_COMPAT_PADDING to "useCompatPadding",
            SW_FAB_CUSTOM_SIZE to "fabCustomSize",
            FAB_BORDER_WIDTH to "borderWidth",
            SW_ICON_PADDING to "iconPadding",
            SW_OPTICAL_CENTER_ENABLED to "opticalCenterEnabled",
            SW_TOGGLE_CHECKED_STATE_ON_CLICK to "toggleCheckedStateOnClick",
            SW_TAB_ICON_TINT to "tabIconTint",
            SW_TAB_INDICATOR_ANIMATION_MODE to "tabIndicatorAnimationMode",
            SW_TAB_INDICATOR_GRAVITY to "tabIndicatorGravity",
            SHAPE_APPEARANCE_OVERLAY to "shapeAppearanceOverlay",
            TEXT_APPEARANCE to "textAppearance",
            PADDING_TOP_SYSTEM_INSETS to "paddingTopSystemWindowInsets",
            PADDING_BOTTOM_SYSTEM_INSETS to "paddingBottomSystemWindowInsets",
            PADDING_START_SYSTEM_INSETS to "paddingStartSystemWindowInsets",
            PADDING_END_SYSTEM_INSETS to "paddingEndSystemWindowInsets",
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
            // SwipeRefreshLayout (1460-1463)
            SWIPE_REFRESHING to "refreshing",
            SWIPE_COLOR_SCHEME to "colorScheme",
            SWIPE_PROGRESS_BACKGROUND to "progressBackgroundColor",
            SWIPE_DISTANCE_TO_TRIGGER to "distanceToTrigger",
            RV_LAYOUT_MANAGER to "layoutManager",
            RV_SPAN_COUNT to "spanCount",
            RV_REVERSE_LAYOUT to "reverseLayout",
            RV_FIXED_SIZE to "hasFixedSize",
            RV_ITEM_ANIMATOR to "itemAnimator",
            LIST_DIVIDER_HEIGHT to "dividerHeight",
            LIST_CHOICE_MODE to "choiceMode",
            LIST_FAST_SCROLL to "fastScrollEnabled",
            LIST_STACK_FROM_BOTTOM to "stackFromBottom",
            SLIDER_VALUE_FROM to "valueFrom",
            SLIDER_VALUE_TO to "valueTo",
            SLIDER_STEP_SIZE to "stepSize",
            SLIDER_VALUE to "value",
            SLIDER_VALUES to "values",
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
            USE_DEFAULT_MARGINS to "useDefaultMargins",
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
    public fun fromString(key: String): Int = fromStringInline(key)

    /**
     * Alias for [fromString]. Resolves a string attribute name to its integer ID.
     *
     * @param name The string attribute name.
     * @return The integer attribute ID, or 0 if unknown.
     */
    @JvmStatic
    public fun forName(name: String): Int = fromString(name)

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
    public fun registerCustomAttr(name: String): Int = CustomAttributes.registerCustomAttr(name)

    /**
     * Installs a custom attribute at the id the build assigned it, from the committed catalog.
     * Generated code calls this once at init so a declared name resolves to one id everywhere.
     * A name that already has an id keeps it.
     */
    @JvmStatic
    public fun seedCustomAttr(
        name: String,
        id: Int,
    ) {
        CustomAttributes.seed(name, id)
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
    public fun nameFor(id: Int): String? = nameMap[id] ?: CustomAttributes.getCustomAttrName(id)

    /**
     * Alias for [nameFor]. Returns the string name for the given attribute ID.
     *
     * @param id The integer attribute ID.
     * @return The string name, or `null` if unknown.
     */
    @JvmStatic
    public fun getName(id: Int): String? = nameFor(id)

    /**
     * Returns the number of registered custom attributes.
     *
     * @return The count of custom attributes currently registered.
     */
    @JvmStatic
    public fun getCustomAttrCount(): Int = CustomAttributes.getCustomAttrCount()

    /**
     * Clears all custom attribute registrations and resets the ID counter.
     *
     * Built-in attributes are unaffected. Typically called during teardown or reinitialization.
     */
    @JvmStatic
    public fun clearCustomAttrs() {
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
    public fun fromStringInline(key: String): Int = idMap[key] ?: CustomAttributes.getCustomAttrId(key) ?: 0
}
