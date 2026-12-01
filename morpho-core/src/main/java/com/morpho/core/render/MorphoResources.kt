package com.morpho.core.render
import android.annotation.SuppressLint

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
// Name-based resource lookup is the documented fallback behind the build-time ResourceTable fast path; layouts name resources as strings.
@SuppressLint("DiscouragedApi")
public object MorphoResources {
    private val default =
        ResourceLookup { context, type, name ->
            if (strict) 0 else context.resources.getIdentifier(name, type, context.packageName)
        }

    /** The build-time table, or null. See [register]. */
    @Volatile
    private var table: com.morpho.core.resource.ResourceTable? = null

    /**
     * When true, `Resources.getIdentifier` is never called: names come from the registered table (app and all
     * libraries) and from the built-in `@android:` ids. A name that is in neither gives 0. Default false.
     */
    @Volatile
    public var strict: Boolean = false
        set(value) {
            field = value
            idCache.clear()
            ResourceResolver.clearCache()
        }

    /**
     * Registers the table the Gradle plugin generated from the app's R.txt (the generated `MorphoResources.table`).
     * It is checked first, so ids of the app and of every library come from one hash read.
     */
    public fun register(table: com.morpho.core.resource.ResourceTable?) {
        this.table = table
        idCache.clear()
        ResourceResolver.clearCache()
    }

    /** The active lookup. Set it once at startup, before layouts are inflated. */
    @Volatile
    public var lookup: ResourceLookup = default
        set(value) {
            field = value
            idCache.clear()
            ResourceResolver.clearCache()
        }

    /** Restores the default `getIdentifier` based lookup. */
    public fun resetLookup() {
        lookup = default
        table = null
        strict = false
        idCache.clear()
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

    // Ids are stable for a given Resources, so a reference is looked up once. Misses are not cached
    // (a dynamic feature may add the resource later). The key carries the app package.
    private val idCache = java.util.concurrent.ConcurrentHashMap<String, Int>(64)

    /**
     * Resource id for [value], or 0. Works for any package: `@android:`, a library
     * (`@com.google.android.material:drawable/x`), another app package, or no package at all.
     * An explicit package is tried first, then the app's own package, because library resources
     * are merged into the app package at build time. [lookup] is the last step so a custom table still wins
     * for names no package knows.
     */
    public fun idOf(
        context: Context,
        value: String,
        expectedType: String? = null,
    ): Int {
        val ref = parse(value) ?: return 0
        if (expectedType != null && ref.type != expectedType) return 0
        return idOf(context, ref)
    }

    private fun idOf(
        context: Context,
        ref: Ref,
    ): Int {
        val appPkg = context.packageName
        val key = "$appPkg|${ref.pkg}|${ref.type}|${ref.name}"
        idCache[key]?.let { return it }
        val res = context.resources
        var id = 0
        val pkg = ref.pkg
        if (pkg == "android") {
            id = table?.id("android:" + ref.type, ref.name) ?: 0
            if (id == 0) id = com.morpho.core.resource.AndroidResourceIds.id(ref.type, ref.name)
            if (id == 0 && !strict) id = res.getIdentifier(ref.name, ref.type, "android")
        } else {
            // R.txt merges the app and every library into one namespace, so the package only matters as a hint.
            id = table?.id(ref.type, ref.name) ?: 0
            if (id == 0 && !strict && pkg != null) {
                id = res.getIdentifier(ref.name, ref.type, pkg)
                if (id == 0 && pkg != appPkg) id = res.getIdentifier(ref.name, ref.type, appPkg)
            }
            if (id == 0) id = lookup.id(context, ref.type, ref.name)
        }
        if (id != 0 && idCache.size < 512) idCache[key] = id
        return id
    }

    /** Id of a theme attribute from `?attr/name`, `?android:attr/name`, `?pkg:name` or `?name`, or 0. */
    public fun attrId(
        context: Context,
        value: String,
    ): Int {
        val v = value.trim()
        if (v.length < 2 || v[0] != '?') return 0
        var body = v.substring(1)
        val slash = body.indexOf('/')
        var pkg: String? = null
        if (slash >= 0) {
            val head = body.substring(0, slash)
            if (head.substringAfter(':') != "attr") return 0
            if (head.contains(':')) pkg = head.substringBefore(':')
            body = body.substring(slash + 1)
        } else if (body.contains(':')) {
            pkg = body.substringBefore(':')
            body = body.substringAfter(':')
        }
        if (body.isEmpty()) return 0
        return idOf(context, Ref(pkg, "attr", body))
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
