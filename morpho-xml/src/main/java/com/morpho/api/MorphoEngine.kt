package com.morpho.api

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.concurrent.DefaultMorphoDispatchers
import com.morpho.core.concurrent.MorphoDispatchers
import com.morpho.core.events.ActionRegistry
import com.morpho.core.events.ToastAction
import com.morpho.core.inflate.BlueprintCache
import com.morpho.core.inflate.InflationResult
import com.morpho.core.inflate.LayoutInflationService
import com.morpho.core.init.MorphoInitializer
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.CompiledLayout
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.view.BuiltinAdapters
import kotlinx.coroutines.CoroutineScope
import java.io.ByteArrayInputStream
import java.io.InputStream

/**
 * Main entry point for the Morpho JSON-to-View inflation engine.
 *
 * This object provides the public API for:
 * - Initialization and configuration
 * - Layout inflation (async/sync)
 * - Data binding with view models
 * - Blueprint parsing and caching
 * - View pooling and memory management
 *
 * Architecture:
 * - Uses [LayoutInflationService] for inflation logic (SRP)
 * - Uses [BuiltinAdapters] for adapter registration (SRP)
 * - Uses [MorphoInitializer] for subsystem initialization (SRP)
 * - Configuration via properties for Java interop
 *
 * @see LayoutInflationService
 * @see BuiltinAdapters
 * @see MorphoInitializer
 */
public class MorphoEngine(
    private val dispatchers: MorphoDispatchers = DefaultMorphoDispatchers,
    @PublishedApi internal val parser: MoshiStreamingParser = MoshiStreamingParser(),
    @PublishedApi internal val compiler: BlueprintCompiler = BlueprintCompiler(),
) {
    // =========================================================================
    // Core Components (Published for advanced usage)
    // =========================================================================

    // =========================================================================
    // Configuration (Thread-safe via @Volatile)
    // =========================================================================

    /**
     * Global switch for the per-view RenderNode fast path. Default true: the
     * feature still costs nothing until a view is marked `cacheLayer="true"`;
     * set false to disable it app-wide.
     */
    @Volatile public var enableRenderNodeFastPath: Boolean = true
        set(value) {
            field = value
            com.morpho.core.inflate.RenderNodeFastPath
                .setEnabled(value)
        }

    @Volatile private var fallbackEnabled = true

    // =========================================================================
    // Internal State
    // =========================================================================

    // Bounded (review memory notes): least-recently-used binder evicted at 64.
    private val binders =
        object : LinkedHashMap<String, ViewDataBinder>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ViewDataBinder>?): Boolean {
                val evict = size > 64
                if (evict) eldest?.value?.close()
                return evict
            }
        }
    private val bindersLock = Any()
    private val scope = CoroutineScope(dispatchers.default)

    private val blueprintCache = LruBlueprintCache()

    // One stable instance so its compiled-layout cache survives across calls.
    // It used to be built per call to keep config flags fresh, but both flags
    // are applied elsewhere (RenderNodeFastPath via its setter) or unused, so
    // the per-call rebuild only threw away the cache and every async inflate
    // re-parsed the stream (full review F2).
    private val inflationService =
        LayoutInflationService(
            compiler,
            blueprintCache,
            dispatchers = dispatchers,
            scope = scope,
        )
        .also { service -> service.beforeShow = { ctx -> initialize(ctx) } }

    @Volatile private var isInitialized = false

    // =========================================================================
    // Initialization
    // =========================================================================

    /**
     * Initializes Morpho with all subsystems.
     * Call once in Application.onCreate() or Activity.onCreate().
     *
     * @param context Android context for resource access
     * @see BuiltinAdapters#registerAll
     * @see MorphoInitializer#initialize
     */
    public fun initializeAsync(context: Context) {
        if (isInitialized || !warmUpStarted.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({ initialize(app) }, "morpho-init").also { it.isDaemon = true }.start()
    }

    private val warmUpStarted = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * One-time setup (widget adapters, hooks). It costs hundreds of milliseconds on a phone because it
     * loads every adapter class, so call [initializeAsync] from `Application.onCreate` or the first
     * `Activity.onCreate` and let the first async inflate finish it off the main thread.
     */
    public fun initialize(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            try {
                com.morpho.core.startup.MorphoStartup.mark("morpho-init-begin")
                val adaptersAt = android.os.SystemClock.uptimeMillis()
                // Register all 35 built-in view adapters
                BuiltinAdapters.registerAll(context)
                com.morpho.core.startup.MorphoStartup.span("adapter-registration", adaptersAt)
                com.morpho.core.inflate.LayoutSources
                    .installAssets(context)

                // Register built-in actions
                ActionRegistry.register("toast", ToastAction())

                // Initialize subsystems (binary cache, precompiled blueprints, MIR, RenderNode, memory pressure)
                MorphoInitializer.initialize(
                    context,
                    enableRenderNodeFastPath = enableRenderNodeFastPath,
                )

                isInitialized = true
                com.morpho.core.startup.MorphoStartup.mark("morpho-init-end")
            } catch (e: Exception) {
                Log.e(TAG, "Initialization failed", e)
            }
        }
    }

    // =========================================================================
    // Inflation API
    // =========================================================================

    /**
     * Asynchronously inflates a layout from JSON input stream.
     * Parsing runs on a background thread; callbacks run on the main thread.
     *
     * @param container ViewGroup to attach inflated view to
     * @param inputStream JSON layout input stream
     * @param cacheKey Optional cache key for blueprint reuse
     * @param onComplete Callback when inflation completes
     * @param onError Callback when inflation fails (always called on failure)
     */
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ): Unit = inflateAsync(container, inputStream, cacheKey, null, onError, onComplete)

    /** True when a compiled plan for [cacheKey] is already in this process; see [LayoutInflationService.hasCompiled]. */
    public fun hasCompiled(cacheKey: String): Boolean = inflationService.hasCompiled(cacheKey)

    /**
     * Asynchronously inflates a layout and applies its bindings. When [viewModel] is
     * given, `@{prop}` expressions read it and `@={prop}` write back; later
     * [com.morpho.core.vm.MorphoViewModel] changes re-apply on the main thread.
     */
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any?,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ) {
        inflationService.inflateAsync(container, inputStream, cacheKey, viewModel, onComplete, onError) { view, compiled, key ->
            if (viewModel != null || compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) -> binder.setVariable(varName, defaultFor(varType)) }
                if (viewModel != null) binder.bindViewModel(viewModel)
                bindEachDeclaredView(view, compiled, binder)
                key?.let { k ->
                    binder.screenKey = k
                    synchronized(bindersLock) { binders[k] = binder }
                }
            }
        }
    }

    /**
     * Synchronously inflates a layout from JSON input stream.
     *
     * @param container ViewGroup to attach inflated view to
     * @param inputStream JSON layout input stream
     * @param cacheKey Optional cache key for blueprint reuse
     * @return Result containing View on success, Exception on failure
     */
    @JvmOverloads
    public fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
    ): Result<View> {
        val result = inflationService.inflateBlocking(container, inputStream, cacheKey)
        return when (result) {
            is InflationResult.Success -> Result.success(result.view)
            is InflationResult.Failure -> Result.failure(result.exception)
        }
    }

    /**
     * Inflates a layout with data binding support.
     *
     * @param container ViewGroup to attach inflated view to
     * @param inputStream JSON layout input stream
     * @param cacheKey Optional cache key
     * @param viewModel View model for data binding (supports @{...} expressions)
     * @return Result containing View on success
     *
     * Threading: this parses, compiles and inflates on the calling thread. Call it from the main
     * thread for small layouts, or use the async inflate APIs for large ones.
     */
    @JvmOverloads
    public fun inflateWithBindings(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any? = null,
    ): Result<View> =
        try {
            val compiled = compileWithData(inputStream, cacheKey)
            val blueprint = compiled.blueprint
            val inflater =
                com.morpho.core.inflate
                    .ViewInflator(container.context)
            val view = inflater.inflate(blueprint)

            cacheKey?.let { inflationService.cacheBlueprint(it, blueprint) }

            if (viewModel != null || compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) ->
                    binder.setVariable(varName, defaultFor(varType))
                }
                if (viewModel != null) binder.bindViewModel(viewModel)
                bindEachDeclaredView(view, compiled, binder)
                cacheKey?.let { key -> synchronized(bindersLock) { binders[key] = binder } }
            }

            container.addView(view)
            Result.success(view)
        } catch (e: com.morpho.core.error.MorphoException) {
            Log.e(TAG, "Binding inflation failed", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Binding inflation failed", e)
            Result.failure(InflateException("Inflation failed: ${e.message ?: e.javaClass.simpleName}", e))
        }

    private fun defaultFor(type: String): Any? =
        when (type.lowercase()) {
            "int", "integer", "long" -> 0
            "float", "double", "number" -> 0f
            "bool", "boolean" -> false
            "string", "text" -> ""
            else -> null
        }

    private fun compileWithData(
        inputStream: InputStream,
        patchKey: String? = null,
    ): CompiledLayout {
        // Fresh parser per call: the data block lives on the parser instance,
        // so the shared engine parser races under parallel parses (full review F11).
        val p = MoshiStreamingParser()
        // Includes, ViewStubs and Fragments are expanded here too, so bindings reach nested includes.
        val node =
            com.morpho.core.inflate.ViewPatches.apply(
                patchKey,
                com.morpho.core.inflate.LayoutSources
                    .expand(p.parse(inputStream)),
            )
        val dataVars = p.getDataBlock()?.variables ?: emptyMap()
        return compiler.compileWithBindings(node, dataVars)
    }

    // =========================================================================
    // Data Binding Management
    // =========================================================================

    public fun setViewModel(
        cacheKey: String,
        viewModel: Any,
    ) {
        synchronized(bindersLock) { binders[cacheKey] }?.bindViewModel(viewModel)
    }

    public fun getBinder(cacheKey: String): ViewDataBinder? = synchronized(bindersLock) { binders[cacheKey] }

    public fun rebind(cacheKey: String) {
        synchronized(bindersLock) { binders[cacheKey] }?.rebindAll()
    }

    public fun setBindingVariable(
        cacheKey: String,
        name: String,
        value: Any?,
    ) {
        synchronized(bindersLock) { binders[cacheKey] }?.setVariable(name, value)
    }

    /**
     * Binds every node's declarations to the view that node inflated into.
     * The compiler keys bindings by view id, or by tree path ("root/TextView[1]")
     * for nodes without an id (full review F1): binding everything to the root
     * made child text bindings no-op and let a child's visibility/enabled
     * binding change the whole layout.
     */
    private fun bindEachDeclaredView(
        root: View,
        compiled: CompiledLayout,
        binder: ViewDataBinder,
    ) {
        compiled.bindings.forEach { (key, decls) ->
            val target = resolveBindingTarget(root, compiled.blueprint, key)
            if (target != null) {
                binder.bind(target, decls)
            } else {
                Log.w(TAG, "Skipping bindings for '$key': no matching view in the inflated tree")
            }
        }
    }

    private fun resolveBindingTarget(
        root: View,
        rootBlueprint: com.morpho.core.parser.ViewFrame,
        key: String,
    ): View? {
        if (key == "root") return root
        if (!key.contains('/')) {
            val id =
                com.morpho.core.inflate.ViewInflator
                    .stableViewId(key)
            return if (root.id == id) root else root.findViewById(id)
        }
        // Path key: walk the blueprint tree and the view tree in lockstep.
        // Segment types are checked so a container whose adapter adds internal
        // children (misaligning indices) skips the binding instead of binding
        // the wrong view.
        var view = root
        var blueprint = rootBlueprint
        val segments = key.split('/')
        for (i in 1 until segments.size) {
            val segment = segments[i]
            val open = segment.lastIndexOf('[')
            if (open <= 0 || !segment.endsWith("]")) return null
            val index = segment.substring(open + 1, segment.length - 1).toIntOrNull() ?: return null
            val type = segment.substring(0, open)
            val childBlueprints = blueprint.children
            if (index !in childBlueprints.indices) return null
            if (childBlueprints[index].type != type) return null
            val group = view as? ViewGroup ?: return null
            if (index >= group.childCount) return null
            blueprint = childBlueprints[index]
            view = group.getChildAt(index)
        }
        return view
    }

    // =========================================================================
    // Blueprint Parsing & Caching
    // =========================================================================

    /**
     * Parses a blueprint without inflating.
     */
    public fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> = inflationService.parseBlueprint(inputStream)

    public fun parseBlueprint(json: String): Result<ViewBlueprint> = parseBlueprint(ByteArrayInputStream(json.toByteArray()))

    /**
     * Prefetches and caches a layout for later inflation.
     */
    public fun prefetch(
        context: Context,
        inputStream: InputStream,
        cacheKey: String,
    ) {
        inflationService.prefetch(context, inputStream, cacheKey)
    }

    /**
     * Prefetches multiple layouts in parallel.
     */
    public fun prefetchAll(
        context: Context,
        inputs: List<Pair<String, InputStream>>,
    ) {
        inflationService.prefetchAll(context, inputs)
    }

    /**
     * Returns the cached blueprint for [key], including layouts cached by
     * inflateAsync/inflateSync. One cache backs all reads (review round 4 F15:
     * the engine used to keep a second map that inflate never wrote to).
     */
    public fun getCachedBlueprint(key: String): ViewBlueprint? = blueprintCache.get(key)

    /**
     * Returns packed attributes for a cached blueprint.
     */
    public fun getPackedAttrs(cacheKey: String): PackedAttributeArray? = blueprintCache.get(cacheKey)?.packedAttrs

    // =========================================================================
    // Configuration Setters
    // =========================================================================

    public fun setFallbackEnabled(enabled: Boolean) {
        fallbackEnabled = enabled
    }

    // =========================================================================
    // Cache Management
    // =========================================================================

    public fun clearCache() {
        // The service keeps its own compiled layouts (with bindings); leaving them served stale layouts after a clear.
        inflationService.clearCache()
        blueprintCache.clear()
    }
}

/**
 * LRU blueprint cache implementation.
 */
private const val TAG = "Morpho"

private class LruBlueprintCache : BlueprintCache {
    private val map = LruMap<String, ViewBlueprint>(128)

    override fun get(key: String): ViewBlueprint? = synchronized(map) { map[key] }

    override fun put(
        key: String,
        blueprint: ViewBlueprint,
    ) = synchronized(map) { map[key] = blueprint }

    override fun contains(key: String): Boolean = synchronized(map) { map.containsKey(key) }

    override fun clear() = synchronized(map) { map.clear() }
}

/**
 * Simple LRU map implementation using LinkedHashMap internally.
 * Avoids the removeEldestEntry override signature issue in Kotlin.
 */
private class LruMap<K, V>(
    private val maxSize: Int,
) {
    private val map = java.util.LinkedHashMap<K, V>(16, 0.75f, true)

    operator fun get(key: K): V? = synchronized(map) { map[key] }

    operator fun set(
        key: K,
        value: V,
    ) = synchronized(map) {
        map[key] = value
        if (map.size > maxSize) {
            map.remove(map.keys.first())
        }
    }

    fun containsKey(key: K): Boolean = synchronized(map) { map.containsKey(key) }

    fun clear() = synchronized(map) { map.clear() }
}

/**
 * Exception thrown during inflation failures.
 */
public class InflateException
    @JvmOverloads
    constructor(
        message: String,
        cause: Throwable? = null,
    ) : com.morpho.core.error.MorphoInflateException(message, cause)
