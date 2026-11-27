package com.morpho.compose.nativeui

import com.morpho.core.parser.LayoutNode

/**
 * Platform-free description of what the native Compose renderer draws.
 * Kept separate from Compose so the mapping can be unit tested on the JVM.
 */
public sealed interface NativeSpec {
    public val paddingDp: Float

    public data class Column(val children: List<NativeSpec>, override val paddingDp: Float = 0f) : NativeSpec
    public data class Row(val children: List<NativeSpec>, override val paddingDp: Float = 0f) : NativeSpec
    public data class Box(val children: List<NativeSpec>, override val paddingDp: Float = 0f) : NativeSpec
    public data class Scroll(val child: NativeSpec, override val paddingDp: Float = 0f) : NativeSpec
    public data class Text(
        val text: String,
        val sizeSp: Float? = null,
        val colorArgb: Int? = null,
        override val paddingDp: Float = 0f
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

    /** A view type the native renderer does not know. Drawn as nothing; reported via [NativeMapper]. */
    public data class Unsupported(val type: String) : NativeSpec { override val paddingDp: Float = 0f }
}

public object NativeMapper {
    public fun map(node: LayoutNode, onUnsupported: (String) -> Unit = {}): NativeSpec {
        val a = node.attributes.orEmpty()
        val pad = dp(a["padding"])
        fun kids() = node.children.orEmpty().map { map(it, onUnsupported) }
        return when (node.type) {
            "LinearLayout" ->
                if ((a["orientation"] as? String)?.lowercase() == "horizontal") NativeSpec.Row(kids(), pad)
                else NativeSpec.Column(kids(), pad)
            "FrameLayout", "ConstraintLayout", "CardView" -> NativeSpec.Box(kids(), pad)
            "ScrollView", "NestedScrollView" -> NativeSpec.Scroll(NativeSpec.Column(kids()), pad)
            "TextView" -> NativeSpec.Text(
                text = a["text"]?.toString().orEmpty(),
                sizeSp = dp(a["textSize"]).takeIf { it > 0f },
                colorArgb = color(a["textColor"]),
                paddingDp = pad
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

    /** "16", "16dp", "16sp", 16 -> 16f. Anything else -> 0f. */
    internal fun dp(v: Any?): Float {
        if (v is Number) return v.toFloat()
        val s = (v as? String)?.trim()?.lowercase() ?: return 0f
        return s.removeSuffix("dp").removeSuffix("sp").removeSuffix("dip").toFloatOrNull() ?: 0f
    }

    internal fun color(v: Any?): Int? {
        val s = (v as? String)?.trim() ?: return null
        if (!s.startsWith("#")) return null
        return try { android.graphics.Color.parseColor(s) } catch (e: IllegalArgumentException) { null }
    }
}
