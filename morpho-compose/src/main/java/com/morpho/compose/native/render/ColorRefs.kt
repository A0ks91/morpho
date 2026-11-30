package com.morpho.compose.nativeui

import android.content.Context
import android.util.TypedValue

/**
 * Resolves the color forms a layout can carry that need an Android [Context]: `@color/name`, `@android:color/name`,
 * `?attr/name`, `?name` and `?android:attr/name` (theme attributes such as `?attr/colorPrimary`). No reflection: names go
 * through Resources.getIdentifier. A null result means the reference does not resolve to a color (the view keeps its default).
 */
internal object ColorRefs {
    /** True for a value [resolve] understands (not a `#hex` literal, which the mapper reads directly). */
    fun isRef(raw: String?): Boolean = raw != null && (raw.startsWith("@") || raw.startsWith("?")) && !raw.startsWith("@style")

    fun resolve(
        ctx: Context,
        raw: String,
    ): Int? {
        val s = raw.trim()
        return try {
            when {
                s.startsWith("@") -> {
                    // Any package: @color/x, @android:color/x, @com.lib:color/x.
                    val id = com.morpho.core.render.MorphoResources.idOf(ctx, s, "color")
                    if (id == 0) null else ctx.resources.getColor(id, ctx.theme)
                }
                s.startsWith("?") -> {
                    val id = com.morpho.core.render.MorphoResources.attrId(ctx, s)
                    if (id == 0) return null
                    val tv = TypedValue()
                    if (!ctx.theme.resolveAttribute(id, tv, true)) return null
                    if (tv.type in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT) {
                        tv.data
                    } else if (tv.resourceId != 0) {
                        ctx.resources.getColor(tv.resourceId, ctx.theme)
                    } else {
                        null
                    }
                }
                else -> null
            }
        } catch (e: android.content.res.Resources.NotFoundException) {
            null
        }
    }

    /** Maps an Android PorterDuff tintMode name to a Compose blend mode; null for an unknown name. */
    fun blendMode(name: String?): androidx.compose.ui.graphics.BlendMode? =
        when (name?.trim()?.lowercase()) {
            "src_in" -> androidx.compose.ui.graphics.BlendMode.SrcIn
            "src_over" -> androidx.compose.ui.graphics.BlendMode.SrcOver
            "src_atop" -> androidx.compose.ui.graphics.BlendMode.SrcAtop
            "multiply" -> androidx.compose.ui.graphics.BlendMode.Modulate
            "screen" -> androidx.compose.ui.graphics.BlendMode.Screen
            "add" -> androidx.compose.ui.graphics.BlendMode.Plus
            else -> null
        }
}

/** The colours of a spec's `tints` map, resolved once per spec and configuration; roles without a colour are absent. */
@androidx.compose.runtime.Composable
internal fun rememberTints(tints: Map<String, String>): Map<String, androidx.compose.ui.graphics.Color> {
    if (tints.isEmpty()) return emptyMap()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    return androidx.compose.runtime.remember(tints, config) {
        buildMap {
            for ((role, raw) in tints) {
                val argb = NativeMapper.color(raw) ?: ColorRefs.resolve(ctx, raw)
                if (argb != null) put(role, androidx.compose.ui.graphics.Color(argb))
            }
        }
    }
}

/** Test access to [ColorRefs] (the object itself is internal to the module). */
@com.morpho.annot.MorphoInternalApi
public object ColorRefsForTest {
    public fun resolve(
        ctx: Context,
        raw: String,
    ): Int? = ColorRefs.resolve(ctx, raw)

    public fun blendMode(name: String?): androidx.compose.ui.graphics.BlendMode? = ColorRefs.blendMode(name)
}
