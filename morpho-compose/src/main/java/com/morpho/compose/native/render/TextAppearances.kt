package com.morpho.compose.nativeui

import android.annotation.SuppressLint
import androidx.compose.ui.Modifier
import android.content.Context
import android.util.TypedValue

/** What a `textAppearance` style sets; a null or false field means the style leaves it alone. */
internal data class ResolvedAppearance(
    val sizeSp: Float? = null,
    val colorArgb: Int? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val fontFamily: String = "",
    val allCaps: Boolean = false,
    val letterSpacing: Float = 0f,
)

/**
 * Reads a `textAppearance` the way a TextView does: the style is applied with the public
 * [Context.obtainStyledAttributes], so parents of the style and theme references resolve through Android. The forms are
 * `@style/Name`, `@android:style/Name`, `?attr/name` and `?android:attr/name` (an attr whose value is a style).
 */
internal object TextAppearances {
    private val ATTRS =
        intArrayOf(
            android.R.attr.textSize,
            android.R.attr.textColor,
            android.R.attr.textStyle,
            android.R.attr.fontFamily,
            android.R.attr.textAllCaps,
            android.R.attr.letterSpacing,
        )

    fun styleId(
        ctx: Context,
        raw: String,
    ): Int {
        val s = raw.trim()
        return when {
            s.startsWith("@") -> com.morpho.core.render.MorphoResources.idOf(ctx, s, "style")
            s.startsWith("?") -> {
                val id = com.morpho.core.render.MorphoResources.attrId(ctx, s)
                val tv = TypedValue()
                if (id != 0 && ctx.theme.resolveAttribute(id, tv, true)) tv.resourceId else 0
            }
            else -> 0
        }
    }

    // ATTRS is a hand-built array of android.R.attr ids, not an R.styleable constant: obtainStyledAttributes
    // accepts any attribute ids, and the literal indices below index into that array.
    @SuppressLint("ResourceType")
    fun resolve(
        ctx: Context,
        raw: String,
    ): ResolvedAppearance? {
        if (raw.isBlank()) return null
        val id = styleId(ctx, raw)
        if (id == 0) return null
        val ta = ctx.obtainStyledAttributes(id, ATTRS)
        try {
            val dm = ctx.resources.displayMetrics
            val scale = dm.density * ctx.resources.configuration.fontScale
            val sizePx = ta.getDimension(0, -1f)
            val style = ta.getInt(2, 0)
            return ResolvedAppearance(
                sizeSp = if (sizePx > 0f && scale > 0f) sizePx / scale else null,
                colorArgb = ta.getColorStateList(1)?.defaultColor,
                bold = style and 1 != 0,
                italic = style and 2 != 0,
                fontFamily = ta.getString(3)?.trim().orEmpty(),
                allCaps = ta.hasValue(4) && ta.getBoolean(4, false),
                letterSpacing = if (ta.hasValue(5)) ta.getFloat(5, 0f) else 0f,
            )
        } finally {
            ta.recycle()
        }
    }
}

/** The spec with the style's values filled in where the layout set nothing itself (an attr on the view wins over its textAppearance). */
@androidx.compose.runtime.Composable
internal fun withAppearance(spec: NativeSpec.Text): NativeSpec.Text {
    if (spec.textAppearance.isEmpty()) return spec
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    return androidx.compose.runtime.remember(spec, config) {
        val r = TextAppearances.resolve(ctx, spec.textAppearance) ?: return@remember spec
        spec.copy(
            sizeSp = spec.sizeSp ?: r.sizeSp,
            colorArgb = spec.colorArgb ?: r.colorArgb,
            bold = spec.bold || r.bold,
            italic = spec.italic || r.italic,
            fontFamily = spec.fontFamily.ifEmpty { r.fontFamily },
            allCaps = spec.allCaps || r.allCaps,
            letterSpacing = if (spec.letterSpacing != 0f) spec.letterSpacing else r.letterSpacing,
        )
    }
}

/** The `android:color` a style sets (as `itemActiveIndicatorStyle` does), or null. */
internal fun styleColor(
    ctx: Context,
    raw: String,
): Int? {
    val id = TextAppearances.styleId(ctx, raw)
    if (id == 0) return null
    val ta = ctx.obtainStyledAttributes(id, intArrayOf(android.R.attr.color))
    try {
        return ta.getColorStateList(0)?.defaultColor
    } finally {
        ta.recycle()
    }
}

/** The text style a `*TextAppearance` adds to the current one; null when there is none or it does not resolve. */
@androidx.compose.runtime.Composable
internal fun rememberAppearanceStyle(raw: String?): androidx.compose.ui.text.TextStyle? {
    if (raw.isNullOrEmpty()) return null
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    return androidx.compose.runtime.remember(raw, config) {
        val r = TextAppearances.resolve(ctx, raw) ?: return@remember null
        androidx.compose.ui.text.TextStyle(
            fontSize = r.sizeSp?.let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            color = r.colorArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: androidx.compose.ui.graphics.Color.Unspecified,
            fontWeight = if (r.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
            fontStyle = if (r.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
            fontFamily = if (r.fontFamily.isNotEmpty()) fontFamilyFor(ctx, r.fontFamily) else null,
            letterSpacing = if (r.letterSpacing != 0f) androidx.compose.ui.unit.TextUnit(r.letterSpacing, androidx.compose.ui.unit.TextUnitType.Em) else androidx.compose.ui.unit.TextUnit.Unspecified,
        )
    }
}

/** A Text whose style is the current one plus the part's `*TextAppearance`; [color] (an explicit colour attr) wins over the style's. */
@androidx.compose.runtime.Composable
internal fun AppearText(
    text: String,
    appearance: String?,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    base: androidx.compose.ui.text.TextStyle? = null,
    maxLines: Int = Int.MAX_VALUE,
    bold: Boolean = false,
    onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
) {
    val extra = rememberAppearanceStyle(appearance)
    val start = base ?: androidx.compose.material3.LocalTextStyle.current
    androidx.compose.material3.Text(text, modifier = modifier, color = color, maxLines = maxLines, onTextLayout = onTextLayout ?: {}, style = (if (extra != null) start.merge(extra) else start).let { if (bold) it.merge(androidx.compose.ui.text.TextStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) else it })
}

/** Test access to [TextAppearances]. */
@com.morpho.annot.MorphoInternalApi
public object TextAppearancesForTest {
    public data class Result(val sizeSp: Float?, val colorArgb: Int?, val bold: Boolean, val italic: Boolean, val allCaps: Boolean)

    public fun resolve(
        ctx: Context,
        raw: String,
    ): Result? = TextAppearances.resolve(ctx, raw)?.let { Result(it.sizeSp, it.colorArgb, it.bold, it.italic, it.allCaps) }
}
