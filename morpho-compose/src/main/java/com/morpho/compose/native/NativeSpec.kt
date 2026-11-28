package com.morpho.compose.nativeui

import com.morpho.core.parser.LayoutNode

/**
 * Platform-free description of what the native Compose renderer draws.
 * Kept separate from Compose so the mapping can be unit tested on the JVM.
 */
public sealed interface NativeSpec {
    public val paddingDp: Float

    public data class Column(val children: List<NativeSpec>, override val paddingDp: Float = 0f, val gravity: String = "") : NativeSpec
    public data class Row(val children: List<NativeSpec>, override val paddingDp: Float = 0f, val gravity: String = "") : NativeSpec
    public data class Box(val children: List<NativeSpec>, override val paddingDp: Float = 0f, val gravity: String = "") : NativeSpec
    public data class Scroll(val child: NativeSpec, override val paddingDp: Float = 0f) : NativeSpec
    public data class Text(
        val text: String,
        val sizeSp: Float? = null,
        val colorArgb: Int? = null,
        override val paddingDp: Float = 0f,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val maxLines: Int = 0,
        val gravity: String = ""
    ) : NativeSpec
    public data class Button(
        val text: String,
        val action: String? = null,
        val enabled: Boolean = true,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class TextField(
        val text: String,
        val hint: String? = null,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class CheckBox(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class Switch(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class Slider(
        val value: Float,
        val valueFrom: Float = 0f,
        val valueTo: Float = 100f,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class Spacer(val widthDp: Float = 0f, val heightDp: Float = 0f) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    public data class Image(
        val drawableName: String,
        val contentDescription: String? = null,
        val widthDp: Float = 0f,
        val heightDp: Float = 0f,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    /** A child of a [ConstraintBox] with its normalized constraint keys ("starttoend" -> target id). */
    public data class ConstraintChild(
        val id: String,
        val spec: NativeSpec,
        val constraints: Map<String, Any?>,
        val matchWidth: Boolean,
        val matchHeight: Boolean,
        /** The view type of the node ("Guideline" and "Barrier" are layout helpers, not drawn). */
        val kind: String = ""
    )

    /** ConstraintLayout: children are placed by [ConstraintSolver] (chains, ratio, percent, guidelines, barriers; baseline is not handled). */
    public data class ConstraintBox(val children: List<ConstraintChild>, override val paddingDp: Float = 0f) : NativeSpec

    public enum class ListKind { LINEAR, GRID }

    /**
     * RecyclerView, ListView or GridView. Items come from the caller (by [listId]); each item is drawn from
     * [template] (the node's first child) with `@{item.field}` bindings filled from that item.
     */
    public data class ItemList(
        val listId: String,
        val template: LayoutNode?,
        val kind: ListKind = ListKind.LINEAR,
        val spans: Int = 1,
        val vertical: Boolean = true,
        val reverse: Boolean = false,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class WebView(val url: String, override val paddingDp: Float = 0f) : NativeSpec
    public data class Chip(val text: String, val action: String? = null, override val paddingDp: Float = 0f) : NativeSpec
    public data class Fab(val text: String, val action: String? = null, override val paddingDp: Float = 0f) : NativeSpec
    public data class HScroll(val child: NativeSpec, override val paddingDp: Float = 0f) : NativeSpec

    /** A determinate (fraction 0..1) or indeterminate progress indicator. */
    public data class Progress(val fraction: Float = 0f, val indeterminate: Boolean = false) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    /** TopAppBar / Toolbar / BottomAppBar: a title, optional subtitle and a row of text actions (`menuItems`). */
    public data class AppBar(
        val title: String,
        val subtitle: String? = null,
        val items: List<String> = emptyList(),
        val bottom: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    public data class RadioButton(
        val text: String,
        val checked: Boolean = false,
        val action: String? = null,
        override val paddingDp: Float = 0f
    ) : NativeSpec

    /**
     * Per-side insets. [left]/[right] are absolute; [start]/[end] are logical and follow the layout direction
     * (start is the left edge in LTR and the right edge in RTL). They add to the absolute sides.
     */
    public data class Insets(
        val left: Float = 0f, val top: Float = 0f, val right: Float = 0f, val bottom: Float = 0f,
        val start: Float = 0f, val end: Float = 0f
    )

    /** Layout direction override for a subtree. INHERIT keeps the surrounding direction. */
    public enum class Direction { INHERIT, LTR, RTL }

    /** A linear gradient: [colors] from first to last at [angle] degrees (0 = left to right, 90 = top to bottom). */
    public data class Gradient(val colors: List<Int>, val angle: Float = 0f)

    public enum class Visibility { VISIBLE, INVISIBLE }

    /** Size, weight, margin, background, alpha and visibility shared by every view type. */
    public data class Style(
        val backgroundArgb: Int? = null,
        val alpha: Float = 1f,
        val visibility: Visibility = Visibility.VISIBLE,
        val fillWidth: Boolean = false,
        val fillHeight: Boolean = false,
        val widthDp: Float = 0f,
        val heightDp: Float = 0f,
        val weight: Float = 0f,
        val marginDp: Float = 0f,
        /** Per-side margin; added on top of [marginDp]. Zero when no side is set. */
        val margin: Insets = Insets(),
        /** Per-side padding applied inside the background, before the view's own uniform padding. */
        val padding: Insets = Insets(),
        val cornerDp: Float = 0f,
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
        val direction: Direction = Direction.INHERIT
    ) {
        val isDefault: Boolean get() = this == Style()
    }

    /** [child] drawn with [style]; only created when some style value differs from the default. */
    public data class Styled(val child: NativeSpec, val style: Style) : NativeSpec {
        override val paddingDp: Float = 0f
    }

    /** A view type the native renderer does not know. Drawn as nothing; reported via [NativeMapper]. */
    public data class Unsupported(val type: String) : NativeSpec { override val paddingDp: Float = 0f }
}

public object NativeMapper {
    public fun map(node: LayoutNode, onUnsupported: (String) -> Unit = {}): NativeSpec {
        val a = node.attributes.orEmpty()
        val lp = node.layoutParams.orEmpty()
        fun p(key: String): Any? = lp[key] ?: a[key]
        val visibility = (a["visibility"] as? String)?.lowercase()
        val style = NativeSpec.Style(
            backgroundArgb = color(a["background"]),
            alpha = (a["alpha"] as? Number)?.toFloat() ?: (a["alpha"] as? String)?.toFloatOrNull() ?: 1f,
            visibility = if (visibility == "invisible") NativeSpec.Visibility.INVISIBLE else NativeSpec.Visibility.VISIBLE,
            fillWidth = (p("width") as? String)?.lowercase() == "match_parent",
            fillHeight = (p("height") as? String)?.lowercase() == "match_parent",
            widthDp = if (node.type == "Space" || node.type == "ImageView" || node.type == "ImageButton") 0f else dp(p("width")),
            heightDp = if (node.type == "Space" || node.type == "ImageView" || node.type == "ImageButton") 0f else dp(p("height")),
            weight = dp(p("weight")),
            marginDp = dp(p("margin")),
            margin = insets("margin", ::p),
            padding = insets("padding", ::p),
            cornerDp = dp(a["cornerRadius"]),
            strokeArgb = color(a["strokeColor"]),
            strokeDp = dp(a["strokeWidth"]),
            elevationDp = dp(a["elevation"]),
            gradient = gradient(a["gradient"]),
            pressedBackgroundArgb = color(a["backgroundPressed"]),
            stateBackgrounds = StateSelector.STATES.mapNotNull { st ->
                color(a["background" + st.replaceFirstChar { it.uppercase() }])?.let { st to it }
            }.toMap(),
            staticStates = if (StateSelector.STATES.none { a["background" + it.replaceFirstChar { c -> c.uppercase() }] != null }) emptySet() else buildSet {
                if (a["enabled"] == false || a["enabled"] == "false") add("disabled")
                if (a["selected"] == true || a["selected"] == "true") add("selected")
                if (a["checked"] == true || a["checked"] == "true") add("checked")
            },
            direction = when ((a["layoutDirection"] as? String)?.trim()?.lowercase()) {
                "rtl" -> NativeSpec.Direction.RTL
                "ltr" -> NativeSpec.Direction.LTR
                else -> NativeSpec.Direction.INHERIT
            }
        )
        if (visibility == "gone") return NativeSpec.Unsupported("gone")
        val base = mapBase(node, onUnsupported)
        return if (style.isDefault || base is NativeSpec.Unsupported) base else NativeSpec.Styled(base, style)
    }

    /** Per-side values for [prefix] ("margin" or "padding"): Left/Right/Start/End/Top/Bottom plus Horizontal/Vertical. */
    private fun insets(prefix: String, p: (String) -> Any?): NativeSpec.Insets {
        fun side(vararg keys: String): Float = keys.firstNotNullOfOrNull { k -> p(prefix + k)?.let(::dp) } ?: 0f
        val h = side("Horizontal"); val v = side("Vertical")
        val start = side("Start"); val end = side("End")
        // Horizontal is a symmetric shorthand; a logical side replaces it on that edge so it is not counted twice.
        return NativeSpec.Insets(
            left = side("Left").takeIf { it != 0f } ?: if (start != 0f) 0f else h,
            top = side("Top").takeIf { it != 0f } ?: v,
            right = side("Right").takeIf { it != 0f } ?: if (end != 0f) 0f else h,
            bottom = side("Bottom").takeIf { it != 0f } ?: v,
            start = start, end = end
        )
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

    private fun mapBase(node: LayoutNode, onUnsupported: (String) -> Unit): NativeSpec {
        val a = node.attributes.orEmpty()
        val pad = dp(a["padding"])
        val gravity = a["gravity"]?.toString()?.lowercase().orEmpty()
        fun kids() = node.children.orEmpty().map { map(it, onUnsupported) }
            .filterNot { it is NativeSpec.Unsupported && it.type == "gone" }
        return when (node.type) {
            "LinearLayout" ->
                if ((a["orientation"] as? String)?.lowercase() == "horizontal") NativeSpec.Row(kids(), pad, gravity)
                else NativeSpec.Column(kids(), pad, gravity)
            "ConstraintLayout" -> NativeSpec.ConstraintBox(
                node.children.orEmpty().mapIndexedNotNull { i, child ->
                    val spec = map(child, onUnsupported)
                    if (spec is NativeSpec.Unsupported && spec.type == "gone") return@mapIndexedNotNull null
                    val raw = child.layoutParams.orEmpty() + child.attributes.orEmpty()
                    val norm = raw.entries.associate { (k, v) -> com.morpho.core.parser.LayoutKeys.normalize(k) to v }
                    NativeSpec.ConstraintChild(
                        id = child.id ?: "#$i",
                        spec = spec,
                        constraints = norm,
                        matchWidth = (child.layoutParams?.get("width") ?: child.attributes?.get("width"))?.toString()?.trim()?.removeSuffix("dp") == "0",
                        matchHeight = (child.layoutParams?.get("height") ?: child.attributes?.get("height"))?.toString()?.trim()?.removeSuffix("dp") == "0",
                        kind = child.type
                    )
                },
                pad
            )
            "FrameLayout", "CardView" -> NativeSpec.Box(kids(), pad, gravity)
            "ScrollView", "NestedScrollView" -> NativeSpec.Scroll(NativeSpec.Column(kids()), pad)
            "TextView" -> NativeSpec.Text(
                text = a["text"]?.toString().orEmpty(),
                sizeSp = dp(a["textSize"]).takeIf { it > 0f },
                colorArgb = color(a["textColor"]),
                paddingDp = pad,
                bold = a["textStyle"]?.toString()?.contains("bold") == true,
                italic = a["textStyle"]?.toString()?.contains("italic") == true,
                maxLines = dp(a["maxLines"]).toInt(),
                gravity = gravity
            )
            "Button", "MaterialButton" -> NativeSpec.Button(
                text = a["text"]?.toString().orEmpty(),
                action = node.interaction?.get("onClick")?.action,
                paddingDp = pad
            )
            "EditText", "TextInputEditText", "AppCompatEditText" -> NativeSpec.TextField(
                text = a["text"]?.toString().orEmpty(),
                hint = a["hint"]?.toString(),
                action = node.interaction?.get("onTextChanged")?.action,
                paddingDp = pad
            )
            "CheckBox" -> NativeSpec.CheckBox(
                text = a["text"]?.toString().orEmpty(),
                checked = a["checked"] == true || a["checked"] == "true",
                action = node.interaction?.get("onCheckedChanged")?.action,
                paddingDp = pad
            )
            "Switch", "SwitchCompat", "MaterialSwitch" -> NativeSpec.Switch(
                text = a["text"]?.toString().orEmpty(),
                checked = a["checked"] == true || a["checked"] == "true",
                action = node.interaction?.get("onCheckedChanged")?.action,
                paddingDp = pad
            )
            "SeekBar", "Slider" -> NativeSpec.Slider(
                value = dp(a["progress"]).takeIf { it > 0f } ?: dp(a["value"]),
                valueFrom = dp(a["valueFrom"]),
                valueTo = dp(a["valueTo"]).takeIf { it > 0f } ?: dp(a["max"]).takeIf { it > 0f } ?: 100f,
                action = node.interaction?.get("onProgressChanged")?.action,
                paddingDp = pad
            )
            "ProgressBar", "LinearProgressIndicator", "CircularProgressIndicator" -> {
                val max = dp(a["max"]).takeIf { it > 0f } ?: 100f
                NativeSpec.Progress(
                    fraction = (dp(a["progress"]) / max).coerceIn(0f, 1f),
                    indeterminate = a["indeterminate"] == true || a["indeterminate"] == "true"
                )
            }
            "RadioButton" -> NativeSpec.RadioButton(
                text = a["text"]?.toString().orEmpty(),
                checked = a["checked"] == true || a["checked"] == "true",
                action = node.interaction?.get("onCheckedChanged")?.action,
                paddingDp = pad
            )
            "Toolbar", "MaterialToolbar", "TopAppBar", "BottomAppBar" -> NativeSpec.AppBar(
                title = a["title"]?.toString().orEmpty(),
                subtitle = a["subtitle"]?.toString(),
                items = a["menuItems"]?.toString()?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty(),
                bottom = node.type == "BottomAppBar",
                action = node.interaction?.get("onMenuItemClick")?.action,
                paddingDp = pad
            )
            "View" -> NativeSpec.Box(emptyList(), pad)
            "RecyclerView", "ListView", "GridView" -> {
                val manager = a["layoutManager"]?.toString()?.lowercase().orEmpty()
                val spans = dp(a["spanCount"]).toInt().coerceAtLeast(1)
                val grid = node.type == "GridView" || manager.contains("grid")
                NativeSpec.ItemList(
                    listId = node.id.orEmpty(),
                    template = node.children?.firstOrNull(),
                    kind = if (grid) NativeSpec.ListKind.GRID else NativeSpec.ListKind.LINEAR,
                    spans = if (grid) (if (node.type == "GridView") dp(a["numColumns"]).toInt().coerceAtLeast(1).takeIf { a.containsKey("numColumns") } ?: spans else spans) else 1,
                    vertical = (a["orientation"]?.toString()?.lowercase() ?: "vertical") != "horizontal",
                    reverse = a["reverseLayout"] == true || a["reverseLayout"] == "true",
                    paddingDp = pad
                )
            }
            "WebView" -> NativeSpec.WebView(a["url"]?.toString().orEmpty(), pad)
            "Chip" -> NativeSpec.Chip(a["text"]?.toString().orEmpty(), node.interaction?.get("onClick")?.action, pad)
            "FloatingActionButton", "ExtendedFloatingActionButton" ->
                NativeSpec.Fab(a["text"]?.toString().orEmpty(), node.interaction?.get("onClick")?.action, pad)
            "HorizontalScrollView" -> NativeSpec.HScroll(NativeSpec.Row(kids()), pad)
            "Guideline", "Barrier" -> NativeSpec.Spacer(widthDp = 0f, heightDp = 0f)
            "Space" -> NativeSpec.Spacer(widthDp = dp(a["width"]), heightDp = dp(a["height"]))
            "ImageView", "ImageButton" -> NativeSpec.Image(
                drawableName = (a["src"] ?: a["srcCompat"])?.toString()?.removePrefix("@drawable/").orEmpty(),
                contentDescription = a["contentDescription"]?.toString(),
                widthDp = dp(a["width"]), heightDp = dp(a["height"]),
                paddingDp = pad
            )
            else -> { onUnsupported(node.type); NativeSpec.Unsupported(node.type) }
        }
    }

    /** "16", "16dp", "16sp", 16 -> 16f. Anything else, including NaN and Infinity, -> 0f. */
    @com.morpho.annot.MorphoInternalApi public fun dp(v: Any?): Float {
        val raw = if (v is Number) v.toFloat() else {
            val s = (v as? String)?.trim()?.lowercase() ?: return 0f
            s.removeSuffix("dp").removeSuffix("sp").removeSuffix("dip").toFloatOrNull() ?: 0f
        }
        return if (raw.isFinite()) raw else 0f
    }

    @com.morpho.annot.MorphoInternalApi public fun color(v: Any?): Int? {
        val s = (v as? String)?.trim() ?: return null
        if (!s.startsWith("#")) return null
        return try { android.graphics.Color.parseColor(s) } catch (e: IllegalArgumentException) { null }
    }
}

/** Fills a list item template from one item: `@{item.field}` in attribute strings and bindings. */
public object NativeItemBinder {
    private val PLACEHOLDER = Regex("""@\{item\.([A-Za-z0-9_.]+)\}""")

    public fun bind(node: LayoutNode, item: Map<String, Any?>): LayoutNode {
        val filledBindings = node.bindings?.mapValues { (_, v) -> fill(v, item) }
        val attrs = node.attributes?.mapValues { (_, v) -> if (v is String) fill(v, item) else v }
        // A bound value (text="@{item.x}") is plain data here: fold it into the attributes the mapper reads.
        val merged = if (filledBindings.isNullOrEmpty()) attrs else (attrs.orEmpty() + filledBindings)
        return node.copy(attributes = merged, bindings = filledBindings, children = node.children?.map { bind(it, item) })
    }

    private fun fill(text: String, item: Map<String, Any?>): String {
        if (!text.contains("@{item.")) return text
        return PLACEHOLDER.replace(text) { m ->
            var cur: Any? = item
            for (part in m.groupValues[1].split('.')) cur = (cur as? Map<*, *>)?.get(part)
            cur?.toString().orEmpty()
        }
    }
}


/** Picks a background from per-state colors, like an Android state-list: the first matching state in priority order wins. */
public object StateSelector {
    /** Priority order: a disabled view ignores everything else. */
    public val STATES: List<String> = listOf("disabled", "pressed", "focused", "selected", "checked")
    public fun pick(base: Int?, byState: Map<String, Int>, active: Set<String>): Int? {
        for (st in STATES) if (st in active) byState[st]?.let { return it }
        return base
    }
}
