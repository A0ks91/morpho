package com.morpho.compose.nativeui
import androidx.core.graphics.toColorInt

import com.morpho.core.parser.LayoutNode

public object NativeMapper {
    private val ELLIPSIZE_VALUES = setOf("end", "start", "middle", "marquee")
    private val DIVIDER_VALUES = setOf("beginning", "middle", "end")
    private val PROGRESS_TYPES = setOf("ProgressBar", "LinearProgressIndicator", "CircularProgressIndicator")
    private val EDIT_TYPES = setOf("EditText", "TextInputEditText", "AppCompatEditText", "MaterialAutoCompleteTextView")
    private val IMAGE_TYPES = setOf("ImageView", "ImageButton", "AppCompatImageView", "AppCompatImageButton", "ShapeableImageView")

    /**
     * The attribute names the style block reads. One pass over the node's own attributes fills a slot per key, so each
     * key is hashed once per node instead of once per use, which is where nearly half the mapper's time went.
     */
    private enum class StyleKey(val attr: String) {
        ALPHA("alpha"),
        BACKGROUND("background"),
        BACKGROUND_PRESSED("backgroundPressed"),
        BACKGROUND_TINT("backgroundTint"),
        BACKGROUND_TINT_LIST("backgroundTintList"),
        BACKGROUND_TINT_MODE("backgroundTintMode"),
        CACHE_LAYER("cacheLayer"),
        CARD_BACKGROUND_COLOR("cardBackgroundColor"),
        CARD_CHECKABLE("cardCheckable"),
        CARD_CHECKED_STROKE_COLOR("cardCheckedStrokeColor"),
        CARD_CORNER_RADIUS("cardCornerRadius"),
        CARD_ELEVATION("cardElevation"),
        CARD_FOREGROUND_COLOR("cardForegroundColor"),
        CARD_MAX_ELEVATION("cardMaxElevation"),
        CARD_RIPPLE_COLOR("cardRippleColor"),
        CARD_STROKE_COLOR("cardStrokeColor"),
        CARD_STROKE_WIDTH("cardStrokeWidth"),
        CHECKED("checked"),
        CHECKED_ICON("checkedIcon"),
        CHECKED_ICON_GRAVITY("checkedIconGravity"),
        CHECKED_ICON_MARGIN("checkedIconMargin"),
        CHECKED_ICON_SIZE("checkedIconSize"),
        CHECKED_ICON_TINT("checkedIconTint"),
        CLICKABLE("clickable"),
        CLIP_CHILDREN("clipChildren"),
        CLIP_TO_OUTLINE("clipToOutline"),
        CORNER_FAMILY("cornerFamily"),
        CORNER_RADIUS("cornerRadius"),
        DESCENDANT_FOCUSABILITY("descendantFocusability"),
        ELEVATION("elevation"),
        ENABLED("enabled"),
        FITS_SYSTEM_WINDOWS("fitsSystemWindows"),
        FOCUSABLE("focusable"),
        FOCUSABLE_IN_TOUCH_MODE("focusableInTouchMode"),
        FORCE_APPLY_SYSTEM_WINDOW_INSET_TOP("forceApplySystemWindowInsetTop"),
        FOREGROUND("foreground"),
        GRADIENT("gradient"),
        HAPTIC_FEEDBACK_ENABLED("hapticFeedbackEnabled"),
        IMPORTANT_FOR_ACCESSIBILITY("importantForAccessibility"),
        KEEP_SCREEN_ON("keepScreenOn"),
        LAYER_TYPE("layerType"),
        LAYOUT_DIRECTION("layoutDirection"),
        LONG_CLICKABLE("longClickable"),
        MAX_HEIGHT("maxHeight"),
        MAX_WIDTH("maxWidth"),
        MIN_HEIGHT("minHeight"),
        MIN_WIDTH("minWidth"),
        PADDING_BOTTOM_SYSTEM_WINDOW_INSETS("paddingBottomSystemWindowInsets"),
        PADDING_END_SYSTEM_WINDOW_INSETS("paddingEndSystemWindowInsets"),
        PADDING_START_SYSTEM_WINDOW_INSETS("paddingStartSystemWindowInsets"),
        PADDING_TOP_SYSTEM_WINDOW_INSETS("paddingTopSystemWindowInsets"),
        RADIUS("radius"),
        ROTATION("rotation"),
        ROTATION_X("rotationX"),
        ROTATION_Y("rotationY"),
        SCALE_X("scaleX"),
        SCALE_Y("scaleY"),
        SELECTED("selected"),
        SHAPE_APPEARANCE("shapeAppearance"),
        SHAPE_APPEARANCE_OVERLAY("shapeAppearanceOverlay"),
        SOUND_EFFECTS_ENABLED("soundEffectsEnabled"),
        SPLIT_MOTION_EVENTS("splitMotionEvents"),
        STROKE_COLOR("strokeColor"),
        STROKE_TINT("strokeTint"),
        STROKE_WIDTH("strokeWidth"),
        TAG("tag"),
        TRANSFORM_PIVOT_X("transformPivotX"),
        TRANSFORM_PIVOT_Y("transformPivotY"),
        TRANSITION_NAME("transitionName"),
        TRANSLATION_X("translationX"),
        TRANSLATION_Y("translationY"),
        TRANSLATION_Z("translationZ"),
    }

    private val STYLE_KEY_BY_ATTR: Map<String, StyleKey> = StyleKey.entries.associateBy { it.attr }

    /** One slot per [StyleKey], filled from the node's attributes. */
    private class StyleValues(a: Map<String, Any?>) {
        private val slots = arrayOfNulls<Any?>(StyleKey.entries.size)

        init {
            for ((k, value) in a) {
                val key = STYLE_KEY_BY_ATTR[k] ?: continue
                slots[key.ordinal] = value
            }
        }

        operator fun get(key: StyleKey): Any? = slots[key.ordinal]
    }

    public fun map(
        node: LayoutNode,
        onUnsupported: (String) -> Unit = {},
    ): NativeSpec {
        val a = node.attributes.orEmpty()
        val lp = node.layoutParams.orEmpty()
        // A CollapsingToolbarLayout shrinks its own height as it collapses, so its declared height is kept on the spec instead of a fixed style height.
        if (node.type == "CollapsingToolbarLayout" && a["ctlHeight"] == null && (lp["height"] != null || a["height"] != null)) {
            val h = (lp["height"] ?: a["height"])
            val movedA = HashMap<String, Any>(a).also { it.remove("height"); it["ctlHeight"] = h!! }
            val movedLp = HashMap<String, Any>(lp).also { it.remove("height") }
            return map(node.copy(attributes = movedA, layoutParams = movedLp), onUnsupported)
        }
        // `layoutMarginStart`, `layoutGravity` and the other layout-prefixed spellings mean the same as the plain layout-param key.
        if (a.keys.any { it in LAYOUT_ALIASES } || lp.keys.any { it in LAYOUT_ALIASES }) {
            val movedLp = HashMap<String, Any>(lp)
            val movedA = HashMap<String, Any>(a)
            for (k in LAYOUT_ALIASES) {
                val plain = k.removePrefix("layout").replaceFirstChar { it.lowercase() }
                val v = movedLp.remove(k) ?: movedA.remove(k)
                movedA.remove(k)
                if (v != null && movedLp[plain] == null && movedA[plain] == null) movedLp[plain] = v
            }
            return map(node.copy(attributes = movedA, layoutParams = movedLp), onUnsupported)
        }
        // A Material card's contentPadding* is the space between the card edge and its content: the same as padding here.
        if (node.type in CARD_TYPES && a.keys.any { it.startsWith("contentPadding") }) {
            val moved = HashMap<String, Any>(a)
            for (side in listOf("", "Start", "End", "Left", "Right", "Top", "Bottom")) {
                val v = moved.remove("contentPadding$side")
                if (v != null && moved["padding$side"] == null) moved["padding$side"] = v
            }
            return map(node.copy(attributes = moved), onUnsupported)
        }

        fun p(key: String): Any? = lp[key] ?: a[key]
        val any: (String) -> Any? = ::p
        val visibility = (a["visibility"] as? String)?.lowercase()
        // A progress indicator with a minHideDelay or a hide animation stays in the tree while gone, so the delay or animation can run before it leaves.
        val keepForDelay = node.type in PROGRESS_TYPES && (dp(a["minHideDelay"]) > 0f || (a["hideAnimationBehavior"]?.toString()?.trim()?.lowercase() in setOf("outward", "inward", "escape")))
        if (visibility == "gone" && !keepForDelay) return NativeSpec.Unsupported("gone")
        val base = mapBase(node, onUnsupported)
        if (base is NativeSpec.Unsupported || !(hasStyleAttributes(a, lp) || VIEW_EVENTS.any { node.interaction?.get(it)?.action != null })) return base
        val sv = StyleValues(a)
        val style =
            NativeSpec.Style(
                backgroundArgb =
                    color(sv[StyleKey.BACKGROUND])
                        ?: if (node.type == "MaterialCardView" || node.type == "CardView") color(sv[StyleKey.CARD_BACKGROUND_COLOR]) ?: color(sv[StyleKey.BACKGROUND_TINT] ?: sv[StyleKey.BACKGROUND_TINT_LIST]) else null,
                alpha = (sv[StyleKey.ALPHA] as? Number)?.toFloat() ?: (sv[StyleKey.ALPHA] as? String)?.toFloatOrNull() ?: 1f,
                visibility = if (visibility == "invisible") NativeSpec.Visibility.INVISIBLE else NativeSpec.Visibility.VISIBLE,
                fillWidth = (p("width") as? String)?.lowercase() == "match_parent",
                fillHeight = (p("height") as? String)?.lowercase() == "match_parent",
                widthDp = if (node.type == "Space" || node.type in IMAGE_TYPES) 0f else dp(p("width")),
                heightDp = if (node.type == "Space" || node.type in IMAGE_TYPES) 0f else dp(p("height")),
                weight = dp(p("weight")),
                minWidthDp = dp(sv[StyleKey.MIN_WIDTH]),
                minHeightDp = dp(sv[StyleKey.MIN_HEIGHT]),
                maxWidthDp = dp(sv[StyleKey.MAX_WIDTH]),
                maxHeightDp = dp(sv[StyleKey.MAX_HEIGHT]),
                marginDp = dp(p("margin")),
                margin = insets(MARGIN_KEYS, any),
                padding = plus(plus(insets(PADDING_KEYS, any), cardCompatPadding(node, a)), fabCompatPadding(node, a)),
                cornerDp =
                    dp(sv[StyleKey.CORNER_RADIUS]).takeIf { it > 0f }
                        ?: if (node.type == "MaterialCardView" || node.type == "CardView") {
                            dp(sv[StyleKey.CARD_CORNER_RADIUS]).takeIf { it > 0f } ?: dp(sv[StyleKey.RADIUS])
                        } else {
                            0f
                        },
                backgroundRef = ref(sv[StyleKey.BACKGROUND]) ?: if (node.type == "MaterialCardView" || node.type == "CardView") ref(sv[StyleKey.CARD_BACKGROUND_COLOR]) ?: ref(sv[StyleKey.BACKGROUND_TINT] ?: sv[StyleKey.BACKGROUND_TINT_LIST]) else null,
                cornerFamily = sv[StyleKey.CORNER_FAMILY]?.toString()?.trim()?.lowercase()?.takeIf { it == "cut" || it == "rounded" },
                cornerSizesDp = cornerSizes(a),
                shapeStyle = (sv[StyleKey.SHAPE_APPEARANCE] ?: sv[StyleKey.SHAPE_APPEARANCE_OVERLAY])?.toString()?.takeIf { it.startsWith("@") && it.contains(":style/") || it.startsWith("@style/") },
                strokeArgb = color(sv[StyleKey.STROKE_COLOR]) ?: color(sv[StyleKey.CARD_STROKE_COLOR]) ?: strokeTintArgb(sv[StyleKey.STROKE_TINT]),
                strokeDp = dp(sv[StyleKey.STROKE_WIDTH]).takeIf { it > 0f } ?: dp(sv[StyleKey.CARD_STROKE_WIDTH]),
                elevationDp =
                    (dp(sv[StyleKey.ELEVATION]).takeIf { it > 0f } ?: dp(sv[StyleKey.CARD_ELEVATION])).let { e ->
                        val max = dp(sv[StyleKey.CARD_MAX_ELEVATION])
                        if (max > 0f && e > max) max else e
                    },
                gradient = gradient(sv[StyleKey.GRADIENT]),
                pressedBackgroundArgb = color(sv[StyleKey.BACKGROUND_PRESSED]),
                stateBackgrounds = stateBackgrounds(a),
                staticStates =
                    if (!hasStateBackgroundValue(a)) {
                        emptySet()
                    } else {
                        buildSet {
                            if (sv[StyleKey.ENABLED] == false || sv[StyleKey.ENABLED] == "false") add("disabled")
                            if (sv[StyleKey.SELECTED] == true || sv[StyleKey.SELECTED] == "true") add("selected")
                            if (sv[StyleKey.CHECKED] == true || sv[StyleKey.CHECKED] == "true") add("checked")
                        }
                    },
                rotation = num(sv[StyleKey.ROTATION], 0f),
                rotationX = num(sv[StyleKey.ROTATION_X], 0f),
                rotationY = num(sv[StyleKey.ROTATION_Y], 0f),
                scaleX = num(sv[StyleKey.SCALE_X], 1f),
                scaleY = num(sv[StyleKey.SCALE_Y], 1f),
                translationXDp = dp(sv[StyleKey.TRANSLATION_X]),
                translationYDp = dp(sv[StyleKey.TRANSLATION_Y]),
                pivotXDp = if (sv[StyleKey.TRANSFORM_PIVOT_X] == null) Float.NaN else dp(sv[StyleKey.TRANSFORM_PIVOT_X]),
                pivotYDp = if (sv[StyleKey.TRANSFORM_PIVOT_Y] == null) Float.NaN else dp(sv[StyleKey.TRANSFORM_PIVOT_Y]),
                accessibility = sv[StyleKey.IMPORTANT_FOR_ACCESSIBILITY]?.toString()?.trim()?.lowercase()?.let { if (it == "no") "no" else if (it == "nohidedescendants") "noHideDescendants" else "" }.orEmpty(),
                translationZDp = dp(sv[StyleKey.TRANSLATION_Z]),
                clip = flag(sv[StyleKey.CLIP_CHILDREN]) || flag(sv[StyleKey.CLIP_TO_OUTLINE]),
                keepScreenOn = flag(sv[StyleKey.KEEP_SCREEN_ON]),
                cacheLayer = flag(sv[StyleKey.CACHE_LAYER]),
                layerType = sv[StyleKey.LAYER_TYPE]?.toString()?.trim()?.lowercase()?.takeIf { it == "none" || it == "software" || it == "hardware" }.orEmpty(),
                soundEffects = sv[StyleKey.SOUND_EFFECTS_ENABLED]?.let { flag(it) } ?: true,
                hapticFeedback = sv[StyleKey.HAPTIC_FEEDBACK_ENABLED]?.let { flag(it) } ?: true,
                tag = (sv[StyleKey.TAG] as? String).orEmpty(),
                transitionName = (sv[StyleKey.TRANSITION_NAME] as? String).orEmpty(),
                fitsSystemWindows = flag(sv[StyleKey.FITS_SYSTEM_WINDOWS]),
                systemInsetsSides =
                    buildSet {
                        if (flag(sv[StyleKey.PADDING_TOP_SYSTEM_WINDOW_INSETS]) || flag(sv[StyleKey.FORCE_APPLY_SYSTEM_WINDOW_INSET_TOP])) add("top")
                        if (flag(sv[StyleKey.PADDING_BOTTOM_SYSTEM_WINDOW_INSETS])) add("bottom")
                        if (flag(sv[StyleKey.PADDING_START_SYSTEM_WINDOW_INSETS])) add("start")
                        if (flag(sv[StyleKey.PADDING_END_SYSTEM_WINDOW_INSETS])) add("end")
                    },
                focusable = flag(sv[StyleKey.FOCUSABLE]),
                focusableInTouchMode = flag(sv[StyleKey.FOCUSABLE_IN_TOUCH_MODE]),
                blockDescendantFocus = sv[StyleKey.DESCENDANT_FOCUSABILITY]?.toString()?.trim()?.lowercase() == "blocksdescendants",
                splitMotionEvents = sv[StyleKey.SPLIT_MOTION_EVENTS]?.let { flag(it) } ?: true,
                clickable = flag(sv[StyleKey.CLICKABLE]) && node.type !in CLICK_OWN_TYPES,
                longClickable = flag(sv[StyleKey.LONG_CLICKABLE]) && node.type !in CLICK_OWN_TYPES,
                clickAction = if (node.type in CLICK_OWN_TYPES) null else node.interaction?.get("onClick")?.action,
                events = VIEW_EVENTS.mapNotNull { n -> node.interaction?.get(n)?.action?.let { n to it } }.toMap(),
                checkable = flag(sv[StyleKey.CARD_CHECKABLE]),
                checked = flag(sv[StyleKey.CARD_CHECKABLE]) && flag(sv[StyleKey.CHECKED]),
                checkedStrokeArgb = color(sv[StyleKey.CARD_CHECKED_STROKE_COLOR]),
                // MaterialCardView cardForegroundColor is the ripple colour of its foreground drawable: the same slot as cardRippleColor here.
                rippleArgb = color(sv[StyleKey.CARD_RIPPLE_COLOR] ?: sv[StyleKey.CARD_FOREGROUND_COLOR]),
                maxElevationDp = dp(sv[StyleKey.CARD_MAX_ELEVATION]),
                // MaterialCardView checked icon (checkedIcon/Gravity/Size/Margin/Tint): an overlay at a card corner while checked. M3 cards ship no default icon.
                cardCheckedIcon = if (node.type in CARD_TYPES) drawableName(sv[StyleKey.CHECKED_ICON]) else "",
                cardCheckedIconTintArgb = if (node.type in CARD_TYPES) color(sv[StyleKey.CHECKED_ICON_TINT]) else null,
                cardCheckedIconTintRef = if (node.type in CARD_TYPES) ref(sv[StyleKey.CHECKED_ICON_TINT]) ?: if (sv[StyleKey.CHECKED_ICON] != null && sv[StyleKey.CHECKED_ICON_TINT] == null) "?attr/colorSecondary" else null else null,
                cardCheckedIconSizeDp = if (node.type in CARD_TYPES) dp(sv[StyleKey.CHECKED_ICON_SIZE]).let { if (it > 0f) it else 24f } else 24f,
                cardCheckedIconMarginDp = if (node.type in CARD_TYPES) dp(sv[StyleKey.CHECKED_ICON_MARGIN]) else 0f,
                cardCheckedIconEnd = node.type !in CARD_TYPES || sv[StyleKey.CHECKED_ICON_GRAVITY]?.toString()?.trim()?.lowercase()?.contains("start") != true,
                cardCheckedIconBottom = node.type in CARD_TYPES && sv[StyleKey.CHECKED_ICON_GRAVITY]?.toString()?.trim()?.lowercase()?.contains("bottom") == true,
                // The theme attr `elevationOverlayEnabled` (Material dark themes) only overlays card-type backgrounds that match ?attr/colorSurface.
                elevationOverlay = node.type in CARD_TYPES,
                foregroundArgb = color(sv[StyleKey.FOREGROUND]),
                foregroundRef = ref(sv[StyleKey.FOREGROUND]),
                backgroundTintArgb = if (node.type in CLICK_OWN_TYPES) null else color(sv[StyleKey.BACKGROUND_TINT] ?: sv[StyleKey.BACKGROUND_TINT_LIST]),
                backgroundTintRef = if (node.type in CLICK_OWN_TYPES) null else ref(sv[StyleKey.BACKGROUND_TINT] ?: sv[StyleKey.BACKGROUND_TINT_LIST]),
                backgroundTintMode = sv[StyleKey.BACKGROUND_TINT_MODE]?.toString()?.trim()?.lowercase().orEmpty(),
                viewId = if (flag(sv[StyleKey.FOCUSABLE]) || listOf("nextFocusUp", "nextFocusDown", "nextFocusLeft", "nextFocusRight", "nextFocusForward").any { a[it] != null }) node.id.orEmpty() else "",
                nextFocus = listOf("up" to "nextFocusUp", "down" to "nextFocusDown", "left" to "nextFocusLeft", "right" to "nextFocusRight", "next" to "nextFocusForward").mapNotNull { (role, key) -> a[key]?.toString()?.trim()?.removePrefix("@+id/")?.removePrefix("@id/")?.takeIf { it.isNotEmpty() }?.let { role to it } }.toMap(),
                direction =
                    when ((sv[StyleKey.LAYOUT_DIRECTION] as? String)?.trim()?.lowercase()) {
                        "rtl" -> NativeSpec.Direction.RTL
                        "ltr" -> NativeSpec.Direction.LTR
                        else -> NativeSpec.Direction.INHERIT
                    },
            )
        return if (style.isDefault) base else NativeSpec.Styled(base, style)
    }

    /**
     * RelativeLayout rules as constraint keys, so the constraint solver places the children: `below` is top-to-bottom of the
     * target, `toRightOf` is left-to-right, `alignParentTop` is top-to-top of the parent, `centerInParent` pins all four sides
     * to the parent, and so on. Close to Android, not identical: a child that is pinned to both sides while wrapping its
     * content is centered between them, and Android's relative layout would stretch it to the pinned width.
     */
    internal fun relativeToConstraints(n: Map<String, Any?>): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        for ((k, v) in n) {
            val target = RELATIVE_TARGET[k]
            val parentSides = RELATIVE_PARENT[k]
            when {
                target != null -> out[target] = v
                parentSides != null && (v == true || v?.toString()?.lowercase() == "true") -> for (side in parentSides) out[side] = "parent"
                parentSides == null -> out[k] = v
            }
        }
        return out
    }

    /** Events any styled view can run; each calls its action with a suffix (see RenderStyled). */
    private val VIEW_EVENTS =
        listOf(
            "onLongClick", "onDoubleClick", "onFocusChange", "onFocusGained", "onBlur", "onAttach", "onDetach",
            "onLayoutChange", "onTouch", "onHover", "onKey", "onContextClick", "onGenericMotion", "onDrag",
        )

    private val RELATIVE_TARGET =
        mapOf(
            "below" to "toptobottom", "above" to "bottomtotop", "toleft" to "righttoleft", "toright" to "lefttoright",
            "tostart" to "starttoend", "toend" to "endtostart", "aligntop" to "toptotop", "alignbottom" to "bottomtobottom",
            "alignleft" to "lefttoleft", "alignright" to "righttoright", "alignstart" to "starttostart", "alignend" to "endtoend",
            "alignbaseline" to "baselinetobaseline",
        )

    private val RELATIVE_PARENT =
        mapOf(
            "alignparenttop" to listOf("toptotop"), "alignparentbottom" to listOf("bottomtobottom"),
            "alignparentleft" to listOf("lefttoleft"), "alignparentright" to listOf("righttoright"),
            "alignparentstart" to listOf("starttostart"), "alignparentend" to listOf("endtoend"),
            "centerinparent" to listOf("lefttoleft", "righttoright", "toptotop", "bottomtobottom"),
            "centerhorizontal" to listOf("lefttoleft", "righttoright"), "centervertical" to listOf("toptotop", "bottomtobottom"),
        )

    /** A drawable attribute value as a drawable name: `@drawable/` is stripped like for images; anything else is kept; none is empty. */
    private fun drawableName(v: Any?): String =
        v?.toString()?.let { if (it.startsWith("@drawable/")) it.removePrefix("@drawable/") else it }.orEmpty()

    /** Keyboard kind for an `inputType` value such as `textEmailAddress` or `number|numberDecimal`; empty for plain text. */
    @com.morpho.annot.MorphoInternalApi public fun keyboardKind(v: Any?): String {
        val t = v?.toString()?.lowercase() ?: return ""
        return when {
            "numberpassword" in t -> "numberPassword"
            "password" in t -> "password"
            "emailaddress" in t -> "email"
            "phone" in t -> "phone"
            "uri" in t -> "uri"
            "decimal" in t -> "decimal"
            "number" in t -> "number"
            else -> ""
        }
    }

    /** Keyboard action key for an `imeOptions` value such as `actionDone` or `actionSearch|flagNoExtractUi`; empty when none is named. */
    @com.morpho.annot.MorphoInternalApi public fun imeActionKind(v: Any?): String {
        val t = v?.toString()?.lowercase() ?: return ""
        return when {
            "actiondone" in t -> "done"
            "actionnext" in t -> "next"
            "actionsearch" in t -> "search"
            "actionsend" in t -> "send"
            "actiongo" in t -> "go"
            "actionprevious" in t -> "previous"
            "actionnone" in t -> "none"
            else -> ""
        }
    }

    /** `tabPadding` for all sides, overridden per side by `tabPaddingStart/Top/End/Bottom`. */
    private fun tabPadding(a: Map<String, Any?>): NativeSpec.Insets {
        val all = dp(a["tabPadding"])
        fun side(k: String) = if (a[k] != null) dp(a[k]) else all
        val i = NativeSpec.Insets(left = side("tabPaddingStart"), top = side("tabPaddingTop"), right = side("tabPaddingEnd"), bottom = side("tabPaddingBottom"))
        return if (i == NativeSpec.Insets()) ZERO_INSETS else i
    }

    private fun flag(v: Any?): Boolean = v == true || v?.toString()?.trim()?.lowercase() == "true"

    /**
     * MaterialCheckBox and MaterialRadioButton `useMaterialThemeColors`: the roles of the Material theme tint list,
     * resolved from the app's own theme (AppCompat's colorControlActivated and friends) like a real view resolves them.
     */
    private val CONTROL_THEME_TINTS: Map<String, String> =
        mapOf(
            "themeChecked" to "?attr/colorControlActivated",
            "themeError" to "?attr/colorError",
            "themeSurface" to "?attr/colorSurface",
            "themeOnSurface" to "?attr/colorOnSurface",
        )

    /** Types that already handle their own tap and tint: the button family, chips, FABs and Material cards. */
    private val CLICK_OWN_TYPES = setOf("Button", "MaterialButton", "AppCompatButton", "Chip", "FloatingActionButton", "ExtendedFloatingActionButton", "ImageButton")

    private val STYLE_KEYS: Set<String> =
        buildSet {
            addAll(
                listOf(
                    "background", "cardBackgroundColor", "cardStrokeColor", "cardStrokeWidth", "cardElevation", "alpha", "rotation", "rotationX", "rotationY", "scaleX", "scaleY", "translationX", "translationY", "translationZ", "transformPivotX", "transformPivotY", "importantForAccessibility", "visibility", "width", "height", "weight", "minWidth", "minHeight", "maxWidth", "maxHeight",
                    "margin", "marginHorizontal", "marginVertical", "marginStart", "marginEnd", "marginLeft",
                    "marginTop", "marginRight", "marginBottom", "padding", "paddingHorizontal", "paddingVertical",
                    "paddingStart", "paddingEnd", "paddingLeft", "paddingTop", "paddingRight", "paddingBottom",
                    "cornerRadius", "cardCornerRadius", "radius", "cornerFamily", "cornerSizeTopLeft",
                    "cornerSizeTopRight", "cornerSizeBottomRight", "cornerSizeBottomLeft", "shapeAppearance",
                    "shapeAppearanceOverlay", "strokeColor", "strokeTint", "strokeWidth", "elevation", "gradient",
                    "backgroundPressed", "clipChildren", "clipToOutline", "focusable", "focusableInTouchMode", "descendantFocusability", "splitMotionEvents", "clickable", "longClickable", "foreground", "backgroundTint", "backgroundTintList", "layoutDirection", "enabled", "selected", "checked", "keepScreenOn", "cacheLayer", "layerType", "tag", "transitionName", "soundEffectsEnabled", "hapticFeedbackEnabled", "fitsSystemWindows", "paddingTopSystemWindowInsets", "paddingBottomSystemWindowInsets", "paddingStartSystemWindowInsets", "paddingEndSystemWindowInsets", "forceApplySystemWindowInsetTop",
                    "useCompatPadding", "cardCheckable", "cardCheckedStrokeColor", "cardRippleColor", "cardForegroundColor", "cardMaxElevation", "cardUseCompatPadding", "cardPreventCornerOverlap",
                    "checkedIcon", "checkedIconTint", "checkedIconSize", "checkedIconMargin", "checkedIconGravity",
                ),
            )
            for (st in StateSelector.STATES) add("background" + st.replaceFirstChar { it.uppercase() })
        }

    /** True when the node sets anything the style reads. Over-approximates on purpose: a miss would drop a style. */
    private fun scrollbars(a: Map<String, Any?>): NativeSpec.Scrollbars {
        val overScroll = a["overScrollMode"]?.toString()?.trim()?.lowercase().orEmpty()
        val mask = a["scrollbars"]?.toString()?.lowercase()
        fun axis(name: String, bit: String) = a[name]?.let { it.toString() == "true" } ?: (mask?.contains(bit) ?: true)
        val style = a["scrollbarStyle"]?.toString()?.lowercase().orEmpty()
        return NativeSpec.Scrollbars(
            verticalEnabled = axis("verticalScrollbarEnabled", "vertical"),
            horizontalEnabled = axis("horizontalScrollbarEnabled", "horizontal"),
            fadeDurationMs = a["scrollbarFadeDuration"]?.toString()?.toIntOrNull()?.coerceAtLeast(0) ?: 250,
            inset = style == "insideinset" || style == "outsideinset",
            overScrollNever = overScroll == "never",
            overScrollAlways = overScroll == "always",
        )
    }

    private fun hasStyleAttributes(
        a: Map<String, Any?>,
        lp: Map<String, Any?>,
    ): Boolean {
        // Walk the node's own keys (a handful) instead of every style key (dozens) with two lookups each.
        for (k in a.keys) if (k in STYLE_KEYS) return true
        for (k in lp.keys) if (k in STYLE_KEYS) return true
        return false
    }

    /** The key names of one inset family, built once: `prefix + side` per node was a string per lookup. */
    private class InsetsKeys(prefix: String) {
        val horizontal = prefix + "Horizontal"
        val vertical = prefix + "Vertical"
        val start = prefix + "Start"
        val end = prefix + "End"
        val left = prefix + "Left"
        val top = prefix + "Top"
        val right = prefix + "Right"
        val bottom = prefix + "Bottom"
    }

    private val MARGIN_KEYS = InsetsKeys("margin")
    private val PADDING_KEYS = InsetsKeys("padding")
    private val LAYOUT_ALIASES = setOf("layoutGravity", "layoutWidth", "layoutHeight", "layoutWeight", "layoutMargin", "layoutMarginStart", "layoutMarginEnd", "layoutMarginLeft", "layoutMarginRight", "layoutMarginTop", "layoutMarginBottom", "layoutMarginHorizontal", "layoutMarginVertical")
    private val CARD_TYPES = setOf("MaterialCardView", "CardView", "CircularRevealCardView", "ListItemCardView")
    private val ZERO_INSETS = NativeSpec.Insets(left = 0f, top = 0f, right = 0f, bottom = 0f, start = 0f, end = 0f)

    /** Adds two insets, side by side; the logical sides stay where they are. */
    private fun plus(
        a: NativeSpec.Insets,
        b: NativeSpec.Insets,
    ): NativeSpec.Insets {
        if (b === ZERO_INSETS) return a
        if (a === ZERO_INSETS) return b
        return NativeSpec.Insets(
            left = a.left + b.left,
            top = a.top + b.top,
            right = a.right + b.right,
            bottom = a.bottom + b.bottom,
            start = a.start,
            end = a.end,
        )
    }

    /**
     * `cardUseCompatPadding` (and `cardPreventCornerOverlap`, on by default): the inset CardView adds around its
     * content so the drawn shadow and the rounded corners do not cover it. Material's own figures:
     * horizontal = maxElevation (+ 0.293 x cornerRadius when the corners are kept clear), vertical = 1.5 x maxElevation (+ the same).
     */
    private fun cardCompatPadding(
        node: LayoutNode,
        a: Map<String, Any?>,
    ): NativeSpec.Insets {
        if (node.type !in CARD_TYPES || !flag(a["cardUseCompatPadding"])) return ZERO_INSETS
        // Measured against a real MaterialCardView: the inset follows the max elevation (2dp when unset), not the elevation.
        val maxElev = dp(a["cardMaxElevation"]).takeIf { it > 0f } ?: 2f
        val clearCorners = a["cardPreventCornerOverlap"]?.let { flag(it) } ?: true
        val radius = dp(a["cardCornerRadius"]).takeIf { it > 0f } ?: dp(a["radius"])
        val corner = if (clearCorners) (1f - 0.70710678f) * radius else 0f
        val h = maxElev + corner
        val v = maxElev * 1.5f + corner
        return NativeSpec.Insets(left = h, top = v, right = h, bottom = v, start = 0f, end = 0f)
    }

    /**
     * FloatingActionButton `useCompatPadding` (FloatingActionButtonImpl.getPadding): horizontal = max(touch-target padding, ceil(elevation + pressedTranslationZ)),
     * vertical = max(touch-target padding, ceil(1.5 x that shadow size)); the touch-target padding is (48dp - button size) / 2 while ensureMinTouchTargetSize is on.
     * Defaults of the Material 3 FAB style: elevation 6dp, pressedTranslationZ 0dp.
     */
    private fun fabCompatPadding(
        node: LayoutNode,
        a: Map<String, Any?>,
    ): NativeSpec.Insets {
        if (node.type != "FloatingActionButton" || !flag(a["useCompatPadding"])) return ZERO_INSETS
        val size = dp(a["fabCustomSize"]).takeIf { it > 0f } ?: when ((a["fabSize"] ?: a["size"])?.toString()?.trim()?.lowercase()) {
            "mini" -> 40f
            "large" -> 96f
            else -> 56f
        }
        val ensure = a["ensureMinTouchTargetSize"]?.toString()?.trim()?.lowercase() != "false"
        val touch = if (ensure) maxOf(((48f - size) / 2f).toInt().toFloat(), 0f) else 0f
        val shadow = (if (a["elevation"] != null) dp(a["elevation"]) else 6f) + dp(a["pressedTranslationZ"])
        val h = maxOf(touch, kotlin.math.ceil(shadow))
        val v = maxOf(touch, kotlin.math.ceil(shadow * 1.5f))
        return NativeSpec.Insets(left = h, top = v, right = h, bottom = v, start = 0f, end = 0f)
    }

    /** No insets are the common case, so it shares one instance instead of allocating one per node. */
    private fun insets(
        k: InsetsKeys,
        any: (String) -> Any?,
    ): NativeSpec.Insets {
        val h = dp(any(k.horizontal))
        val v = dp(any(k.vertical))
        val start = dp(any(k.start))
        val end = dp(any(k.end))
        val left = dp(any(k.left))
        val top = dp(any(k.top))
        val right = dp(any(k.right))
        val bottom = dp(any(k.bottom))
        if (h == 0f && v == 0f && start == 0f && end == 0f && left == 0f && top == 0f && right == 0f && bottom == 0f) return ZERO_INSETS
        // Horizontal is a symmetric shorthand; a logical side replaces it on that edge so it is not counted twice.
        return NativeSpec.Insets(
            left = if (left != 0f) left else if (start != 0f) 0f else h,
            top = if (top != 0f) top else v,
            right = if (right != 0f) right else if (end != 0f) 0f else h,
            bottom = if (bottom != 0f) bottom else v,
            start = start,
            end = end,
        )
    }

    /** Corner sizes only when the node sets one: the list and the map were built for every node. */
    private fun cornerSizes(a: Map<String, Any>): List<Float> {
        if (!a.containsKey("cornerSizeTopLeft") && !a.containsKey("cornerSizeTopRight") &&
            !a.containsKey("cornerSizeBottomRight") && !a.containsKey("cornerSizeBottomLeft")
        ) {
            return emptyList()
        }
        return listOf("cornerSizeTopLeft", "cornerSizeTopRight", "cornerSizeBottomRight", "cornerSizeBottomLeft")
            .map { k -> if (a.containsKey(k)) dp(a[k]) else -1f }
            .let { l -> if (l.all { it < 0f }) emptyList() else l }
    }

    /** Per-state backgrounds only when the node sets one; otherwise every node built an empty map. */
    /** `strokeTint` is a colour or a state map; the stroke is drawn in its resting colour (the `default` entry). */
    private fun strokeTintArgb(v: Any?): Int? = (v as? Map<*, *>)?.get("default")?.let { color(it) } ?: color(v)

    /** `backgroundDisabled`, `backgroundPressed`... built once: one string per state per node was the top cost in a profile. */
    private val STATE_BACKGROUND_KEYS: Array<String> = Array(StateSelector.STATES.size) { "background" + StateSelector.STATES[it].replaceFirstChar { c -> c.uppercase() } }

    private fun hasStateBackground(a: Map<String, Any>): Boolean {
        for (k in STATE_BACKGROUND_KEYS) if (a.containsKey(k)) return true
        return false
    }

    private fun hasStateBackgroundValue(a: Map<String, Any>): Boolean {
        for (k in STATE_BACKGROUND_KEYS) if (a[k] != null) return true
        return false
    }

    private fun stateBackgrounds(a: Map<String, Any>): Map<String, Int> {
        if (!hasStateBackground(a)) return emptyMap()
        return StateSelector.STATES
            .mapIndexedNotNull { i, st ->
                color(a[STATE_BACKGROUND_KEYS[i]])?.let { st to it }
            }.toMap()
    }

    /** "linear(#RRGGBB,#RRGGBB[,angle])" with two or more colors. Anything else is ignored. */
    @com.morpho.annot.MorphoInternalApi public fun gradient(v: Any?): NativeSpec.Gradient? {
        val s = (v as? String)?.trim() ?: return null
        if (!s.startsWith("linear(") || !s.endsWith(")")) return null
        val parts = s.substring(7, s.length - 1).split(',').map { it.trim() }
        val colors = parts.mapNotNull { color(it) }
        if (colors.size < 2) return null
        val angle = parts.drop(colors.size).firstOrNull()?.toFloatOrNull() ?: 0f
        return NativeSpec.Gradient(colors, angle)
    }

    /** A GridLayout as cells with a row, column and spans, placed the way Android's auto placement does. */
    private fun animLayoutChanges(a: Map<String, Any?>): Boolean = a["animateLayoutChanges"]?.toString()?.trim()?.lowercase() == "true"

    private fun gridSpec(
        node: LayoutNode,
        onUnsupported: (String) -> Unit,
        pad: Float,
    ): NativeSpec {
        val a = node.attributes.orEmpty()
        // useDefaultMargins (GridLayout.getDefaultMargin): every child without a margin of its own gets half of the 8dp default
        // gap, 4dp, on each side; a Space child gets none.
        val defaultMargins = flag(a["useDefaultMargins"])
        val kids =
            node.children.orEmpty().mapNotNull { rawChild ->
                val child =
                    if (defaultMargins && rawChild.type != "Space" && normalizedParams(rawChild).keys.none { it.startsWith("margin") }) {
                        rawChild.copy(layoutParams = rawChild.layoutParams.orEmpty() + ("margin" to "4dp"))
                    } else {
                        rawChild
                    }
                val spec = map(child, onUnsupported)
                if (spec is NativeSpec.Unsupported && spec.type == "gone") null else child to spec
            }
        val items =
            kids.map { (child, _) ->
                val p = normalizedParams(child)
                GridSolver.Item(
                    row = p["row"]?.let { dp(it).toInt() },
                    column = p["column"]?.let { dp(it).toInt() },
                    rowSpan = dp(p["rowspan"]).toInt().coerceAtLeast(1),
                    columnSpan = dp(p["columnspan"]).toInt().coerceAtLeast(1),
                )
            }
        val weights =
            kids.map { (child, _) ->
                val p = normalizedParams(child)
                (dp(p["columnweight"]).coerceAtLeast(0f)) to (dp(p["rowweight"]).coerceAtLeast(0f))
            }
        // layout_gravity lives in layoutParams; the child's own `gravity` attribute is something else (its content).
        val gravities =
            kids.map { (child, _) ->
                child.layoutParams.orEmpty().entries
                    .firstOrNull { com.morpho.core.parser.LayoutKeys.normalize(it.key) == "gravity" }
                    ?.value
                    ?.toString()
                    .orEmpty()
            }
        val vertical = a["orientation"]?.toString()?.trim()?.lowercase() == "vertical"
        // GridLayout's own attributes arrive as gridColumnCount and gridRowCount (docs/morpho-layout.schema.json); the plain
        // names are the older spelling and still read.
        val columnCount = dp(a["gridColumnCount"] ?: a["columnCount"]).toInt()
        val rowCount = dp(a["gridRowCount"] ?: a["rowCount"]).toInt()
        val placed = GridSolver.place(items, columnCount, rowCount, vertical)
        // GridLayout's alignmentMode arrives as 0 (ALIGN_BOUNDS) or 1 (ALIGN_MARGINS); the framework default is ALIGN_MARGINS.
        val alignmentMode = when (a["gridAlignmentMode"]?.toString()?.trim()?.lowercase()) {
            "0", "alignbounds", "align_bounds" -> "alignBounds"
            else -> "alignMargins"
        }
        return NativeSpec.Grid(kids.mapIndexed { i, (_, spec) -> NativeSpec.GridCell(spec, placed[i].row, placed[i].column, placed[i].rowSpan, placed[i].columnSpan, weights[i].first, weights[i].second, gravities[i]) }, pad, layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(), animateLayoutChanges = animLayoutChanges(a), alignmentMode = alignmentMode)
    }

    private fun linearDividers(a: Map<String, Any?>): NativeSpec.LinearDividers? {
        val sides = a["showDividers"]?.toString()?.lowercase()?.split('|')?.map { it.trim() }?.filter { it in DIVIDER_VALUES }?.toSet().orEmpty()
        if (sides.isEmpty()) return null
        val argb = color(a["divider"])
        val drawable = (a["divider"] as? String)?.trim()?.takeIf { argb == null && (it.startsWith("@drawable/") || it.startsWith("@mipmap/")) }.orEmpty()
        if (argb == null && drawable.isEmpty()) return null
        return NativeSpec.LinearDividers(argb ?: 0, sides, dp(a["dividerPadding"]).coerceAtLeast(0f), drawable = drawable)
    }

    /** "start" or "end" when a DrawerLayout child is a drawer (layout_gravity start/left or end/right), else null. */
    private fun drawerSide(child: LayoutNode): String? {
        val g = normalizedParams(child)["gravity"]?.toString()?.lowercase().orEmpty()
        return when {
            "start" in g || "left" in g -> "start"
            "end" in g || "right" in g -> "end"
            else -> null
        }
    }

    private fun normalizedParams(child: LayoutNode): Map<String, Any?> =
        (child.layoutParams.orEmpty() + child.attributes.orEmpty()).entries.associate { (k, v) ->
            com.morpho.core.parser.LayoutKeys
                .normalize(k) to v
        }

    /** Rows of a TableLayout with each cell's column: `layout_column` jumps ahead, `layout_span` takes several columns. */
    private fun tableRows(
        node: LayoutNode,
        onUnsupported: (String) -> Unit,
    ): List<List<NativeSpec.TableCell>> =
        node.children.orEmpty().mapNotNull { row ->
            val cells = if (row.type == "TableRow") row.children.orEmpty() else listOf(row)
            var next = 0
            cells
                .mapNotNull { cell ->
                    val spec = map(cell, onUnsupported)
                    if (spec is NativeSpec.Unsupported && spec.type == "gone") return@mapNotNull null
                    val p = normalizedParams(cell)
                    val column = maxOf(next, dp(p["column"]).toInt())
                    val span = dp(p["span"]).toInt().coerceAtLeast(1)
                    next = column + span
                    NativeSpec.TableCell(spec, column, span)
                }.takeIf { it.isNotEmpty() }
        }

    private fun mapBase(
        node: LayoutNode,
        onUnsupported: (String) -> Unit,
    ): NativeSpec {
        val a = node.attributes.orEmpty()
        val pad = dp(a["padding"])
        val gravity = a["gravity"]?.toString()?.lowercase().orEmpty()

        fun flag(key: String, default: Boolean = false): Boolean =
            when (val v = a[key]) {
                is Boolean -> v
                is String -> v.trim().lowercase().let { if (it == "true") true else if (it == "false") false else default }
                else -> default
            }
        val enabled = flag("enabled", true)

        // FrameLayout.onMeasure measures a GONE child when measureAllChildren is set, so it still takes part in the frame's size.
        val measureAll = node.type == "FrameLayout" && flag("measureAllChildren", false)

        fun kids() =
            node.children
                .orEmpty()
                .map { c ->
                    if (measureAll && (c.attributes?.get("visibility") as? String)?.lowercase() == "gone") {
                        map(c.copy(attributes = c.attributes.orEmpty() + ("visibility" to "invisible")), onUnsupported)
                    } else {
                        map(c, onUnsupported)
                    }
                }
                .filterNot { it is NativeSpec.Unsupported && it.type == "gone" }
        return when (node.type) {
            "LinearLayout", "LinearLayoutCompat" ->
                if ((a["orientation"] as? String)?.lowercase() == "horizontal") {
                    NativeSpec.Row(kids(), pad, gravity, layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(), weightSum = dp(a["weightSum"]).coerceAtLeast(0f), dividers = linearDividers(a), baselineAligned = a["baselineAligned"]?.toString() != "false", measureWithLargestChild = a["measureWithLargestChild"]?.toString() == "true", animateLayoutChanges = animLayoutChanges(a))
                } else {
                    NativeSpec.Column(kids(), pad, gravity, layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(), weightSum = dp(a["weightSum"]).coerceAtLeast(0f), dividers = linearDividers(a), animateLayoutChanges = animLayoutChanges(a), measureWithLargestChild = a["measureWithLargestChild"]?.toString() == "true")
                }
            "ConstraintLayout", "MotionLayout", "RelativeLayout", "CircularRevealRelativeLayout", "TwoLineListItem", "DialerFilter" ->
                NativeSpec.ConstraintBox(
                    node.children.orEmpty().mapIndexedNotNull { i, child ->
                        val spec = map(child, onUnsupported)
                        if (spec is NativeSpec.Unsupported && spec.type == "gone") return@mapIndexedNotNull null
                        val raw = child.layoutParams.orEmpty() + child.attributes.orEmpty()
                        val normalized =
                            raw.entries.associate { (k, v) ->
                                com.morpho.core.parser.LayoutKeys
                                    .normalize(k) to v
                            }
                        val norm = if (node.type.endsWith("RelativeLayout")) relativeToConstraints(normalized) else normalized
                        NativeSpec.ConstraintChild(
                            id = child.id ?: "#$i",
                            spec = spec,
                            constraints = norm,
                            matchWidth =
                                (
                                    child.layoutParams?.get(
                                        "width",
                                    ) ?: child.attributes?.get("width")
                                )?.toString()?.trim()?.removeSuffix("dp") ==
                                    "0",
                            matchHeight =
                                (
                                    child.layoutParams?.get(
                                        "height",
                                    ) ?: child.attributes?.get("height")
                                )?.toString()?.trim()?.removeSuffix("dp") ==
                                    "0",
                            kind = child.type,
                        )
                    },
                    pad,
                    animateLayoutChanges = animLayoutChanges(a),
                )
            "DrawerLayout" ->
                if (node.children.orEmpty().none { drawerSide(it) != null }) {
                    NativeSpec.Box(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a))
                } else {
                    val pairs = node.children.orEmpty().map { it to map(it, onUnsupported) }.filterNot { (_, sp) -> sp is NativeSpec.Unsupported && sp.type == "gone" }
                    NativeSpec.Drawer(
                        content = pairs.filter { drawerSide(it.first) == null }.map { it.second },
                        panes = pairs.mapNotNull { (n, sp) -> drawerSide(n)?.let { side -> NativeSpec.DrawerPane(sp, side == "end", dp(normalizedParams(n)["width"])) } },
                        scrimArgb = color(a["scrimColor"]),
                        lockMode = a["drawerLockMode"]?.toString()?.trim()?.lowercase()?.takeIf { it in setOf("unlocked", "locked_closed", "locked_open") } ?: "unlocked",
                        elevationDp = dp(a["drawerElevation"]).coerceAtLeast(0f),
                        paddingDp = pad,
                    )
                }
            // DrawerLayout without a drawer child stacks its content like a FrameLayout; the drawer is not drawn, but
            // the screen inside it still renders instead of disappearing.
            "SwipeRefreshLayout" ->
                NativeSpec.Refresh(
                    kids(),
                    refreshing = a["refreshing"]?.toString()?.trim()?.lowercase() == "true",
                    triggerDp = a["distanceToTrigger"]?.let { dp(it) } ?: -1f,
                    action = node.interaction?.get("onRefresh")?.action,
                    paddingDp = pad,
                    colorScheme =
                        when (val cs = a["colorScheme"]) {
                            is Collection<*> -> cs.mapNotNull { it?.toString()?.trim()?.takeIf { c -> c.isNotEmpty() } }
                            null -> emptyList()
                            else -> cs.toString().split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        },
                    progressBackground = a["progressBackgroundColor"]?.toString()?.trim().orEmpty(),
                )
            "FrameLayout", "CardView", "MaterialCardView", "CoordinatorLayout",
            "ViewGroup", "FitWindowsFrameLayout", "ContentFrameLayout", "ActionBarOverlayLayout", "ActionBarContainer",
            "CircularRevealFrameLayout", "CircularRevealCardView", "CircularRevealCoordinatorLayout", "MaskableFrameLayout",
            "ListItemCardView", "TabHost", "FragmentContainerView", "GestureOverlayView",
            ->
                NativeSpec.Box(kids(), pad, gravity, coordinator = node.type.endsWith("CoordinatorLayout"), statusBarBackgroundArgb = if (node.type.endsWith("CoordinatorLayout")) color(a["statusBarBackground"]) else null, layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(), animateLayoutChanges = animLayoutChanges(a))
            // Vertical stacks unless the node says horizontal.
            "FitWindowsLinearLayout", "ButtonBarLayout", "OverflowLinearLayout", "CircularRevealLinearLayout", "AlertDialogLayout", "AppBarLayout" -> {
                // AppBarLayout statusBarForeground (a colour in Material): a band over the bar's status-bar area.
                val statusForeground = if (node.type == "AppBarLayout") color(a["statusBarForeground"]) else null
                val stack: NativeSpec =
                    if ((a["orientation"] as? String)?.lowercase() == "horizontal") {
                        NativeSpec.Row(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a), statusBarForegroundArgb = statusForeground)
                    } else {
                        NativeSpec.Column(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a), statusBarForegroundArgb = statusForeground)
                    }
                // SearchBar.setOrClearDefaultScrollFlags: a SearchBar that is a direct AppBarLayout child gets
                // scroll|enterAlways|snap|snapMargins when no scroll flags were set (Morpho has no per-child scroll
                // flags, so none ever are), unless defaultScrollFlagsEnabled is false. kids() maps children 1:1.
                if (node.type != "AppBarLayout") {
                    stack
                } else {
                    val children =
                        when (stack) {
                            is NativeSpec.Row -> stack.children
                            is NativeSpec.Column -> stack.children
                            else -> emptyList()
                        }
                    val scrolled =
                        children.zip(node.children.orEmpty()).map { (spec, c) ->
                            val searchBar = c.type == "SearchBar" && (c.attributes?.get("defaultScrollFlagsEnabled")?.let { flag(it) } ?: true)
                            when {
                                !searchBar -> spec
                                spec is NativeSpec.TextField -> spec.copy(scrollOut = true)
                                spec is NativeSpec.Styled && spec.child is NativeSpec.TextField -> spec.copy(child = spec.child.copy(scrollOut = true))
                                else -> spec
                            }
                        }
                    when (stack) {
                        is NativeSpec.Row -> stack.copy(children = scrolled)
                        is NativeSpec.Column -> stack.copy(children = scrolled)
                        else -> stack
                    }
                }
            }
            // A table lays out its columns together; a grid is a column of its children (Compose's Column cannot
            // equalize columns for a grid, which has no `layout_span` handling here).
            "TableLayout" -> NativeSpec.Table(tableRows(node, onUnsupported), pad, a["stretchColumns"]?.toString().orEmpty(), a["shrinkColumns"]?.toString().orEmpty(), layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(), animateLayoutChanges = animLayoutChanges(a))
            "GridLayout" -> gridSpec(node, onUnsupported, pad)
            "TableRow" -> NativeSpec.Row(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a))
            // A ViewStub is gone until it is made visible, which inflates its layout in its place.
            "ViewStub" ->
                (a["stubLayout"] ?: a["layout"])?.toString()?.takeIf { it.isNotBlank() && a["visibility"] != null }?.let { NativeSpec.Inflated(it, pad) } ?: NativeSpec.Unsupported("gone")
            "AbsoluteLayout" ->
                NativeSpec.Absolute(
                    node.children.orEmpty().mapNotNull { child ->
                        val spec = map(child, onUnsupported)
                        if (spec is NativeSpec.Unsupported && spec.type == "gone") return@mapNotNull null
                        val p = normalizedParams(child)
                        NativeSpec.AbsoluteChild(spec, dp(p["x"]), dp(p["y"]))
                    },
                    pad,
                    layoutAnimationRef = ref(a["layoutAnimation"]).orEmpty(),
                    animateLayoutChanges = animLayoutChanges(a),
                )
            // A flipper shows one child at a time: the one `displayedChild` names, with a fade or slide when it
            // has an in/out animation, and a timer when a ViewFlipper has `autoStart`.
            "ViewFlipper", "ViewAnimator", "AdapterViewFlipper", "ViewSwitcher", "ImageSwitcher", "TextSwitcher" -> {
                val animRef = (a["inAnimation"] ?: a["outAnimation"])?.toString()?.lowercase()
                val animation = if (animRef == null) "" else if ("slide" in animRef) "slide" else "fade"
                val auto = flag("autoStart") && node.type != "ViewSwitcher" && node.type != "ImageSwitcher" && node.type != "TextSwitcher"
                val interval = dp(a["flipInterval"]).toLong().takeIf { it > 0 } ?: 3000L
                NativeSpec.Flipper(kids(), dp(a["displayedChild"]).toInt(), animation, if (auto) interval else 0L, pad, gravity)
            }
            "FlexboxLayout" -> {
                // Flexbox defaults to a row, unlike LinearLayout: read flexDirection first, then orientation.
                val dir = (a["flexDirection"] ?: a["orientation"])?.toString()?.trim()?.lowercase() ?: "row"
                val kids0 =
                    node.children.orEmpty()
                        .map { map(it, onUnsupported) to normalizedParams(it) }
                        .filterNot { it.first is NativeSpec.Unsupported && (it.first as NativeSpec.Unsupported).type == "gone" }
                NativeSpec.Flex(
                    children = kids0.map { it.first },
                    direction = if (dir == "vertical") "column" else dir,
                    wrap = a["flexWrap"]?.toString()?.trim()?.lowercase() ?: "nowrap",
                    justify = a["justifyContent"]?.toString()?.trim()?.lowercase() ?: "flex_start",
                    alignItems = a["alignItems"]?.toString()?.trim()?.lowercase() ?: "stretch",
                    alignContent = a["alignContent"]?.toString()?.trim()?.lowercase() ?: "stretch",
                    grows = kids0.map { dp(it.second["flexgrow"]) },
                    shrinks = kids0.map { if (it.second["flexshrink"] == null) -1f else dp(it.second["flexshrink"]).coerceAtLeast(0f) },
                    basisPercents = kids0.map { dp(it.second["flexbasispercent"]).let { b -> if (b > 0f) b else -1f } },
                    orders = kids0.map { dp(it.second["order"]).toInt() },
                    alignSelfs = kids0.map { it.second["alignself"]?.toString()?.trim()?.lowercase().orEmpty() },
                    paddingDp = pad,
                    animateLayoutChanges = animLayoutChanges(a),
                )
            }
            // A button group lays its buttons out like the toggle group; split buttons are two buttons side by side.
            "MaterialButtonGroup", "SplitButtonLayout", "SplitButton", "MaterialSplitButton" -> {
                // `overflowMode`: 0 none, 1 menu, 2 wrap. WRAP only exists for a horizontal group - the vendor throws on a
                // vertical one - and flows the buttons that do not fit onto the next row, so it becomes a wrapping row.
                val overflow = when (a["overflowMode"]?.toString()?.trim()?.lowercase()) {
                    "1", "menu" -> "menu"
                    "2", "wrap" -> "wrap"
                    else -> "none"
                }
                val vertical = (a["orientation"] as? String)?.trim()?.lowercase() == "vertical"
                val justify = when {
                    "center" in gravity -> "center"
                    "end" in gravity || "right" in gravity -> "flex_end"
                    else -> "flex_start"
                }
                when {
                    overflow == "wrap" && !vertical ->
                        NativeSpec.Flex(kids(), direction = "row", wrap = "wrap", justify = justify, alignItems = "flex_start", paddingDp = pad, animateLayoutChanges = animLayoutChanges(a))
                    vertical -> NativeSpec.Column(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a))
                    // MENU keeps one row and hides the buttons that do not fit behind an overflow button.
                    else -> NativeSpec.Row(kids(), pad, gravity, animateLayoutChanges = animLayoutChanges(a), overflowMode = if (overflow == "menu") "menu" else "")
                }
            }
            // Sheets keep their content in the flow instead of dropping it; the sheet behaviour (drag, dim) is not drawn.
            "BottomSheet", "SideSheet", "StandardBottomSheet", "ModalBottomSheet", "BottomSheetDialog", "SideSheetDialog" ->
                NativeSpec.Sheet(
                    edge = if (node.type.startsWith("SideSheet")) NativeSpec.SheetEdge.SIDE else NativeSpec.SheetEdge.BOTTOM,
                    children = kids(),
                    state = a["sheetState"]?.toString()?.trim()?.lowercase()?.takeIf { it in listOf("expanded", "collapsed", "hidden") } ?: "expanded",
                    peekDp = dp(a["peekHeight"]).takeIf { it > 0f } ?: 56f,
                    draggable = a["draggable"]?.toString() != "false",
                    hideable = a["hideable"]?.toString()?.trim()?.let { it == "true" },
                    hideFriction = a["hideFriction"]?.toString()?.toFloatOrNull() ?: 0.1f,
                    modal = a["modal"]?.toString() == "true" || node.type in listOf("ModalBottomSheet", "BottomSheetDialog", "SideSheetDialog"),
                    action = node.interaction?.get("onStateChanged")?.action,
                    paddingDp = pad,
                )
            "Snackbar" ->
                NativeSpec.Snack(
                    text = a["text"]?.toString().orEmpty(),
                    animated = flag(a["animated"]),
                    actionText = a["actionText"]?.toString()?.takeIf { it.isNotEmpty() },
                    action = node.interaction?.get("onActionClick")?.action ?: node.interaction?.get("onClick")?.action,
                    paddingDp = pad,
                )
            "VideoView" ->
                NativeSpec.Media(
                    kind = NativeSpec.MediaKind.VIDEO,
                    uri = a["videoUri"]?.toString(),
                    loop = a["loop"] == true || a["loop"] == "true",
                    autoplay = a["autoplay"] == true || a["autoplay"] == "true",
                    controller = a["mediaController"] == true || a["mediaController"] == "true",
                    paddingDp = pad,
                )
            "SurfaceView", "GLSurfaceView" -> NativeSpec.Media(NativeSpec.MediaKind.SURFACE, paddingDp = pad)
            "TextureView", "MorphoTextureView" -> NativeSpec.Media(NativeSpec.MediaKind.TEXTURE, paddingDp = pad)
            "MaterialButtonToggleGroup" -> {
                val vertical = (a["orientation"] as? String)?.trim()?.lowercase() == "vertical"
                val single = flag("singleSelection")
                val required = flag("selectionRequired")
                val children = node.children.orEmpty()
                val firstId = a["checkedButton"]?.toString()?.trim()?.removePrefix("@+id/")?.removePrefix("@id/").orEmpty()
                val checked =
                    children.indices.filter { i ->
                        val c = children[i]
                        c.attributes?.get("checked").let { it == true || it == "true" } || (firstId.isNotEmpty() && c.attributes?.get("id")?.toString()?.trim()?.removePrefix("@+id/")?.removePrefix("@id/") == firstId)
                    }.let { if (single) it.take(1) else it }.toSet()
                val groupSpec = NativeSpec.ToggleGroup(kids(), vertical, single, required, checked, dp(a["spacing"]).coerceAtLeast(0f), node.interaction?.get("onCheckedChanged")?.action, pad, gravity)
                // Plain group: a row or column of the buttons, as before, unless any group attribute changes how they behave.
                if (!single && !required && checked.isEmpty() && groupSpec.spacingDp == 0f && groupSpec.action == null) {
                    if (vertical) NativeSpec.Column(groupSpec.buttons, pad, gravity) else NativeSpec.Row(groupSpec.buttons, pad, gravity)
                } else {
                    groupSpec
                }
            }
            "ScrollView", "NestedScrollView" -> NativeSpec.Scroll(NativeSpec.Column(kids()), pad, scrollbars(a), fillViewport = a["fillViewport"]?.toString() == "true", clipToPadding = a["clipToPadding"]?.toString() != "false", scrollAction = node.interaction?.get("onScrollChanged")?.action, nestedScrollingEnabled = a["nestedScrollingEnabled"]?.let { flag(it) } ?: true)
            "TextView", "AppCompatTextView", "MaterialTextView" ->
                NativeSpec.Text(
                    text = a["text"]?.toString().orEmpty(),
                    textAppearance = a["textAppearance"]?.toString().orEmpty(),
                    sizeSp = dp(a["textSize"]).takeIf { it > 0f },
                    colorArgb = color(a["textColor"]),
                    paddingDp = pad,
                    bold = a["textStyle"]?.toString()?.contains("bold") == true,
                    italic = a["textStyle"]?.toString()?.contains("italic") == true,
                    maxLines = dp(a["maxLines"]).toInt().takeIf { it > 0 } ?: dp(a["lines"]).toInt(),
                    minLines = dp(a["minLines"]).toInt().takeIf { it > 0 } ?: dp(a["lines"]).toInt(),
                    gravity = gravity,
                    allCaps = flag("textAllCaps"),
                    letterSpacing = dp(a["letterSpacing"]),
                    ellipsize = a["ellipsize"]?.toString()?.trim()?.lowercase() in ELLIPSIZE_VALUES,
                    fontFamily = a["fontFamily"]?.toString()?.trim().orEmpty(),
                    lineSpacingExtraSp = dp(a["lineSpacingExtra"]),
                    lineSpacingMultiplier = (a["lineSpacingMultiplier"] as? Number)?.toFloat() ?: a["lineSpacingMultiplier"]?.toString()?.toFloatOrNull() ?: 0f,
                    lineHeightSp = dp(a["lineHeight"]),
                    minEms = dp(a["minEms"]).toInt().coerceAtLeast(0),
                    maxEms = dp(a["maxEms"]).toInt().coerceAtLeast(0),
                    autoSize = a["autoSizeTextType"]?.toString()?.trim()?.lowercase() == "uniform",
                    autoSizeMinSp = dp(a["autoSizeMinTextSize"]),
                    autoSizeMaxSp = dp(a["autoSizeMaxTextSize"]),
                    autoSizeStepSp = dp(a["autoSizeStepGranularity"]),
                    justify = a["justificationMode"]?.toString()?.trim()?.lowercase() == "inter_word",
                    selectable = flag("textIsSelectable"),
                    textScaleX = num(a["textScaleX"], 1f),
                    firstBaselineToTopHeightDp = dp(a["firstBaselineToTopHeight"]),
                    lastBaselineToBottomHeightDp = dp(a["lastBaselineToBottomHeight"]),
                    shadowArgb = color(a["shadowColor"]),
                    shadowDx = dp(a["shadowDx"]),
                    shadowDy = dp(a["shadowDy"]),
                    shadowRadius = dp(a["shadowRadius"]),
                    textAlignment = a["textAlignment"]?.toString()?.trim()?.lowercase().orEmpty(),
                    textDirection = a["textDirection"]?.toString()?.trim()?.lowercase().orEmpty(),
                    textLocale = a["textLocale"]?.toString()?.trim().orEmpty(),
                    drawableStart = drawableName(a["drawableStart"] ?: a["drawableLeft"]),
                    drawableEnd = drawableName(a["drawableEnd"] ?: a["drawableRight"]),
                    drawableTop = drawableName(a["drawableTop"]),
                    drawableBottom = drawableName(a["drawableBottom"]),
                    drawablePaddingDp = dp(a["drawablePadding"]),
                    drawableTintArgb = color(a["drawableTint"]),
                    drawableTintRef = ref(a["drawableTint"]),
                    drawableTintMode = a["drawableTintMode"]?.toString(),
                    autoLink = a["autoLink"]?.toString()?.trim()?.lowercase().orEmpty(),
                )
            // A clock is a text view whose value Android updates itself; the static form shows its format.
            "Chronometer", "TextClock" ->
                NativeSpec.Text(
                    text = a["text"]?.toString() ?: a["format"]?.toString().orEmpty(),
                    sizeSp = dp(a["textSize"]).takeIf { it > 0f },
                    colorArgb = color(a["textColor"]),
                    paddingDp = pad,
                    gravity = gravity,
                )
            "Button", "MaterialButton", "AppCompatButton" ->
                NativeSpec.Button(
                    text = a["text"]?.toString().orEmpty(),
                    action = node.interaction?.get("onClick")?.action,
                    enabled = enabled,
                    paddingDp = pad,
                    containerArgb = color(a["backgroundTint"] ?: a["backgroundTintList"]),
                    textArgb = color(a["textColor"]),
                    containerRef = ref(a["backgroundTint"] ?: a["backgroundTintList"]),
                    textRef = ref(a["textColor"]),
                    icon = drawableName(a["icon"]),
                    iconTint = ((a["iconTint"] ?: a["iconTintList"]) as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null },
                    iconTintMode = (a["iconTintMode"] ?: a["buttonIconTintMode"])?.toString()?.trim()?.lowercase().orEmpty(),
                    iconGravity = a["iconGravity"]?.toString()?.trim().orEmpty().ifEmpty { "start" },
                    secondaryIcon = drawableName(a["secondaryIcon"]),
                    secondaryIconGravity = a["secondaryIconGravity"]?.toString()?.trim().orEmpty().ifEmpty { "end" },
                    secondaryIconTint = (a["secondaryIconTint"] as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null },
                    secondaryIconTintMode = a["secondaryIconTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    iconPaddingDp = dp(a["iconPadding"]),
                    insetLeftDp = if (a["insetLeft"] == null) -1f else dp(a["insetLeft"]),
                    insetTopDp = if (a["insetTop"] == null) -1f else dp(a["insetTop"]),
                    insetRightDp = if (a["insetRight"] == null) -1f else dp(a["insetRight"]),
                    insetBottomDp = if (a["insetBottom"] == null) -1f else dp(a["insetBottom"]),
                    iconSizeDp = dp(a["iconSize"]),
                    opticalCenter = flag(a["opticalCenterEnabled"]),
                )
            "EditText", "TextInputEditText", "AppCompatEditText", "AutoCompleteTextView", "MultiAutoCompleteTextView", "MaterialAutoCompleteTextView", "AppCompatAutoCompleteTextView", "AppCompatMultiAutoCompleteTextView" ->
                NativeSpec.TextField(
                    text = a["text"]?.toString().orEmpty(),
                    hint = a["hint"]?.toString(),
                    action = node.interaction?.get("onTextChanged")?.action,
                    editorAction = node.interaction?.get("onEditorAction")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    password = a["inputType"]?.toString()?.lowercase()?.contains("password") == true,
                    // One line is one line either way on Android: maxLines="1" means the same as singleLine.
                    singleLine = flag("singleLine") || dp(a["maxLines"]).toInt() == 1,
                    maxLines = dp(a["maxLines"]).toInt(),
                    keyboard = keyboardKind(a["inputType"]),
                    imeAction = imeActionKind(a["imeOptions"]),
                    readOnly = a["editable"]?.toString()?.trim()?.lowercase() == "false",
                    maxLength = dp(a["maxLength"]).toInt().coerceAtLeast(0),
                    suggestions =
                        if (node.type.contains("AutoComplete")) {
                            (a["simpleItems"] ?: a["entries"])?.toString()?.takeIf { !it.startsWith("@") }?.split(',', '\n')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                        } else {
                            emptyList()
                        },
                    autoComplete = node.type.contains("AutoComplete"),
                    suggestionsId = node.id.orEmpty(),
                    completionThreshold = if (a["completionThreshold"] == null) 2 else dp(a["completionThreshold"]).toInt().coerceAtLeast(1),
                    completionHint = if (node.type.contains("AutoComplete")) a["completionHint"]?.toString().orEmpty() else "",
                    dropDownHorizontalOffsetDp = dp(a["dropDownHorizontalOffset"]),
                    dropDownVerticalOffsetDp = dp(a["dropDownVerticalOffset"]),
                    multiToken = node.type.contains("MultiAutoComplete"),
                    textArgb = color(a["textColor"]),
                    hintArgb = color(a["textColorHint"]),
                    tints = cursorTints(a) + tints(a, "simpleItemSelectedColor" to "simpleItemSelected"),
                )
            "CheckBox", "AppCompatCheckBox", "MaterialCheckBox", "CheckedTextView", "AppCompatCheckedTextView" ->
                NativeSpec.CheckBox(
                    text = a["text"]?.toString().orEmpty(),
                    checked = a["checked"] == true || a["checked"] == "true" || a["checkedState"]?.toString()?.trim()?.lowercase() in setOf("1", "checked"),
                    indeterminate = a["checkedState"]?.toString()?.trim()?.lowercase() in setOf("2", "indeterminate"),
                    toggleOnClick = a["toggleCheckedStateOnClick"]?.let { flag(it) } ?: true,
                    action = node.interaction?.get("onCheckedChanged")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    tints = tints(a, "buttonTint" to "checked", "checkMarkTint" to "checkMark", "buttonIconTint" to "buttonIcon") + if (flag(a["useMaterialThemeColors"])) CONTROL_THEME_TINTS else emptyMap(),
                    checkedText = node.type == "CheckedTextView" || node.type == "AppCompatCheckedTextView",
                    checkMark = ref(a["checkMark"]).orEmpty(),
                    checkMarkTintMode = a["checkMarkTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    buttonIcon = ref(a["buttonIcon"]).orEmpty(),
                    errorShown = flag(a["errorShown"]),
                    errorLabel = a["errorAccessibilityLabel"]?.toString().orEmpty(),
                    buttonTintMode = a["buttonTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    useMaterialThemeColors = flag(a["useMaterialThemeColors"]),
                )
            "Switch", "SwitchCompat", "MaterialSwitch", "SwitchMaterial", "ToggleButton", "AppCompatToggleButton" ->
                NativeSpec.Switch(
                    text = a["text"]?.toString().orEmpty(),
                    checked = a["checked"] == true || a["checked"] == "true",
                    action = node.interaction?.get("onCheckedChanged")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    tints = tints(a, "thumbTint" to "thumb", "thumbColor" to "thumb", "trackTint" to "track", "trackColor" to "track", "thumbIconTint" to "thumbIcon", "thumbStrokeColor" to "stroke", "trackDecorationTint" to "trackDecoration"),
                    thumbIcon = a["thumbIcon"]?.toString().orEmpty(),
                    thumbIconSizeDp = dp(a["thumbIconSize"]),
                    thumbStrokeWidthDp = dp(a["thumbStrokeWidth"]),
                    trackDecoration = ref(a["trackDecoration"]).orEmpty(),
                    trackDecorationTintMode = a["trackDecorationTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    switchPaddingDp = dp(a["switchPadding"]),
                    textOn = a["textOn"]?.toString().orEmpty(),
                    textOff = a["textOff"]?.toString().orEmpty(),
                    showText = a["showText"] == true || a["showText"] == "true",
                    switchTextOn = a["switchTextOn"]?.toString().orEmpty(),
                    switchTextOff = a["switchTextOff"]?.toString().orEmpty(),
                    switchMinWidthDp = dp(a["switchMinWidth"]),
                    thumbTextPaddingDp = dp(a["thumbTextPadding"]),
                    splitTrack = a["splitTrack"] == true || a["splitTrack"] == "true",
                    switchTextAppearance = a["switchTextAppearance"]?.toString().orEmpty(),
                    solidTintModes = listOf("thumb" to "thumbTintMode", "track" to "trackTintMode").mapNotNull { (slot, key) -> a[key]?.toString()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { slot to it } }.toMap(),
                    thumbIconTintMode = a["thumbIconTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                )
            "SeekBar", "AppCompatSeekBar", "Slider" -> {
                val from = dp(a["valueFrom"])
                val to = dp(a["valueTo"]).takeIf { it > 0f } ?: dp(a["max"]).takeIf { it > 0f } ?: 100f
                NativeSpec.Slider(
                    // A centered slider with no written value starts at the midpoint, like Material's setCentered.
                    value = dp(a["progress"]).takeIf { it > 0f } ?: if (a["value"] != null) dp(a["value"]) else if (flag(a["centered"])) (from + if (to > from) to else from + 100f) / 2f else dp(a["value"]),
                    valueFrom = from,
                    // An empty or backwards range would crash the Compose slider; keep a usable one.
                    valueTo = if (to > from) to else from + 100f,
                    action = node.interaction?.get("onProgressChanged")?.action,
                    paddingDp = pad,
                    stepSize = dp(a["stepSize"]).coerceAtLeast(0f),
                    tints = sliderTints(a) + tints(a, "tickMarkTint" to "tickMark"),
                    look = sliderLook(a).let { if (a["tickMark"] != null) it.copy(tickVisible = false) else it },
                    tickMark = ref(a["tickMark"]).orEmpty(),
                    tickMarkTintMode = a["tickMarkTintMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    trackIconActiveStart = ref(a["trackIconActiveStart"]).orEmpty(),
                    trackIconActiveEnd = ref(a["trackIconActiveEnd"]).orEmpty(),
                    trackIconInactiveStart = ref(a["trackIconInactiveStart"]).orEmpty(),
                    trackIconInactiveEnd = ref(a["trackIconInactiveEnd"]).orEmpty(),
                    labelBehavior =
                        if (node.type != "Slider") {
                            "gone"
                        } else {
                            when (a["labelBehavior"]?.toString()?.trim()?.lowercase()) {
                                "1", "withinbounds" -> "withinBounds"
                                "2", "gone" -> "gone"
                                "3", "visible" -> "visible"
                                else -> "floating"
                            }
                        },
                )
            }
            "RangeSlider" -> {
                val from = dp(a["valueFrom"])
                val to = dp(a["valueTo"]).takeIf { it > from } ?: (from + 100f)
                // `values` is a list or a "a,b" string; a missing or short list falls back to the whole range.
                val vals =
                    when (val raw = a["values"]) {
                        is List<*> -> raw.mapNotNull { (it as? Number)?.toFloat() ?: it?.toString()?.trim()?.toFloatOrNull() }
                        null -> emptyList()
                        else -> raw.toString().split(',').mapNotNull { it.trim().toFloatOrNull() }
                    }
                val lo = (vals.getOrNull(0) ?: from).coerceIn(from, to)
                val hi = (vals.getOrNull(1) ?: to).coerceIn(lo, to)
                NativeSpec.RangeSlider(
                    start = lo,
                    end = hi,
                    valueFrom = from,
                    valueTo = to,
                    action = node.interaction?.get("onValuesChanged")?.action ?: node.interaction?.get("onProgressChanged")?.action,
                    paddingDp = pad,
                    stepSize = dp(a["stepSize"]).coerceAtLeast(0f),
                    tints = sliderTints(a),
                    look = sliderLook(a),
                )
            }
            "DatePicker", "CalendarView", "TimePicker", "NumberPicker" -> {
                val kind =
                    when (node.type) {
                        "TimePicker" -> NativeSpec.PickerKind.TIME
                        "NumberPicker" -> NativeSpec.PickerKind.NUMBER
                        else -> NativeSpec.PickerKind.DATE
                    }
                val min = dp(a["minValue"]).toInt()
                val max = dp(a["maxValue"]).toInt().takeIf { it > min } ?: (min + 100)
                NativeSpec.Picker(
                    kind = kind,
                    dateMillis = pickerMillis(a["date"]),
                    minDateMillis = pickerMillis(a["minDate"]),
                    maxDateMillis = pickerMillis(a["maxDate"]),
                    hour = dp(a["hour"]).toInt().coerceIn(0, 23),
                    minute = dp(a["minute"]).toInt().coerceIn(0, 59),
                    firstDayOfWeek = dp(a["firstDayOfWeek"]).toInt().takeIf { it in 1..7 } ?: 0,
                    is24Hour = a["is24HourView"]?.toString() != "false",
                    value = dp(a["value"]).toInt().coerceIn(min, max),
                    min = min,
                    max = max,
                    action =
                        listOf("onDateChanged", "onSelectedDayChange", "onTimeChanged", "onValueChange", "onValueChanged")
                            .firstNotNullOfOrNull { node.interaction?.get(it)?.action },
                    paddingDp = pad,
                )
            }
            "NavigationRailView", "BottomNavigationView", "NavigationView" ->
                NativeSpec.Rail(
                    kind = when (node.type) { "BottomNavigationView" -> "bottom"; "NavigationView" -> "drawer"; else -> "rail" },
                    labelMode = a["labelVisibilityMode"]?.toString()?.trim()?.lowercase().orEmpty().ifEmpty { "auto" },
                    selected = dp(a["selectedItem"]).toInt().coerceAtLeast(0),
                    menu = a["menu"]?.toString(),
                    items = a["menuItems"]?.toString()?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
                    action = node.interaction?.get("onItemSelected")?.action ?: node.interaction?.get("onMenuItemClick")?.action,
                    paddingDp = pad,
                    tints = tints(a, "itemTextColor" to "text", "itemIconTint" to "icon", "itemRippleColor" to "ripple", "itemBackground" to "background"),
                    appearances =
                        // Items laid out icon-beside-label (itemIconGravity start, or the expanded rail) read horizontalItemTextAppearanceActive/Inactive first.
                        (a["itemIconGravity"]?.toString()?.trim()?.lowercase() == "start" || (node.type == "NavigationRailView" && a["expanded"]?.toString() == "true")).let { horizontal ->
                            mapOf(
                                "text" to listOf("itemTextAppearance"),
                                "active" to (if (horizontal) listOf("horizontalItemTextAppearanceActive") else emptyList()) + "itemTextAppearanceActive",
                                "inactive" to (if (horizontal) listOf("horizontalItemTextAppearanceInactive") else emptyList()) + "itemTextAppearanceInactive",
                            ).mapNotNull { (role, attrs) -> attrs.firstNotNullOfOrNull { attr -> a[attr]?.toString()?.takeIf { it.isNotBlank() } }?.let { role to it } }.toMap()
                        },
                    itemIconSizeDp = dp(a["itemIconSize"]),
                    // NavigationRailView picks collapsedItemMinHeight or expandedItemMinHeight by state, each falling back to itemMinHeight (vendor constructor).
                    itemMinHeightDp =
                        if (node.type == "NavigationRailView") {
                            val key = if (a["expanded"]?.toString() == "true") "expandedItemMinHeight" else "collapsedItemMinHeight"
                            if (a[key] != null) dp(a[key]) else dp(a["itemMinHeight"])
                        } else {
                            dp(a["itemMinHeight"])
                        },
                    expandedRail = node.type == "NavigationRailView" && a["expanded"]?.toString() == "true",
                    submenuDividers = a["submenuDividersEnabled"]?.toString() == "true",
                    expandedMinWidthDp = if (a["expandedMinWidth"] == null) -1f else dp(a["expandedMinWidth"]),
                    expandedMaxWidthDp = if (a["expandedMaxWidth"] == null) -1f else dp(a["expandedMaxWidth"]),
                    headerLayout = a["headerLayout"]?.toString().orEmpty(),
                    indicatorStyle = a["itemActiveIndicatorStyle"]?.toString().orEmpty(),
                    itemPaddingDp = insets4(a, "itemHorizontalPadding", "itemPaddingTop", "itemHorizontalPadding", "itemPaddingBottom", null, null).let {
                        val v = if (a["itemVerticalPadding"] == null) -1f else dp(a["itemVerticalPadding"])
                        it.copy(top = if (it.top >= 0f) it.top else v, bottom = if (it.bottom >= 0f) it.bottom else v)
                    },
                    itemShape = a["itemShapeAppearance"]?.toString().orEmpty(),
                    itemMaxLines = (dp(a["itemMaxLines"]).toInt().takeIf { it > 0 } ?: dp(a["labelMaxLines"]).toInt().takeIf { it > 0 } ?: 1),
                    subheaderInsetStartDp = if (a["subheaderInsetStart"] == null) -1f else dp(a["subheaderInsetStart"]),
                    subheaderInsetEndDp = if (a["subheaderInsetEnd"] == null) -1f else dp(a["subheaderInsetEnd"]),
                    dividerInsetStartDp = if (a["dividerInsetStart"] == null) -1f else dp(a["dividerInsetStart"]),
                    dividerInsetEndDp = if (a["dividerInsetEnd"] == null) -1f else dp(a["dividerInsetEnd"]),
                    itemSpacingDp = dp(a["itemSpacing"]),
                    itemIconGravity = a["itemIconGravity"]?.toString()?.trim()?.lowercase().orEmpty().ifEmpty { "top" },
                    itemIconPaddingDp = dp(a["itemIconPadding"]),
                    labelFontScaling = !a.containsKey("labelFontScalingEnabled") || flag(a["labelFontScalingEnabled"]),
                    iconLabelSpacingDp = a["iconLabelHorizontalSpacing"]?.let { dp(it) } ?: -1f,
                    menuGravity = (a["menuGravity"] ?: a["itemGravity"])?.toString()?.trim()?.lowercase().orEmpty().ifEmpty { "top" },
                    boldActive = a["itemTextAppearanceActiveBoldEnabled"]?.toString()?.lowercase() != "false",
                    topInsetScrimEnabled = a["topInsetScrimEnabled"]?.toString()?.lowercase() != "false",
                    bottomInsetScrimEnabled = a["bottomInsetScrimEnabled"]?.toString()?.lowercase() != "false",
                    activeIndicatorLabelPaddingDp = a["activeIndicatorLabelPadding"]?.let { dp(it) } ?: -1f,
                    startInsetScrimEnabled = a["startInsetScrimEnabled"]?.toString()?.lowercase() != "false",
                    endInsetScrimEnabled = a["endInsetScrimEnabled"]?.toString()?.lowercase() != "false",
                    insetScrimColorArgb = color(a["insetForeground"]),
                )
            "ProgressBar", "LinearProgressIndicator", "CircularProgressIndicator" -> {
                val max = dp(a["max"]).takeIf { it > 0f } ?: dp(a["progressMax"]).takeIf { it > 0f } ?: 100f
                NativeSpec.Progress(
                    fraction = (dp(a["progress"]) / max).coerceIn(0f, 1f),
                    indeterminate = a["indeterminate"] == true || a["indeterminate"] == "true",
                    showDelayMs = dp(a["showDelay"]).toInt().coerceAtLeast(0),
                    minHideDelayMs = dp(a["minHideDelay"]).toInt().coerceAtLeast(0),
                    gone = (a["visibility"] as? String)?.lowercase() == "gone",
                    indicatorSizeDp = dp(a["indicatorSize"]).coerceAtLeast(0f),
                    reverse = a["indicatorDirection"]?.toString()?.trim()?.lowercase() in setOf("right_to_left", "counterclockwise", "2", "3"),
                    trackInnerCornerRadiusDp = if (a["trackInnerCornerRadius"] == null) -1f else dp(a["trackInnerCornerRadius"]),
                    indicatorInsetDp = if (a["indicatorInset"] == null) -1f else dp(a["indicatorInset"]).coerceAtLeast(0f),
                    showAnimationBehavior = a["showAnimationBehavior"]?.toString()?.trim()?.lowercase() ?: "",
                    hideAnimationBehavior = a["hideAnimationBehavior"]?.toString()?.trim()?.lowercase() ?: "",
                    secondaryFraction = if (a["secondaryProgress"] == null) -1f else (dp(a["secondaryProgress"]) / max).coerceIn(0f, 1f),
                    tints = tints(a, "indicatorColor" to "indicator", "progressTint" to "indicator", "indeterminateTint" to "indicator", "trackColor" to "track", "progressBackgroundColor" to "track", "secondaryProgressTint" to "secondary"),
                )
            }
            "RadioButton", "AppCompatRadioButton", "MaterialRadioButton" ->
                NativeSpec.RadioButton(
                    text = a["text"]?.toString().orEmpty(),
                    checked = a["checked"] == true || a["checked"] == "true",
                    action = node.interaction?.get("onCheckedChanged")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    useMaterialThemeColors = flag(a["useMaterialThemeColors"]),
                    tints = tints(a, "buttonTint" to "checked") + if (flag(a["useMaterialThemeColors"])) CONTROL_THEME_TINTS else emptyMap(),
                )
            // A bottom navigation is the same bar at the bottom; its items come from the same menuItems list.
            "Toolbar", "AppCompatToolbar", "MaterialToolbar", "TopAppBar", "BottomAppBar" ->
                NativeSpec.AppBar(
                    title = a["title"]?.toString().orEmpty(),
                    subtitle = a["subtitle"]?.toString(),
                    items =
                        a["menuItems"]
                            ?.toString()
                            ?.split(',')
                            ?.map { it.trim() }
                            ?.filter { it.isNotEmpty() }
                            .orEmpty(),
                    bottom = node.type == "BottomAppBar" || node.type == "BottomNavigationView",
                    action = node.interaction?.get("onMenuItemClick")?.action,
                    paddingDp = pad,
                    tints = tints(a, "titleTextColor" to "title", "subtitleTextColor" to "subtitle", "liftOnScrollColor" to "lift"),
                    appearances = mapOf("title" to "titleTextAppearance", "subtitle" to "subtitleTextAppearance").mapNotNull { (role, attr) -> a[attr]?.toString()?.takeIf { it.isNotBlank() }?.let { role to it } }.toMap(),
                    titleCentered = flag("titleCentered"),
                    titleMaxLines = dp(a["titleMaxLines"]).toInt().coerceAtLeast(0),
                    subtitleCentered = flag("subtitleCentered"),
                    fabAlignment = if (node.type == "BottomAppBar") a["fabAlignmentMode"]?.toString()?.trim()?.lowercase()?.let { if (it == "1" || it == "end") "end" else if (it == "0" || it == "center") "center" else "" }.orEmpty() else "",
                    menuAlignment = if (a["menuAlignmentMode"]?.toString()?.trim()?.lowercase().let { it == "1" || it == "start" }) "start" else "auto",
                    fabEndMarginDp = if (a["fabAlignmentModeEndMargin"] == null) -1f else dp(a["fabAlignmentModeEndMargin"]),
                    fabCradleMarginDp = if (a["fabCradleMargin"] == null) -1f else dp(a["fabCradleMargin"]),
                    fabCradleVerticalOffsetDp = if (a["fabCradleVerticalOffset"] == null) 0f else dp(a["fabCradleVerticalOffset"]),
                    fabAnchorMode = a["fabAnchorMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    fabCradleCornerDp = if (a["fabCradleRoundedCornerRadius"] == null) -1f else dp(a["fabCradleRoundedCornerRadius"]),
                    fabAnimationMode = a["fabAnimationMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    hideOnScroll = node.type == "BottomAppBar" && flag("hideOnScroll"),
                    liftOnScroll = flag("liftOnScroll"),
                    navigationIcon = ref(a["navigationIcon"]).orEmpty(),
                    navigationContentDescription = a["navigationContentDescription"]?.toString().orEmpty(),
                    navigationTint = a["navigationIconTint"]?.toString().orEmpty(),
                    collapseIcon = ref(a["collapseIcon"]).orEmpty(),
                    collapseContentDescription = a["collapseContentDescription"]?.toString().orEmpty(),
                    actionViewItems = a["actionViewItems"]?.toString()?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
                    logo = ref(a["logo"]).orEmpty(),
                    overflowIcon = ref(a["overflowButtonIcon"]).orEmpty(),
                    logoDescription = a["logoDescription"]?.toString().orEmpty(),
                    logoScaleType = a["logoScaleType"]?.toString()?.trim()?.lowercase().orEmpty(),
                    maxImageSizeDp = if (a["maxImageSize"] == null) -1f else dp(a["maxImageSize"]),
                    titleMarginDp = insets4(a, "titleMarginStart", "titleMarginTop", "titleMarginEnd", "titleMarginBottom", null, null),
                    contentInsetDp =
                        insets4(a, "contentInsetStart", null, "contentInsetEnd", null, "contentInsetLeft", "contentInsetRight").let { i ->
                            // With a navigation icon the start inset is contentInsetStartWithNavigation; with menu actions the end inset is contentInsetEndWithActions.
                            val s2 = if (a["navigationIcon"] != null && a["contentInsetStartWithNavigation"] != null) dp(a["contentInsetStartWithNavigation"]) else i.start
                            val e2 = if (!a["menuItems"]?.toString().isNullOrBlank() && a["contentInsetEndWithActions"] != null) dp(a["contentInsetEndWithActions"]) else i.end
                            NativeSpec.Insets4(s2, i.top, e2, i.bottom)
                        },
                )
            "CollapsingToolbarLayout" ->
                NativeSpec.CollapsingToolbar(
                    children = kids(),
                    titleMaxLines = (a["titleMaxLines"] ?: a["maxLines"])?.let { dp(it).toInt().coerceAtLeast(0) } ?: 0,
                    extraMultilineHeight = flag("extraMultilineHeightEnabled"),
                    paddingDp = pad,
                    gravity = gravity,
                    title = a["title"]?.toString().orEmpty(),
                    titleEnabled = a["titleEnabled"]?.toString()?.lowercase() != "false",
                    titleGravity = a["expandedTitleGravity"]?.toString()?.takeIf { it.isNotBlank() } ?: "bottom|start",
                    titleMarginDp =
                        insets4(a, "expandedTitleMarginStart", "expandedTitleMarginTop", "expandedTitleMarginEnd", "expandedTitleMarginBottom", null, null).let { i ->
                            val all = if (a["expandedTitleMargin"] == null) -1f else dp(a["expandedTitleMargin"])
                            NativeSpec.Insets4(if (i.start >= 0f) i.start else all, if (i.top >= 0f) i.top else all, if (i.end >= 0f) i.end else all, if (i.bottom >= 0f) i.bottom else all)
                        },
                    titleSizeSp = if (a["expandedTitleTextSize"] == null) -1f else dp(a["expandedTitleTextSize"]),
                    titleAppearance = a["expandedTitleTextAppearance"]?.toString().orEmpty(),
                    titleColor = (a["expandedTitleTextColor"] as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null }.orEmpty(),
                    titleSpacingDp = if (a["expandedTitleSpacing"] == null) 0f else dp(a["expandedTitleSpacing"]),
                    subtitle = a["subtitle"]?.toString().orEmpty(),
                    heightDp = dp(a["ctlHeight"]),
                    titleCollapsedGravity = a["collapsedTitleGravity"]?.toString()?.takeIf { it.isNotBlank() } ?: "center_vertical|start",
                    titleCollapsedSizeSp = if (a["collapsedTitleTextSize"] == null) -1f else dp(a["collapsedTitleTextSize"]),
                    titleCollapsedAppearance = a["collapsedTitleTextAppearance"]?.toString().orEmpty(),
                    titleCollapsedColor = (a["collapsedTitleTextColor"] as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null }.orEmpty(),
                    subtitleAppearance = a["expandedSubtitleTextAppearance"]?.toString().orEmpty(),
                    subtitleCollapsedAppearance = a["collapsedSubtitleTextAppearance"]?.toString().orEmpty(),
                    contentScrim = (a["contentScrim"] as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null }.orEmpty(),
                    statusBarScrim = (a["statusBarScrim"] as? String)?.trim()?.takeIf { it.startsWith("#") || ref(it) != null }.orEmpty(),
                    scrimTriggerDp = if (a["scrimVisibleHeightTrigger"] == null) -1f else dp(a["scrimVisibleHeightTrigger"]),
                    scrimDurationMs = a["scrimAnimationDuration"]?.toString()?.trim()?.toFloatOrNull()?.toInt() ?: -1,
                    titleFade = a["titleCollapseMode"]?.toString()?.trim()?.lowercase() == "fade",
                    collapseModes =
                        node.children.orEmpty().map { c ->
                            val clp = c.layoutParams.orEmpty() + c.attributes.orEmpty()
                            val mode = (clp["collapseMode"] ?: clp["layout_collapseMode"])?.toString()?.trim()?.lowercase().orEmpty()
                            val mult = (clp["collapseParallaxMultiplier"] ?: clp["layout_collapseParallaxMultiplier"])?.let { dp(it) } ?: 0.5f
                            mode to mult
                        },
                )
            "View" -> NativeSpec.Box(emptyList(), pad, animateLayoutChanges = animLayoutChanges(a))
            "RecyclerView", "ListView", "GridView" -> {
                val manager = a["layoutManager"]?.toString()?.lowercase().orEmpty()
                val spans = dp(a["spanCount"]).toInt().coerceIn(1, 64)
                val grid = node.type == "GridView" || manager.contains("grid")
                NativeSpec.ItemList(
                    listId = node.id.orEmpty(),
                    fastScroll = a["fastScrollEnabled"]?.toString() == "true",
                    scrollAction = node.interaction?.get("onScrollChanged")?.action,
                    template = node.children?.firstOrNull(),
                    kind = if (grid) NativeSpec.ListKind.GRID else NativeSpec.ListKind.LINEAR,
                    spans =
                        if (grid) {
                            (
                                if (node.type ==
                                    "GridView"
                                ) {
                                    dp(a["numColumns"]).toInt().coerceIn(1, 64).takeIf { a.containsKey("numColumns") } ?: spans
                                } else {
                                    spans
                                }
                            )
                        } else {
                            1
                        },
                    vertical = (a["orientation"]?.toString()?.lowercase() ?: "vertical") != "horizontal",
                    reverse = a["reverseLayout"] == true || a["reverseLayout"] == "true",
                    stackFromBottom = a["stackFromBottom"] == true || a["stackFromBottom"] == "true",
                    dividerArgb = color(a["divider"]),
                    dividerHeightDp = dp(a["dividerHeight"]).takeIf { it > 0f } ?: 1f,
                    columnWidthDp = if (a["numColumns"]?.toString()?.trim()?.lowercase() == "auto_fit") dp(a["columnWidth"]) else 0f,
                    stretchMode =
                        when (a["stretchMode"]?.toString()?.trim()?.lowercase()) {
                            "none", "0" -> "none"
                            "spacingwidth", "1" -> "spacingWidth"
                            "spacingwidthuniform", "3" -> "spacingWidthUniform"
                            else -> "columnWidth"
                        },
                    itemAnimator =
                        a["itemAnimator"]?.toString()?.let {
                            it != "@null" && it.lowercase() != "null"
                        }
                            ?: true,
                    hasFixedSize = a["hasFixedSize"] == true || a["hasFixedSize"] == "true",
                    nestedScrollingEnabled = a["nestedScrollingEnabled"]?.let { flag(it) } ?: true,
                    scrollbars = scrollbars(a),
                    hSpacingDp = dp(a["horizontalSpacing"]).coerceAtLeast(0f),
                    vSpacingDp = dp(a["verticalSpacing"]).coerceAtLeast(0f),
                    paddingDp = pad,
                    clipToPadding = a["clipToPadding"]?.toString() != "false",
                    transcriptMode = a["transcriptMode"]?.toString()?.trim()?.lowercase() ?: "disabled",
                    choiceMode = a["choiceMode"]?.toString()?.trim()?.lowercase().orEmpty().ifEmpty { "none" },
                    action = node.interaction?.get("onItemClick")?.action,
                )
            }
            "TextInputLayout" -> {
                val field = node.children?.firstOrNull()?.takeIf { it.type in EDIT_TYPES }
                val fa = field?.attributes.orEmpty()
                NativeSpec.TextField(
                    text = fa["text"]?.toString().orEmpty(),
                    hint = (a["hint"]?.toString() ?: fa["hint"]?.toString())?.takeIf { a["hintEnabled"]?.toString() != "false" },
                    action = field?.interaction?.get("onTextChanged")?.action,
                    editorAction = field?.interaction?.get("onEditorAction")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    password = fa["inputType"]?.toString()?.lowercase()?.contains("password") == true || a["endIconMode"] == "password_toggle",
                    singleLine = fa["singleLine"] == true || fa["singleLine"] == "true",
                    maxLines = dp(fa["maxLines"]).toInt(),
                    keyboard = keyboardKind(fa["inputType"]),
                    imeAction = imeActionKind(fa["imeOptions"]),
                    readOnly = fa["editable"]?.toString()?.trim()?.lowercase() == "false",
                    maxLength = dp(fa["maxLength"]).toInt().coerceAtLeast(0),
                    textArgb = color(fa["textColor"]),
                    hintArgb = color(fa["textColorHint"]) ?: color(a["hintTextColor"]),
                    helper = a["helperText"]?.toString()?.takeIf { it.isNotEmpty() && a["helperTextEnabled"]?.toString() != "false" },
                    error = a["errorText"]?.toString()?.takeIf { it.isNotEmpty() && a["errorEnabled"]?.toString() != "false" },
                    prefix = a["prefixText"]?.toString()?.takeIf { it.isNotEmpty() },
                    suffix = a["suffixText"]?.toString()?.takeIf { it.isNotEmpty() },
                    passwordToggle = a["endIconMode"] == "password_toggle",
                    boxMode = a["boxBackgroundMode"]?.toString()?.trim()?.lowercase()?.takeIf { it == "filled" || it == "none" } ?: "outline",
                    boxCornersDp =
                        listOf("boxCornerRadiusTopStart", "boxCornerRadiusTopEnd", "boxCornerRadiusBottomEnd", "boxCornerRadiusBottomStart")
                            .let { keys -> if (keys.any { a[it] != null }) keys.map { dp(a[it]) } else emptyList() },
                    counterMax = if (a["counterEnabled"]?.toString() == "true") dp(a["counterMaxLength"]).toInt().coerceAtLeast(0) else 0,
                    placeholder = a["placeholderText"]?.toString()?.takeIf { it.isNotEmpty() },
                    startIcon = drawableName(a["startIconDrawable"]),
                    endIcon = drawableName(a["endIconDrawable"]),
                    iconDescriptions = listOf("start", "end").mapNotNull { sd -> a["${sd}IconContentDescription"]?.toString()?.takeIf { it.isNotEmpty() }?.let { sd to it } }.toMap(),
                    iconCheckable = listOf("start", "end").filter { sd -> flag(a["${sd}IconCheckable"]) }.toSet(),
                    iconMinSizeDp = listOf("start", "end").mapNotNull { sd -> dp(a["${sd}IconMinSize"]).takeIf { it > 0f }?.let { sd to it } }.toMap(),
                    iconScaleTypes = listOf("start", "end").mapNotNull { sd -> a["${sd}IconScaleType"]?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { sd to it } }.toMap(),
                    errorIcon = drawableName(a["errorIconDrawable"]),
                    errorIconDescription = a["errorContentDescription"]?.toString().orEmpty(),
                    errorLabel = a["errorAccessibilityLabel"]?.toString().orEmpty(),
                    clearText = a["endIconMode"]?.toString() == "clear_text",
                    hintMaxLines = dp(a["hintMaxLines"]).toInt().coerceAtLeast(0),
                    hintAnimation = !a.containsKey("hintAnimationEnabled") || flag(a["hintAnimationEnabled"]),
                    expandedHint = !a.containsKey("expandedHintEnabled") || flag(a["expandedHintEnabled"]),
                    tintModes = tintModes(a, "startIconTintMode" to "icon", "endIconTintMode" to "icon", "errorIconTintMode" to "errorIcon", "passwordToggleTintMode" to "passwordToggle"),
                    tints =
                        tints(
                            a,
                            "boxBackgroundColor" to "container", "boxStrokeColor" to "stroke", "boxStrokeErrorColor" to "errorStroke",
                            "cursorColor" to "cursor", "counterTextColor" to "counter", "counterOverflowTextColor" to "counterOverflow", "errorTextColor" to "errorText",
                            "helperTextTextColor" to "helperText", "prefixTextColor" to "prefix", "suffixTextColor" to "suffix",
                            "placeholderTextColor" to "placeholder", "endIconTint" to "icon", "startIconTint" to "icon", "errorIconTint" to "errorIcon", "cursorErrorColor" to "errorCursor",
                            "passwordToggleTint" to "passwordToggle",
                        ) + cursorTints(fa),
                    appearances =
                        mapOf(
                            "hint" to "hintTextAppearance", "helper" to "helperTextTextAppearance", "error" to "errorTextAppearance",
                            "counter" to "counterTextAppearance", "counterOverflow" to "counterOverflowTextAppearance", "prefix" to "prefixTextAppearance", "suffix" to "suffixTextAppearance",
                            "placeholder" to "placeholderTextAppearance",
                        ).mapNotNull { (role, attr) -> a[attr]?.toString()?.takeIf { it.isNotBlank() }?.let { role to it } }.toMap(),
                    strokeWidthDp = dp(a["boxStrokeWidth"]),
                    strokeWidthFocusedDp = dp(a["boxStrokeWidthFocused"]),
                )
            }
            "RadioGroup" -> {
                val options = kids().filterIsInstance<NativeSpec.RadioButton>()
                NativeSpec.RadioGroup(
                    options = options,
                    checked = options.indexOfFirst { it.checked },
                    vertical = (a["orientation"] as? String)?.lowercase() != "horizontal",
                    action = node.interaction?.get("onCheckedChanged")?.action,
                    paddingDp = pad,
                )
            }
            "ChipGroup" -> {
                val chips = node.children.orEmpty().filter { it.type == "Chip" }
                NativeSpec.ChipGroup(
                    labels = chips.map { it.attributes?.get("text")?.toString().orEmpty() },
                    chips =
                        chips.map { c ->
                            var s = map(c)
                            while (s is NativeSpec.Styled) s = s.child
                            (s as? NativeSpec.Chip) ?: NativeSpec.Chip(c.attributes?.get("text")?.toString().orEmpty())
                        },
                    checked = chips.indices.filter { i -> chips[i].attributes?.get("checked").let { it == true || it == "true" } }.toSet(),
                    singleSelection = flag("singleSelection"),
                    selectionRequired = flag("selectionRequired"),
                    action = node.interaction?.get("onCheckedChanged")?.action,
                    paddingDp = pad,
                    spacingXDp = (a["chipSpacingHorizontal"] ?: a["chipSpacing"])?.let { dp(it) } ?: -1f,
                    spacingYDp = (a["chipSpacingVertical"] ?: a["chipSpacing"])?.let { dp(it) } ?: -1f,
                    singleLine = flag("singleLine") || flag("chipGroupSingleLine"),
                )
            }
            "SearchView", "MaterialSearchView", "SearchBar" ->
                NativeSpec.TextField(
                    text = (a["query"] ?: a["text"])?.toString().orEmpty(),
                    hint = a["queryHint"]?.toString() ?: a["hint"]?.toString(),
                    action = node.interaction?.get("onTextChanged")?.action,
                    editorAction = node.interaction?.get("onEditorAction")?.action,
                    paddingDp = pad,
                    enabled = enabled,
                    singleLine = true,
                    search = true,
                    prefix = a["searchPrefixText"]?.toString()?.takeIf { it.isNotEmpty() },
                    textCentered = flag("textCentered"),
                    autoShowKeyboard = flag(a["autoShowKeyboard"]),
                    // SearchBarAnimationHelper: the flag only animates the optional centre view on a manually started
                    // on-load animation; a bar without one is unaffected, so the value is kept for fidelity only.
                    loadFadeInEnabled = !a.containsKey("onLoadAnimationFadeInEnabled") || flag(a["onLoadAnimationFadeInEnabled"]),
                    // SearchView overlay-only vendor flags (animations, status-bar spacer, hidden insets-controller
                    // switch): no overlay in Morpho, so parsed and kept for fidelity, defaulting to enabled.
                    animatedNavigationIcon = !a.containsKey("animatedNavigationIcon") || flag(a["animatedNavigationIcon"]),
                    menuItemsAnimated = !a.containsKey("menuItemsAnimated") || flag(a["menuItemsAnimated"]),
                    statusBarSpacerEnabled = !a.containsKey("statusBarSpacerEnabled") || flag(a["statusBarSpacerEnabled"]),
                    useWindowInsetsController = !a.containsKey("useWindowInsetsController") || flag(a["useWindowInsetsController"]),
                    submitButton = flag(a["submitButtonEnabled"]),
                    iconified = (a["iconified"] ?: a["iconifiedByDefault"])?.let { flag(it) },
                    submitAction = node.interaction?.get("onQueryTextSubmit")?.action,
                )
            "TabLayout" -> {
                val fromAttr = a["tabs"]?.toString()?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                val itemNodes = node.children.orEmpty().filter { it.type == "TabItem" }
                val fromItems =
                    itemNodes
                        .map { it.attributes?.get("text")?.toString().orEmpty() }
                val tabs = fromAttr.ifEmpty { fromItems }
                NativeSpec.Tabs(
                    tabs = tabs,
                    selected = dp(a["selectedTab"]).toInt().takeIf { it in tabs.indices } ?: 0,
                    action = node.interaction?.get("onItemSelected")?.action,
                    paddingDp = pad,
                    scrollable = a["tabMode"] == "scrollable",
                    tints = tints(a, "tabTextColor" to "text", "tabSelectedTextColor" to "selectedText", "tabIndicatorColor" to "indicator", "tabIconTint" to "icon", "tabBackground" to "container", "tabRippleColor" to "ripple"),
                    indicatorHeightDp = dp(a["tabIndicatorHeight"]),
                    indicatorFullWidth = flag(a["tabIndicatorFullWidth"]),
                    tabMinWidthDp = dp(a["tabMinWidth"]),
                    tabPadding = tabPadding(a),
                    tabGravity = a["tabGravity"]?.toString()?.trim()?.lowercase().orEmpty(),
                    indicatorGravity = a["tabIndicatorGravity"]?.toString()?.trim()?.lowercase().orEmpty(),
                    multiSelect = a["tabMultiSelect"] == true || a["tabMultiSelect"] == "true",
                    icons = if (fromAttr.isEmpty()) itemNodes.map { it.attributes?.get("icon")?.toString()?.trim().orEmpty() } else emptyList(),
                    inlineLabel = flag(a["tabInlineLabel"]),
                    iconPaddingDp = dp(a["tabIconPadding"]),
                    indicatorAnimDurationMs = a["tabIndicatorAnimationDuration"]?.toString()?.toIntOrNull() ?: -1,
                    indicatorAnimMode = a["tabIndicatorAnimationMode"]?.toString()?.trim()?.lowercase().orEmpty(),
                    unboundedRipple = flag(a["tabUnboundedRipple"]),
                    viewPager = a["viewPager"]?.toString()?.trim()?.removePrefix("@+id/")?.removePrefix("@id/").orEmpty(),
                    smoothScroll = a["tabsSmoothScroll"]?.let { it == true || it.toString() == "true" } ?: true,
                    autoRefresh = flag(a["tabsAutoRefresh"]),
                )
            }
            "MaterialDivider" ->
                NativeSpec.Divider(
                    thicknessDp = dp(a["dividerThickness"]).takeIf { it > 0f } ?: 1f,
                    colorArgb = color(a["dividerColor"]),
                    insetStartDp = dp(a["dividerInsetStart"]).coerceAtLeast(0f),
                    insetEndDp = dp(a["dividerInsetEnd"]).coerceAtLeast(0f),
                )
            "Spinner", "AppCompatSpinner" -> {
                val entries = a["entries"]?.toString()?.split(',', '\n')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
                NativeSpec.Dropdown(
                    entries = entries,
                    selected = dp(a["selectedItem"]).toInt().takeIf { it in entries.indices } ?: 0,
                    prompt = a["prompt"]?.toString(),
                    action = node.interaction?.get("onItemSelected")?.action,
                    dropDownWidthDp = a["dropDownWidth"]?.toString()?.trim()?.lowercase()?.let { if (it == "match_parent" || it == "fill_parent") -1f else if (it == "wrap_content") 0f else dp(it) } ?: 0f,
                    dropDownHorizontalOffsetDp = dp(a["dropDownHorizontalOffset"]),
                    dropDownVerticalOffsetDp = dp(a["dropDownVerticalOffset"]),
                    paddingDp = pad,
                    enabled = enabled,
                )
            }
            "RatingBar", "AppCompatRatingBar" ->
                NativeSpec.Rating(
                    stars = dp(a["numStars"]).toInt().takeIf { it > 0 }?.coerceAtMost(50) ?: 5,
                    rating = dp(a["rating"]),
                    step = dp(a["stepSize"]),
                    readOnly = flag("isIndicator") || !enabled,
                    action = node.interaction?.get("onProgressChanged")?.action,
                    paddingDp = pad,
                )
            "WebView" ->
                NativeSpec.WebView(
                    a["url"]?.toString().orEmpty(),
                    pad,
                    javaScriptEnabled = a["javaScriptEnabled"]?.toString()?.trim()?.lowercase() == "true",
                    domStorageEnabled = a["domStorageEnabled"]?.toString()?.trim()?.lowercase() == "true",
                    supportZoom = a["supportZoom"]?.toString()?.trim()?.lowercase() != "false",
                    userAgent = a["userAgent"]?.toString().orEmpty(),
                    html = a["html"]?.toString().orEmpty(),
                    baseUrl = a["baseUrl"]?.toString().orEmpty(),
                )
            "Chip" ->
                NativeSpec.Chip(
                    (a["text"] ?: a["chipText"])?.toString().orEmpty(),
                    node.interaction?.get("onClick")?.action ?: if (flag("checkable")) node.interaction?.get("onCheckedChanged")?.action else null,
                    pad,
                    checkable = flag("checkable"),
                    checked = flag("checked"),
                    chipIcon = if (a["chipIconVisible"]?.toString() == "false" || a["chipIconEnabled"]?.toString() == "false") "" else drawableName(a["chipIcon"]),
                    checkedIcon = if (a["checkedIconVisible"]?.toString() == "false" || a["checkedIconEnabled"]?.toString() == "false") "" else drawableName(a["checkedIcon"]),
                    closeIcon = if (a["closeIconVisible"]?.toString() == "false" || a["closeIconEnabled"]?.toString() == "false") "" else drawableName(a["closeIcon"]),
                    closeAction = node.interaction?.get("onCloseIconClick")?.action,
                    chipIconSizeDp = dp(a["chipIconSize"]),
                    closeIconSizeDp = dp(a["closeIconSize"]),
                    checkedIconSizeDp = dp(a["checkedIconSize"]),
                    iconPaddingDp = mapOf("iconStart" to "iconStartPadding", "iconEnd" to "iconEndPadding", "closeStart" to "closeIconStartPadding", "closeEnd" to "closeIconEndPadding", "checkedMargin" to "checkedIconMargin")
                        .mapNotNull { (k, attr) -> a[attr]?.let { dp(it) }?.takeIf { it > 0f }?.let { k to it } }.toMap(),
                    cornerDp = a["chipCornerRadius"]?.let { dp(it) } ?: -1f,
                    minHeightDp = a["chipMinHeight"]?.let { dp(it) } ?: -1f,
                    startPaddingDp = a["chipStartPadding"]?.let { dp(it) } ?: -1f,
                    textStartPaddingDp = dp(a["textStartPadding"]),
                    textEndPaddingDp = dp(a["textEndPadding"]),
                    endPaddingDp = a["chipEndPadding"]?.let { dp(it) } ?: -1f,
                    touchTargetDp = if (a["ensureMinTouchTargetSize"]?.toString()?.trim()?.lowercase() == "false") 0f else a["chipMinTouchTargetSize"]?.let { dp(it) } ?: -1f,
                    tints = tints(a, "chipIconTint" to "icon", "closeIconTint" to "closeIcon", "checkedIconTint" to "checkedIcon", "chipBackgroundColor" to "container", "chipStrokeColor" to "stroke", "textColor" to "text") +
                        (a["chipStrokeWidth"]?.let { mapOf("strokeWidth" to dp(it).toString()) } ?: emptyMap()),
                    tintModes = tintModes(a, "chipIconTintMode" to "icon", "checkedIconTintMode" to "checkedIcon", "closeIconTintMode" to "closeIcon"),
                )
            "FloatingActionButton", "ExtendedFloatingActionButton" ->
                NativeSpec.Fab(
                    a["text"]?.toString().orEmpty(),
                    node.interaction?.get("onClick")?.action,
                    pad,
                    iconName = (a["src"] ?: a["srcCompat"] ?: a["icon"])?.toString()?.let { if (it.startsWith("@drawable/")) it.removePrefix("@drawable/") else it }.orEmpty(),
                    sizeKind = (a["fabSize"] ?: a["size"])?.toString()?.trim()?.lowercase().orEmpty(),
                    customSizeDp = if (a["fabCustomSize"] == null) -1f else dp(a["fabCustomSize"]),
                    borderWidthDp = if (a["borderWidth"] == null) 0f else dp(a["borderWidth"]),
                    // With useCompatPadding the inset already carries the touch target (see fabCompatPadding), so the button must not add its own.
                    ensureMinTouchTarget = a["ensureMinTouchTargetSize"]?.toString()?.trim()?.lowercase() != "false" && !flag(a["useCompatPadding"]),
                )
            "ViewPager2", "ViewPager" ->
                NativeSpec.Pager(
                    kids(),
                    swipeEnabled = a["userInputEnabled"]?.toString() != "false",
                    paddingDp = pad,
                    id = a["id"]?.toString()?.trim()?.removePrefix("@+id/")?.removePrefix("@id/").orEmpty(),
                    offscreenPages =
                        a["offscreenPageLimit"]?.let { dp(it).toInt().coerceAtLeast(if (node.type == "ViewPager") 1 else 0) }
                            ?: if (node.type == "ViewPager") 1 else 0,
                )
            "HorizontalScrollView" -> NativeSpec.HScroll(NativeSpec.Row(kids()), pad, scrollbars(a), fillViewport = a["fillViewport"]?.toString() == "true", clipToPadding = a["clipToPadding"]?.toString() != "false", scrollAction = node.interaction?.get("onScrollChanged")?.action, nestedScrollingEnabled = a["nestedScrollingEnabled"]?.let { flag(it) } ?: true)
            "Guideline", "Barrier", "Group", "Layer", "Placeholder", "Flow" -> NativeSpec.Spacer(widthDp = 0f, heightDp = 0f)
            "Space" -> NativeSpec.Spacer(widthDp = dp(a["width"]), heightDp = dp(a["height"]))
            "ImageView", "ImageButton", "AppCompatImageView", "AppCompatImageButton", "ShapeableImageView" ->
                NativeSpec.Image(
                    drawableName = (a["src"] ?: a["srcCompat"])?.toString()?.let { if (it.startsWith("@drawable/")) it.removePrefix("@drawable/") else it }.orEmpty(),
                    contentDescription = a["contentDescription"]?.toString(),
                    widthDp = dp(a["width"]),
                    heightDp = dp(a["height"]),
                    paddingDp = pad,
                    tintArgb = color(a["tint"]),
                    tintRef = ref(a["tint"]),
                    tintMode = a["tintMode"]?.toString(),
                    scaleType = a["scaleType"]?.toString()?.trim().orEmpty(),
                    adjustViewBounds = flag(a["adjustViewBounds"]),
                    cropToPadding = flag(a["cropToPadding"]),
                    scrollXDp = dp(a["scrollX"]),
                    scrollYDp = dp(a["scrollY"]),
                )
            else ->
                if (ComposeTypes.get(node.type) != null) {
                    NativeSpec.Custom(node.type, a, kids())
                } else {
                    onUnsupported(node.type)
                    NativeSpec.Unsupported(node.type)
                }
        }
    }

    /** "16", "16dp", "16sp", 16 -> 16f. Anything else, including NaN and Infinity, -> 0f. */
    /** Colour attrs by role: the first of each role's attr names that holds a `#hex`, `@color/x` or `?attr/x` value. */
    private fun tints(
        a: Map<String, Any?>,
        vararg roles: Pair<String, String>,
    ): Map<String, String> {
        var out: MutableMap<String, String>? = null
        for ((attr, role) in roles) {
            val raw = (a[attr] as? String)?.trim() ?: continue
            if (!(raw.startsWith("#") || ref(raw) != null)) continue
            val m = out ?: HashMap<String, String>().also { out = it }
            if (!m.containsKey(role)) m[role] = raw
        }
        return out ?: emptyMap()
    }

    /** The cursor colour role, made fully transparent when `cursorVisible` is false (the caret is not drawn). */
    private fun cursorTints(a: Map<String, Any?>): Map<String, String> {
        val base = tints(a, "cursorColor" to "cursor")
        return if (flag(a["cursorVisible"]).not() && a["cursorVisible"] != null) base + mapOf("cursor" to "#00000000", "errorCursor" to "#00000000") else base
    }

    /** Like [tints] but for PorterDuff tint mode names (src_in, multiply, ...), keyed by the same roles. */
    private fun tintModes(
        a: Map<String, Any?>,
        vararg roles: Pair<String, String>,
    ): Map<String, String> {
        var out: MutableMap<String, String>? = null
        for ((attr, role) in roles) {
            val raw = (a[attr] as? String)?.trim()?.lowercase() ?: continue
            if (raw.isEmpty()) continue
            val m = out ?: HashMap<String, String>().also { out = it }
            if (!m.containsKey(role)) m[role] = raw
        }
        return out ?: emptyMap()
    }

    /** Reads optional dp attrs; [left]/[right] fill start/end when those are not given (LTR). */
    private fun insets4(a: Map<String, Any?>, start: String, top: String?, end: String, bottom: String?, left: String?, right: String?): NativeSpec.Insets4 {
        fun d(k: String?) = if (k == null || a[k] == null) -1f else dp(a[k])
        val s = d(start).takeIf { it >= 0f } ?: d(left)
        val e = d(end).takeIf { it >= 0f } ?: d(right)
        return NativeSpec.Insets4(s, d(top), e, d(bottom))
    }

    private fun sliderLook(a: Map<String, Any?>): NativeSpec.SliderLook {
        fun d(k: String) = if (a[k] == null) -1f else dp(a[k])
        return NativeSpec.SliderLook(
            thumbWidthDp = d("thumbWidth"), thumbHeightDp = d("thumbHeight"), thumbTrackGapDp = d("thumbTrackGapSize"),
            trackInsideCornerDp = d("trackInsideCornerSize"), stopIndicatorDp = d("trackStopIndicatorSize"),
            tickVisible = a["tickVisible"]?.toString()?.lowercase() != "false" && a["tickVisibilityMode"]?.toString()?.lowercase() != "hidden",
            thumbRadiusDp = d("thumbRadius"), thumbElevationDp = d("thumbElevation"),
            trackHeightDp = d("trackHeight"), trackCornerDp = d("trackCornerSize"),
            stopIndicatorPaddingDp = d("trackStopIndicatorPadding"),
            tickRadiusActiveDp = d("tickRadiusActive"), tickRadiusInactiveDp = d("tickRadiusInactive"),
            haloRadiusDp = d("haloRadius"),
            centered = flag(a["centered"]),
            trackIconSizeDp = d("trackIconSize"),
            continuousModeTickCount = num(a["continuousModeTickCount"], 0f).toInt().coerceAtLeast(0),
        )
    }

    private fun sliderTints(a: Map<String, Any?>): Map<String, String> =
        tints(
            a,
            "thumbColor" to "thumb", "thumbTint" to "thumb",
            "trackColorActive" to "active", "trackColor" to "active", "trackTint" to "active",
            "trackColorInactive" to "inactive",
            "tickColorActive" to "tickActive", "tickColor" to "tickActive",
            "tickColorInactive" to "tickInactive", "haloColor" to "halo",
            "trackIconActiveColor" to "trackIconActive", "trackIconInactiveColor" to "trackIconInactive",
        )

    private fun num(
        v: Any?,
        default: Float,
    ): Float {
        val f = if (v is Number) v.toFloat() else (v as? String)?.trim()?.removeSuffix("deg")?.toFloatOrNull()
        return if (f != null && f.isFinite()) f else default
    }

    @com.morpho.annot.MorphoInternalApi public fun dp(v: Any?): Float {
        val raw =
            if (v is Number) {
                v.toFloat()
            } else {
                val s = (v as? String)?.trim()?.lowercase() ?: return 0f
                s
                    .removeSuffix("dp")
                    .removeSuffix("sp")
                    .removeSuffix("dip")
                    .toFloatOrNull() ?: 0f
            }
        return if (raw.isFinite()) raw else 0f
    }

    /** The raw `@color/x` / `?attr/x` value when [v] is such a reference (resolved later with a Context), else null. */
    @com.morpho.annot.MorphoInternalApi public fun ref(v: Any?): String? {
        val s = (v as? String)?.trim() ?: return null
        return if ((s.startsWith("@") || s.startsWith("?")) && !s.startsWith("@style")) s else null
    }

    private val colorCache = java.util.concurrent.ConcurrentHashMap<String, Int>(64)

    @com.morpho.annot.MorphoInternalApi public fun color(v: Any?): Int? {
        val s = (v as? String)?.trim() ?: return null
        if (!s.startsWith("#")) return null
        colorCache[s]?.let { return it }
        val parsed =
            try {
                s.toColorInt()
            } catch (e: IllegalArgumentException) {
                return null
            }
        if (colorCache.size > 256) colorCache.clear()
        colorCache[s] = parsed
        return parsed
    }
}

/** A date attribute as epoch millis: a number, or `yyyy-MM-dd` (UTC, as the Compose date picker counts). */
private fun pickerMillis(v: Any?): Long? =
    when (v) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull() ?: isoDayUtcMillis(v.trim())
        else -> null
    }

/** The one date shape a layout may carry; compiled once, not per mapped node. */
private val ISO_DAY = Regex("""(\d{4})-(\d{2})-(\d{2})""")

/** `yyyy-MM-dd` as UTC epoch millis, or null when the text is not a real calendar day. java.util.Calendar keeps minSdk 24 without desugaring. */
private fun isoDayUtcMillis(s: String): Long? {
    val m = ISO_DAY.matchEntire(s) ?: return null
    val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
    cal.isLenient = false
    cal.clear()
    cal.set(m.groupValues[1].toInt(), m.groupValues[2].toInt() - 1, m.groupValues[3].toInt())
    return runCatching { cal.timeInMillis }.getOrNull()
}
