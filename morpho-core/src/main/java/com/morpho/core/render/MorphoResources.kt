package com.morpho.core.render

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat

/**
 * Maps a resource reference to its id. Replace the default when the app finds resources some
 * other way (a generated lookup table, a resource library, dynamic feature modules).
 *
 * @return the resource id, or 0 when [name] of [type] does not exist.
 */
public fun interface ResourceLookup {
    public fun id(
        context: Context,
        type: String,
        name: String,
    ): Int
}

/**
 * Resolves `@type/name` and `@android:type/name` references used by layouts for drawables,
 * animations and styles. Colors, strings, dimensions, integers and booleans go through the
 * same lookup in [ResourceResolver].
 */
public object MorphoResources {
    private val default =
        ResourceLookup { context, type, name ->
            context.resources.getIdentifier(name, type, context.packageName)
        }

    /** The active lookup. Set it once at startup, before layouts are inflated. */
    @Volatile
    public var lookup: ResourceLookup = default
        set(value) {
            field = value
            ResourceResolver.clearCache()
        }

    /** Restores the default `getIdentifier` based lookup. */
    public fun resetLookup() {
        lookup = default
    }

    /** A parsed `@[package:]type/name` reference. */
    public class Ref(
        public val pkg: String?,
        public val type: String,
        public val name: String,
    )

    public fun parse(value: String): Ref? {
        val v = value.trim()
        if (!v.startsWith("@")) return null
        val slash = v.indexOf('/', 1)
        if (slash < 2 || slash == v.length - 1) return null
        val head = v.substring(1, slash)
        val colon = head.indexOf(':')
        val pkg = if (colon >= 0) head.substring(0, colon) else null
        val type = if (colon >= 0) head.substring(colon + 1) else head
        if (type.isEmpty()) return null
        return Ref(pkg, type, v.substring(slash + 1))
    }

    /** Resource id for [value], or 0. `@android:` references always use the framework package. */
    public fun idOf(
        context: Context,
        value: String,
        expectedType: String? = null,
    ): Int {
        val ref = parse(value) ?: return 0
        if (expectedType != null && ref.type != expectedType) return 0
        if (ref.pkg == "android") return context.resources.getIdentifier(ref.name, ref.type, "android")
        return lookup.id(context, ref.type, ref.name)
    }

    /** A fresh [Drawable] for a `@drawable/` or `@mipmap/` reference. Never cached: drawables carry state. */
    public fun drawable(
        context: Context,
        value: String,
    ): Drawable? {
        val id = idOf(context, value, "drawable").takeIf { it != 0 } ?: idOf(context, value, "mipmap")
        return if (id != 0) ContextCompat.getDrawable(context, id) else null
    }
}
