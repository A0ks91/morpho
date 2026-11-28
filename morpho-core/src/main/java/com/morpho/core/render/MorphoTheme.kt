package com.morpho.core.render

import android.content.Context
import android.content.res.Configuration
import java.util.concurrent.atomic.AtomicReference

/**
 * Design tokens for layouts. A layout writes `"textColor": "@token/primary"`
 * and the value comes from the active theme, light or dark depending on the
 * system night mode when the layout is inflated.
 *
 * Token values are anything ResourceResolver understands: `#RRGGBB`, `12dp`,
 * `@color/x`, plain strings. A token missing from the dark map falls back to
 * the light one.
 */
public class MorphoThemeTokens(
    public val light: Map<String, String>,
    public val dark: Map<String, String> = emptyMap(),
) {
    public fun value(
        name: String,
        night: Boolean,
    ): String? = (if (night) dark[name] else null) ?: light[name]
}

public object MorphoTheme {
    private val tokens = AtomicReference(MorphoThemeTokens(emptyMap()))

    /** Replaces the active theme. Layouts inflated afterwards use it. */
    public fun set(theme: MorphoThemeTokens) {
        tokens.set(theme)
    }

    public fun current(): MorphoThemeTokens = tokens.get()

    public fun resolveToken(
        context: Context,
        name: String,
    ): Any? {
        val night =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val raw = tokens.get().value(name, night) ?: return null
        // A token may not point at another token (avoids cycles).
        if (raw.trim().startsWith("@token/")) return null
        return ResourceResolver.resolve(context, raw)
    }
}
