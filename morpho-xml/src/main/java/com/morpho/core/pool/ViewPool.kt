package com.morpho.core.pool

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.ViewFactoryRegistry
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

public object ViewPool {
    // Use a simpler, faster pool structure - array-based with atomic operations where possible
    private val typePool = ConcurrentHashMap<String, TypePoolEntry>()

    // Persistent views - use simple HashMap since access is typically single-threaded (UI thread)
    // Guarded by persistentLock: acquire/release can be called from background prefetch threads too.
    private val persistentLock = Any()
    private val persistentPool = mutableMapOf<String, View>()

    // Track persistent view identities for O(1) lookup
    private val persistentViews = mutableSetOf<View>()

    @Volatile private var defaultPoolSize = 5

    @Volatile private var maxPoolSize = 128

    /** True once the app set a pool size itself; otherwise released views are kept up to [maxPoolSize]
     *  per type so reopening a big screen reuses every view (measured: warm inflate 0.35 ms vs 5 to 12 ms). */
    @Volatile private var sizeConfigured = false

    private fun retainCapacity(): Int = if (sizeConfigured) defaultPoolSize else maxPoolSize

    @Volatile private var enableWarmup = true

    @Volatile private var enableMetrics = false

    // Simplified pool entry - just an array with head/tail indices
    private class TypePoolEntry(
        val maxSize: Int,
        val views: Array<View?>, // Circular buffer
    ) {
        var head = 0
        var count = 0

        @Synchronized fun offer(view: View): Boolean {
            if (count >= maxSize) return false
            views[(head + count) % maxSize] = view
            count++
            return true
        }

        @Synchronized fun poll(): View? {
            if (count == 0) return null
            val view = views[head]
            views[head] = null
            head = (head + 1) % maxSize
            count--
            return view
        }

        @Synchronized fun size(): Int = count

        /** Takes the oldest view usable for [owner]; views built for another Activity are dropped, they carry its theme and would keep it alive. */
        @Synchronized fun pollFor(owner: Context): View? {
            while (count > 0) {
                val v = poll() ?: return null
                val o = ownerOf(v.context)
                // Views made with the application context (warmup) hold no Activity and stay shareable.
                if (o === owner || o !is android.app.Activity) return v
            }
            return null
        }

        /** Removes every view built for [owner]. */
        @Synchronized fun removeOwnedBy(owner: Context) {
            val keep = ArrayList<View>(count)
            while (count > 0) poll()?.let { if (ownerOf(it.context) !== owner) keep.add(it) }
            head = 0
            for (v in keep) offer(v)
        }
    }

    public data class PoolMetrics(
        val hits: AtomicInteger = AtomicInteger(0),
        val misses: AtomicInteger = AtomicInteger(0),
        val evictions: AtomicInteger = AtomicInteger(0),
    )

    private val metrics = PoolMetrics()

    public var poolSize: Int
        get() = defaultPoolSize
        set(value) {
            defaultPoolSize = value.coerceIn(1, maxPoolSize)
            sizeConfigured = true
        }

    public var maxSize: Int
        get() = maxPoolSize
        set(value) {
            maxPoolSize = value.coerceAtLeast(1)
        }

    public var warmupEnabled: Boolean
        get() = enableWarmup
        set(value) {
            enableWarmup = value
        }

    public var metricsEnabled: Boolean
        get() = enableMetrics
        set(value) {
            enableMetrics = value
        }

    public fun configure(config: PoolConfig) {
        defaultPoolSize = config.defaultSize.coerceIn(1, config.maxSize)
        sizeConfigured = true
        maxPoolSize = config.maxSize
        enableWarmup = config.enableWarmup
    }

    public fun getConfig(): PoolConfig = PoolConfig(defaultPoolSize, maxPoolSize, enableWarmup)

    public fun warmup(
        context: Context,
        types: List<String>,
        size: Int = defaultPoolSize,
    ) {
        if (!enableWarmup) return
        val clampedSize = size.coerceAtMost(maxPoolSize)
        types.forEach { type ->
            val entry = typePool.getOrPut(type) { maxOf(retainCapacity(), clampedSize).let { TypePoolEntry(it, Array(it) { null }) } }
            val adapter = ViewFactoryRegistry.getAdapterOrFallback(type)
            adapter?.let { a ->
                val toCreate = minOf(clampedSize, entry.maxSize) - entry.count
                if (toCreate > 0) {
                    repeat(toCreate) { if (!entry.offer(fresh(a.createView(context), 0))) return@repeat }
                }
            }
        }
    }

    public fun warmupFromBlueprints(
        context: Context,
        blueprints: Map<String, ViewBlueprint>,
        countPerType: Int = 2,
    ) {
        if (!enableWarmup) return
        val typeCounts = mutableMapOf<String, Int>()
        for (bp in blueprints.values) {
            typeCounts.merge(bp.type, 1) { a, b -> a + b }
            val flat = flattenChildren(bp)
            for (i in flat.indices) {
                typeCounts.merge(flat[i].type, 1) { a, b -> a + b }
            }
        }
        for ((type, freq) in typeCounts) {
            val needed = (countPerType * freq).coerceIn(1, maxPoolSize)
            val entry = typePool.getOrPut(type) { maxOf(retainCapacity(), needed).let { TypePoolEntry(it, Array(it) { null }) } }
            val adapter = ViewFactoryRegistry.getAdapterOrFallback(type)
            adapter?.let { a ->
                val toCreate = (minOf(needed, entry.maxSize) - entry.count).coerceAtLeast(0)
                if (toCreate > 0) {
                    repeat(toCreate) { if (!entry.offer(fresh(a.createView(context), 0))) return@repeat }
                }
            }
        }
    }

    private fun flattenChildren(bp: ViewBlueprint): List<ViewBlueprint> {
        val result = mutableListOf<ViewBlueprint>()
        val children = bp.children
        for (i in children.indices) {
            val child = children[i]
            result.add(child)
            result.addAll(flattenChildren(child))
        }
        return result
    }

    /**
     * Turns reuse off: acquire always constructs and release drops the view. Only a measurement switch, so the cost of
     * the pool itself can be priced against constructing every view.
     */
    @com.morpho.annot.MorphoInternalApi
    @JvmField public var reuseDisabled: Boolean = false

    public fun acquire(
        context: Context,
        type: String,
        id: String? = null,
        isPersistent: Boolean = false,
        baselineIndex: Int = -1,
        childCount: Int = 0,
        overlay: Int = 0,
        adapter: com.morpho.view.adapter.ViewAdapter<View>? = null,
    ): View {
        val owner = ownerOf(context)
        if (!reuseDisabled && isPersistent && id != null) {
            synchronized(persistentLock) { persistentPool[id] }?.takeIf { ownerOf(it.context).let { o -> o === owner || o !is android.app.Activity } }?.let {
                (it.parent as? ViewGroup)?.removeView(it)
                metrics.hits.incrementAndGet()
                return it
            }
        }

        // A layout that sets baselineAlignedChildIndex reuses a view that already holds exactly that index.
        // A construction-time overlay (see ViewAdapter.constructionOverlay) gets its own pool, so reuse never mixes values.
        val base = if (overlay != 0) "$type~o$overlay" else type
        var view: View? = null
        if (!reuseDisabled && baselineIndex in 0 until childCount) {
            view = typePool[com.morpho.view.adapter.PostChildrenAttrs.poolKey(base, baselineIndex)]?.pollFor(owner)
        }
        if (view == null && !reuseDisabled) view = typePool[base]?.pollFor(owner)

        if (view != null) {
            metrics.hits.incrementAndGet()
            return view
        }

        metrics.misses.incrementAndGet()
        val createdView =
            (adapter ?: ViewFactoryRegistry.getAdapterOrFallback(type))
                ?.createView(if (overlay != 0) android.view.ContextThemeWrapper(context, overlay) else context)
                ?.also { if (overlay != 0) it.setTag(OVERLAY_TAG, overlay) }
                ?.let { fresh(it, overlay) }
                ?: throw com.morpho.core.error.MorphoInflateException("No adapter registered for this view type", null, com.morpho.core.error.ErrorContext(viewType = type), com.morpho.core.error.MorphoException.Code.INFLATE_NO_ADAPTER)

        // If persistent, store in persistent pool
        if (isPersistent && id != null) {
            synchronized(persistentLock) {
                persistentPool[id] = createdView
                persistentViews.add(createdView)
            }
        }

        return createdView
    }

    public fun release(
        type: String,
        view: View,
    ) {
        if (reuseDisabled) return
        if (synchronized(persistentLock) { persistentViews.contains(view) }) return

        // Detach first: a pooled view that still has a parent corrupts both
        // the old hierarchy and the next acquire (review round 1 #11).
        (view.parent as? ViewGroup)?.removeView(view)

        if (com.morpho.view.adapter.PostChildrenAttrs.isUnpoolable(view)) return

        // Reset view state before returning to pool
        reset(view)

        // A view that took baselineAlignedChildIndex cannot be reset (Android has no way back), so it is pooled under that exact index.
        val held = com.morpho.view.adapter.PostChildrenAttrs.heldIndex(view)
        val ov = view.getTag(OVERLAY_TAG) as? Int ?: 0
        val base = if (ov != 0) "$type~o$ov" else type
        val key = if (held >= 0) com.morpho.view.adapter.PostChildrenAttrs.poolKey(base, held) else base
        val entry = typePool.getOrPut(key) { retainCapacity().let { TypePoolEntry(it, Array(it) { null }) } }
        if (!entry.offer(view)) {
            if (enableMetrics) metrics.evictions.incrementAndGet()
        }
    }

    public fun putPersistent(
        id: String,
        view: View,
    ) {
        synchronized(persistentLock) {
            persistentPool[id] = view
            persistentViews.add(view)
        }
    }

    public fun removePersistent(id: String): View? =
        synchronized(persistentLock) {
            val view = persistentPool.remove(id)
            view?.let { persistentViews.remove(it) }
            view
        }

    public fun getMetrics(): PoolMetricsSnapshot {
        val totalViews = typePool.values.sumOf { it.count }
        val hits = metrics.hits.get()
        val misses = metrics.misses.get()
        val hitRate =
            if (hits + misses > 0) {
                hits.toFloat() / (hits + misses)
            } else {
                0f
            }
        return PoolMetricsSnapshot(
            hits = hits,
            misses = misses,
            evictions = metrics.evictions.get(),
            totalPooledViews = totalViews,
            poolTypes = typePool.size,
            hitRate = hitRate,
        )
    }

    public fun resetMetrics() {
        metrics.hits.set(0)
        metrics.misses.set(0)
        metrics.evictions.set(0)
    }

    /** What a fresh view came with (theme background and tint), so a reset can put it back instead of leaving the view bare. */
    private class OriginalLook(
        val background: android.graphics.drawable.Drawable,
        val tint: android.content.res.ColorStateList?,
    )

    private val recyclerReset by lazy { com.morpho.view.adapter.RecyclerViewAdapter() }

    private fun fresh(
        view: View,
        overlay: Int,
    ): View {
        // The background is the view's own drawable, so it stays per view; everything else a fresh view came with is
        // the same for every instance of that class built by the same context, so one record serves them all. This
        // only runs on a pool miss, so it is cold-start work, never per-inflate work.
        view.background?.let { view.setTag(ORIGINAL_LOOK_TAG, OriginalLook(it, view.backgroundTintList)) }
        if (view is android.widget.TextView) view.setTag(TEXT_DEFAULTS_TAG, textDefaultsFor(view, overlay))
        when (view) {
            is android.widget.RatingBar -> view.setTag(WIDGET_DEFAULTS_TAG, widgetDefaultsFor(view, overlay) { RatingDefaults(view) })
            is android.widget.ProgressBar -> view.setTag(WIDGET_DEFAULTS_TAG, widgetDefaultsFor(view, overlay) { ProgressDefaults(view) })
            is android.widget.ImageView -> view.setTag(WIDGET_DEFAULTS_TAG, widgetDefaultsFor(view, overlay) { ImageDefaults(view) })
        }
        @Suppress("UNCHECKED_CAST")
        (com.morpho.core.view.ViewFactoryRegistry.getAdapterByView(view) as? com.morpho.view.adapter.ViewAdapter<View>)
            ?.captureDefaults(view)
        return view
    }

    /**
     * What makes two fresh views of the same kind identical: the class, the context that themed them (one context
     * per style id, cached by the inflator) and the construction overlay they were built under.
     */
    private class DefaultsKey(
        val cls: Class<*>,
        val context: android.content.Context,
        val overlay: Int,
    ) {
        override fun equals(other: Any?): Boolean =
            other is DefaultsKey && other.cls === cls && other.context === context && other.overlay == overlay

        override fun hashCode(): Int = (cls.hashCode() * 31 + System.identityHashCode(context)) * 31 + overlay
    }

    private val textDefaults = java.util.concurrent.ConcurrentHashMap<DefaultsKey, TextDefaults>()
    private val widgetDefaults = java.util.concurrent.ConcurrentHashMap<DefaultsKey, WidgetDefaults>()

    private fun textDefaultsFor(
        view: android.widget.TextView,
        overlay: Int,
    ): TextDefaults {
        val key = DefaultsKey(view.javaClass, view.context, overlay)
        textDefaults[key]?.let { return it }
        val made = TextDefaults(view)
        return textDefaults.putIfAbsent(key, made) ?: made
    }

    private fun widgetDefaultsFor(
        view: View,
        overlay: Int,
        make: () -> WidgetDefaults,
    ): WidgetDefaults {
        val key = DefaultsKey(view.javaClass, view.context, overlay)
        widgetDefaults[key]?.let { return it }
        val made = make()
        return widgetDefaults.putIfAbsent(key, made) ?: made
    }

    private interface WidgetDefaults { fun restore(v: View) }

    /** Progress bar settings a fresh view came with; a recycled bar goes back to them. */
    private class ProgressDefaults(v: android.widget.ProgressBar) : WidgetDefaults {
        val max = v.max
        val indeterminate = v.isIndeterminate
        override fun restore(v: View) {
            val p = v as android.widget.ProgressBar
            if (p.isIndeterminate != indeterminate) p.isIndeterminate = indeterminate
            if (p.max != max) p.max = max
            if (p.progress != 0) p.progress = 0
            if (p.secondaryProgress != 0) p.secondaryProgress = 0
        }
    }

    /** Rating bar settings a fresh view came with. */
    private class RatingDefaults(v: android.widget.RatingBar) : WidgetDefaults {
        val stars = v.numStars
        val step = v.stepSize
        val indicator = v.isIndicator
        override fun restore(v: View) {
            val r = v as android.widget.RatingBar
            if (r.numStars != stars) r.numStars = stars
            r.stepSize = step
            if (r.isIndicator != indicator) r.setIsIndicator(indicator)
            if (r.rating != 0f) r.rating = 0f
        }
    }

    /** Image view settings a fresh view came with. */
    private class ImageDefaults(v: android.widget.ImageView) : WidgetDefaults {
        val scale = v.scaleType
        val adjust = v.adjustViewBounds
        val maxW = v.maxWidth
        val maxH = v.maxHeight
        override fun restore(v: View) {
            val i = v as android.widget.ImageView
            if (i.scaleType != scale) i.scaleType = scale
            if (i.adjustViewBounds != adjust) i.adjustViewBounds = adjust
            if (i.maxWidth != maxW) i.maxWidth = maxW
            if (i.maxHeight != maxH) i.maxHeight = maxH
        }
    }

    /**
     * The text settings a TextView came with. A recycled view goes back to them, so `maxLines`, `hint`, a length
     * limit, spacing and the like from one layout never show up in the next one. Only values that differ are set.
     */
    private class TextDefaults(
        v: android.widget.TextView,
    ) {
        val inputType = v.inputType
        val maxLines = v.maxLines
        val minLines = v.minLines
        val ellipsize = v.ellipsize
        val letterSpacing = v.letterSpacing
        val scaleX = v.textScaleX
        val lineExtra = v.lineSpacingExtra
        val lineMult = v.lineSpacingMultiplier
        val sizePx = v.textSize
        val colors = v.textColors
        val hintColors = v.hintTextColors
        val linkColors = v.linkTextColors
        val typeface = v.typeface
        val shadowRadius = v.shadowRadius
        val shadowDx = v.shadowDx
        val shadowDy = v.shadowDy
        val shadowColor = v.shadowColor
        val filters: Array<android.text.InputFilter> = v.filters
        val imeOptions = v.imeOptions
        val autoLink = v.autoLinkMask
        val cursor = v.isCursorVisible
        val caps = if (android.os.Build.VERSION.SDK_INT >= 28) v.isAllCaps else false

        fun restore(v: android.widget.TextView) {
            if (v.inputType != inputType) v.inputType = inputType
            v.hint = null
            if (v.maxLines != maxLines) v.maxLines = maxLines
            if (v.minLines != minLines) v.minLines = minLines
            if (v.ellipsize != ellipsize) v.ellipsize = ellipsize
            if (v.letterSpacing != letterSpacing) v.letterSpacing = letterSpacing
            if (v.textScaleX != scaleX) v.textScaleX = scaleX
            if (v.lineSpacingExtra != lineExtra || v.lineSpacingMultiplier != lineMult) v.setLineSpacing(lineExtra, lineMult)
            if (v.textSize != sizePx) v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sizePx)
            if (v.textColors !== colors) v.setTextColor(colors)
            if (v.hintTextColors !== hintColors) v.setHintTextColor(hintColors)
            if (v.linkTextColors !== linkColors) v.setLinkTextColor(linkColors)
            if (v.typeface !== typeface) v.typeface = typeface
            if (v.shadowRadius != shadowRadius || v.shadowDx != shadowDx || v.shadowDy != shadowDy || v.shadowColor != shadowColor) {
                v.setShadowLayer(shadowRadius, shadowDx, shadowDy, shadowColor)
            }
            if (!v.filters.contentEquals(filters)) v.filters = filters
            if (v.imeOptions != imeOptions) v.imeOptions = imeOptions
            if (v.autoLinkMask != autoLink) v.autoLinkMask = autoLink
            if (v.isCursorVisible != cursor) v.isCursorVisible = cursor
            if (android.os.Build.VERSION.SDK_INT >= 28 && v.isAllCaps != caps) v.isAllCaps = caps
        }
    }

    private fun restoreBackground(view: View) {
        val look = view.getTag(ORIGINAL_LOOK_TAG) as? OriginalLook
        if (look == null) {
            view.background = null
            return
        }
        if (view.background !== look.background) {
            val copy =
                look.background.constantState
                    ?.newDrawable(view.resources)
                    ?.mutate()
            view.background = copy ?: look.background
            // setBackground on a Material view may carry the old tint; the fresh copy starts clean.
            view.setTag(ORIGINAL_LOOK_TAG, OriginalLook(view.background, look.tint))
        }
        if (view.backgroundTintList !== look.tint) view.backgroundTintList = look.tint
        view.background?.jumpToCurrentState()
    }

    public fun reset(view: View) {
        // Full reset (review round 1 #11): a recycled view must not keep a
        // stale click listener (ghost taps), text, padding or background from
        // the layout it came from.
        view.tag = null
        // Values set with MorphoView.set belong to the screen the view came from (checked first: setTag(null) would allocate).
        if (view.getTag(com.morpho.control.MorphoView.KEY_OVERRIDES) != null) view.setTag(com.morpho.control.MorphoView.KEY_OVERRIDES, null)
        com.morpho.core.inflate.MorphoTags
            .clear(view)
        // First: some Material setters (MaterialButton.setCheckable) do nothing once the background is cleared below.
        com.morpho.view.adapter.FamilyAttrs
            .restore(view)
        // An AdapterView (Spinner, ListView, GridView) throws if asked to set a click listener, even null.
        if (view !is android.widget.AdapterView<*>) view.setOnClickListener(null)
        view.isClickable = false
        view.setOnLongClickListener(null)
        view.isLongClickable = false
        view.setOnFocusChangeListener(null)
        view.setOnTouchListener(null)
        com.morpho.core.interaction.InteractionController
            .scrub(view)
        restoreBackground(view)
        view.setPadding(0, 0, 0, 0)
        view.layoutDirection = View.LAYOUT_DIRECTION_INHERIT
        (view as? android.widget.TextView)?.let {
            it.setCompoundDrawables(null, null, null, null)
            it.compoundDrawablePadding = 0
        }
        view.contentDescription = null
        if (view.nextFocusDownId != View.NO_ID) view.nextFocusDownId = View.NO_ID
        if (view.nextFocusUpId != View.NO_ID) view.nextFocusUpId = View.NO_ID
        if (view.nextFocusLeftId != View.NO_ID) view.nextFocusLeftId = View.NO_ID
        if (view.nextFocusRightId != View.NO_ID) view.nextFocusRightId = View.NO_ID
        if (view.nextFocusForwardId != View.NO_ID) view.nextFocusForwardId = View.NO_ID
        view.visibility = View.VISIBLE
        view.alpha = 1f
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationX = 0f
        view.translationY = 0f
        view.rotation = 0f
        view.rotationX = 0f
        view.rotationY = 0f
        view.isEnabled = true
        view.isFocusable = false
        // RenderNode fast path (cacheLayer): a recycled view must not keep a
        // hardware layer it never asked for.
        view.setLayerType(View.LAYER_TYPE_NONE, null)

        if (view is android.widget.TextView) {
            (view.getTag(TEXT_DEFAULTS_TAG) as? TextDefaults)?.restore(view)
            view.text = ""
            // Two-way binding watcher: TextWatchers are additive, so a recycled
            // view would keep writing into the binder it came from (F9).
            (view.getTag(com.morpho.core.bind.INVERSE_WATCHER_TAG) as? android.text.TextWatcher)?.let {
                view.removeTextChangedListener(it)
            }
            view.setTag(com.morpho.core.bind.INVERSE_WATCHER_TAG, null)
        }
        (view.getTag(WIDGET_DEFAULTS_TAG) as? WidgetDefaults)?.restore(view)
        if (view is android.widget.ImageView) {
            view.setImageDrawable(null)
            // The recorded src resource id belongs to the drawable just cleared, not to the view.
            view.setTag(com.morpho.core.state.ViewStateRegistry.IMAGE_SRC_TAG, null)
        }
        if (view is android.widget.CompoundButton) {
            view.setOnCheckedChangeListener(null)
            view.isChecked = false
        }
        @Suppress("UNCHECKED_CAST")
        (com.morpho.core.view.ViewFactoryRegistry.getAdapterByView(view) as? com.morpho.view.adapter.ViewAdapter<View>)?.resetForPool(view)
        // Two-way binding listeners (progress/rating): a recycled view must
        // not keep writing back into the binder scope it came from.
        if (view is android.widget.SeekBar) {
            view.setOnSeekBarChangeListener(null)
        }
        if (view is android.widget.RatingBar) {
            view.setOnRatingBarChangeListener(null)
        }
        if (view is androidx.recyclerview.widget.RecyclerView) recyclerReset.reset(view)
        if (view is ViewGroup) {
            // Only children Morpho inflated: a pooled picker must keep its
            // internal spinner (full review F7).
            com.morpho.core.inflate.MorphoTags
                .removeMorphoChildren(view)
        }
    }

    public fun getStats(): PoolStats {
        var totalViews = 0
        typePool.values.forEach { totalViews += it.count }
        return PoolStats(totalViews, synchronized(persistentLock) { persistentPool.size }, typePool.size)
    }

    /**
     * Drops every pooled view built for [owner] (an Activity that is going away). Without this, the pool would
     * keep the Activity alive and hand its views, with its theme and configuration, to the next Activity.
     */
    public fun dropViewsOf(owner: Context) {
        val o = ownerOf(owner)
        for (e in typePool.values) e.removeOwnedBy(o)
        synchronized(persistentLock) {
            val it = persistentPool.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (ownerOf(e.value.context) === o) {
                    persistentViews.remove(e.value)
                    it.remove()
                }
            }
        }
    }

    public fun clearTransient() {
        typePool.clear()
    }

    public fun clearPersistent(id: String) {
        synchronized(persistentLock) { persistentPool.remove(id)?.let { persistentViews.remove(it) } }
    }

    public fun reset() {
        clearTransient()
        synchronized(persistentLock) {
            persistentPool.clear()
            persistentViews.clear()
        }
    }
}

public data class PoolConfig(
    val defaultSize: Int = 5,
    val maxSize: Int = 20,
    val enableWarmup: Boolean = true,
)

public data class PoolStats(
    val totalViews: Int,
    val persistentViews: Int,
    val totalPoolTypes: Int,
)

public data class PoolMetricsSnapshot(
    val hits: Int,
    val misses: Int,
    val evictions: Int,
    val totalPooledViews: Int,
    val poolTypes: Int,
    val hitRate: Float,
)

private const val ORIGINAL_LOOK_TAG = 0x7A0B1C61
private const val OVERLAY_TAG = 0x7A0B1C63
private const val TEXT_DEFAULTS_TAG = 0x7A0B1C64
private const val WIDGET_DEFAULTS_TAG = 0x7A0B1C65

/** The Activity (or other non-wrapper context) behind [c]; theme wrappers made per inflate are looked through. */
internal fun ownerOf(c: Context): Context {
    var x = c
    while (x is android.content.ContextWrapper && x !is android.app.Activity) {
        val b = x.baseContext ?: return x
        x = b
    }
    return x
}
