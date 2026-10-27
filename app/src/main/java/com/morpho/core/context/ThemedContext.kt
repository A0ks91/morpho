package com.morpho.core.context

import android.content.Context
import android.view.ContextThemeWrapper

/**
 * Thread-safe singleton that caches a themed [Context] for Morpho view creation.
 *
 * When Morpho inflates views, each adapter's `createView(context)` is called with a base
 * context. If this base context doesn't carry the app's full theme (e.g. Material theme),
 * components like `MaterialButton` fall back to unstyled defaults.
 *
 * This singleton wraps the base context once with [ContextThemeWrapper] using the app's
 * theme resource ID, and caches the result. All subsequent view creation calls use this
 * cached themed context, ensuring every view picks up the correct theme with zero
 * per-inflation overhead.
 *
 * ## Thread Safety
 * The themed context is set once during initialization via [set] and read via [get].
 * After initialization, the context is effectively immutable and safe for concurrent reads.
 *
 * ## Lifecycle
 * - [set] is called once during [com.morpho.api.Morpho.initialize] or [com.morpho.api.Morpho.setTheme]
 * - [get] is called on every view creation (hot path)
 * - [clear] is called during [com.morpho.api.Morpho.destroy]
 *
 * @see com.morpho.api.Morpho
 * @see ContextThemeWrapper
 */
object ThemedContext {

    /**
     * The cached themed context. Set once during initialization, read on every view creation.
     * Uses `@Volatile` to ensure visibility across threads after the one-time write.
     */
    @Volatile
    private var themedContext: Context? = null

    /**
     * The theme resource ID used to create the themed context. Used for re-wrapping
     * when the developer calls [com.morpho.api.Morpho.setTheme].
     */
    @Volatile
    private var themeResId: Int = 0

    /**
     * Sets the themed context using the given [context] and optional [themeResId].
     *
     * If [themeResId] is 0 (default), the context is used as-is (assumed to already
     * carry the desired theme). If a non-zero [themeResId] is provided, a
     * [ContextThemeWrapper] is created that overlays the specified theme on top of
     * the base context.
     *
     * This method is idempotent — calling it multiple times replaces the cached context.
     *
     * @param context The base context (typically the Application or Activity context).
     * @param themeResId The theme resource ID to apply. Pass 0 to use the context as-is.
     */
    fun set(context: Context, themeResId: Int = 0) {
        themedContext = if (themeResId != 0) {
            ContextThemeWrapper(context.applicationContext, themeResId)
        } else {
            context.applicationContext
        }
        this.themeResId = themeResId
    }

    /**
     * Returns the cached themed context, or the given [fallback] if no themed context
     * has been set yet.
     *
     * This is the hot-path method called on every view creation. The `@Volatile` read
     * ensures the latest value is visible without synchronization overhead.
     *
     * @param fallback The context to use if no themed context has been set.
     * @return The cached themed context, or [fallback].
     */
    @JvmStatic
    fun get(fallback: Context): Context = themedContext ?: fallback

    /**
     * Returns the cached themed context, or `null` if none has been set.
     *
     * @return The cached themed context, or `null`.
     */
    @JvmStatic
    fun getOrNull(): Context? = themedContext

    /**
     * Returns the theme resource ID used to create the themed context.
     *
     * @return The theme resource ID, or 0 if no theme was explicitly set.
     */
    @JvmStatic
    fun getThemeResId(): Int = themeResId

    /**
     * Clears the cached themed context and resets the theme resource ID.
     *
     * Called during [com.morpho.api.Morpho.destroy] to release the cached context.
     * After calling this, [get] will return the fallback context until [set] is called again.
     */
    @JvmStatic
    fun clear() {
        themedContext = null
        themeResId = 0
    }
}
