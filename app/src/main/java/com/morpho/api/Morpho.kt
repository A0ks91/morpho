package com.morpho.api

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.bind.BindingScope
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.init.MorphoInitializer
import com.morpho.core.inflate.LayoutInflationService
import com.morpho.core.inflate.BlueprintCache
import com.morpho.core.inflate.InflationConfig
import com.morpho.core.inflate.InflationResult
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.CompiledLayout
import com.morpho.core.events.ActionRegistry
import com.morpho.core.events.ToastAction
import com.morpho.core.view.BuiltinAdapters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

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
 * - Configuration via @JvmStatic properties for Java interop
 *
 * @see LayoutInflationService
 * @see BuiltinAdapters
 * @see MorphoInitializer
 */
object Morpho {

    // =========================================================================
    // Core Components (Published for advanced usage)
    // =========================================================================

    @PublishedApi
    internal val parser = MoshiStreamingParser()

    @PublishedApi
    internal val compiler = BlueprintCompiler()

    // =========================================================================
    // Configuration (Thread-safe via @Volatile)
    // =========================================================================

    @Volatile @JvmStatic var enableBinaryCache = true
    @Volatile @JvmStatic var enablePrecompiled = true
    @Volatile @JvmStatic var enableMirAssets = true
    @Volatile @JvmStatic var enableRenderNodeFastPath = true
    @Volatile private var fallbackEnabled = true

    private const val TAG = "Morpho"

    // =========================================================================
    // Internal State
    // =========================================================================

    private val blueprints = LruMap<String, ViewBlueprint>(128)
    // Bounded (review memory notes): least-recently-used binder evicted at 64.
    private val binders = object : LinkedHashMap<String, ViewDataBinder>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ViewDataBinder>?): Boolean = size > 64
    }
    private val bindersLock = Any()
    private val scope = CoroutineScope(Dispatchers.Default)

    // Built per call so configuration flags set via the setters always take
    // effect (review round 1 #16: the old single instance ignored every flag).
    private val inflationService: LayoutInflationService
        get() = LayoutInflationService(
            parser, compiler, blueprintCache,
            scope = scope,
            config = InflationConfig.fromMorpho(
                enableRenderNodeFastPath = enableRenderNodeFastPath,
                fallbackEnabled = fallbackEnabled
            )
        )
    private val blueprintCache = LruBlueprintCache()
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
    @JvmStatic
    fun initialize(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            try {
                // Register all 35 built-in view adapters
                BuiltinAdapters.registerAll(context)

                // Register built-in actions
                ActionRegistry.register("toast", ToastAction())

                // Initialize subsystems (binary cache, precompiled blueprints, MIR, RenderNode, memory pressure)
                MorphoInitializer.initialize(
                    context,
                    enableBinaryCache = enableBinaryCache,
                    enablePrecompiled = enablePrecompiled,
                    enableMirAssets = enableMirAssets,
                    enableRenderNodeFastPath = enableRenderNodeFastPath
                )

                isInitialized = true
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
     *
     * @param container ViewGroup to attach inflated view to
     * @param inputStream JSON layout input stream
     * @param cacheKey Optional cache key for blueprint reuse
     * @param onComplete Callback when inflation completes
     * @return Result containing View on success, Exception on failure
     */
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
    @JvmStatic
    @JvmOverloads
    fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {}
    ) {
        inflationService.inflateAsync(container, inputStream, cacheKey, onComplete, onError)
    }

    /**
     * Synchronously inflates a layout from JSON input stream.
     *
     * @param container ViewGroup to attach inflated view to
     * @param inputStream JSON layout input stream
     * @param cacheKey Optional cache key for blueprint reuse
     * @return Result containing View on success, Exception on failure
     */
    @JvmStatic
    @JvmOverloads
    fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null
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
     */
    @JvmStatic
    @JvmOverloads
    fun inflateWithBindings(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any? = null
    ): Result<View> {
        return try {
            val compiled = compileWithData(inputStream)
            val blueprint = compiled.blueprint
            val inflater = com.morpho.core.inflate.ViewInflator(container.context)
            val view = inflater.inflate(blueprint)

            cacheKey?.let { blueprints[it] = blueprint }

            if (viewModel != null || compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) ->
                    binder.setVariable(varName, com.morpho.core.render.Attr.fromString(varType))
                }
                if (viewModel != null) binder.bindViewModel(viewModel)
                compiled.bindings.forEach { (_, decls) ->
                    binder.bind(view, decls)
                }
                cacheKey?.let { key -> synchronized(bindersLock) { binders[key] = binder } }
            }

            container.addView(view)
            Result.success(view)
        } catch (e: Exception) {
            Log.e(TAG, "Binding inflation failed", e)
            Result.failure(e)
        }
    }

    /**
     * Inflates a layout with a binding scope for advanced scenarios.
     */
    @JvmStatic
    @JvmOverloads
    fun inflateWithScope(
        container: ViewGroup,
        inputStream: InputStream,
        scope: BindingScope,
        cacheKey: String? = null
    ): Result<View> {
        return try {
            val compiled = compileWithData(inputStream)
            val blueprint = compiled.blueprint
            val inflater = com.morpho.core.inflate.ViewInflator(container.context)
            val view = inflater.inflate(blueprint)

            if (compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) ->
                    binder.setVariable(varName, com.morpho.core.render.Attr.fromString(varType))
                }
                compiled.bindings.forEach { (_, decls) ->
                    binder.bind(view, decls)
                }
                cacheKey?.let { key -> synchronized(bindersLock) { binders[key] = binder } }
            }

            container.addView(view)
            Result.success(view)
        } catch (e: Exception) {
            Log.e(TAG, "Scope inflation failed", e)
            Result.failure(e)
        }
    }

    private fun compileWithData(inputStream: InputStream): CompiledLayout {
        val node = parser.parse(inputStream)
        val dataVars = parser.getDataBlock()?.variables ?: emptyMap()
        return compiler.compileWithBindings(node, dataVars)
    }

    // =========================================================================
    // Data Binding Management
    // =========================================================================

    @JvmStatic
    fun setViewModel(cacheKey: String, viewModel: Any) {
        synchronized(bindersLock) { binders[cacheKey] }?.bindViewModel(viewModel)
    }

    @JvmStatic
    fun getBinder(cacheKey: String): ViewDataBinder? = synchronized(bindersLock) { binders[cacheKey] }

    @JvmStatic
    fun rebind(cacheKey: String) {
        synchronized(bindersLock) { binders[cacheKey] }?.rebindAll()
    }

    @JvmStatic
    fun setBindingVariable(cacheKey: String, name: String, value: Any?) {
        synchronized(bindersLock) { binders[cacheKey] }?.setVariable(name, value)
    }

    // =========================================================================
    // Blueprint Parsing & Caching
    // =========================================================================

    /**
     * Parses a blueprint without inflating.
     */
    fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> {
        return inflationService.parseBlueprint(inputStream)
    }

    fun parseBlueprint(json: String): Result<ViewBlueprint> {
        return parseBlueprint(ByteArrayInputStream(json.toByteArray()))
    }

    /**
     * Prefetches and caches a layout for later inflation.
     */
    @JvmStatic
    fun prefetch(context: Context, inputStream: InputStream, cacheKey: String) {
        inflationService.prefetch(context, inputStream, cacheKey)
    }

    /**
     * Prefetches multiple layouts in parallel.
     */
    @JvmStatic
    fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>) {
        inflationService.prefetchAll(context, inputs)
    }

    /**
     * Returns cached blueprint if available.
     */
    @JvmStatic
    fun getCachedBlueprint(key: String): ViewBlueprint? = blueprints[key]

    /**
     * Returns packed attributes for a cached blueprint.
     */
    @JvmStatic
    fun getPackedAttrs(cacheKey: String): PackedAttributeArray? {
        return blueprints[cacheKey]?.packedAttrs
    }

    // =========================================================================
    // Configuration Setters
    // =========================================================================

    @JvmStatic fun setBinaryCacheEnabled(enabled: Boolean) { enableBinaryCache = enabled }
    @JvmStatic fun setFallbackEnabled(enabled: Boolean) { fallbackEnabled = enabled }

    // =========================================================================
    // Cache Management
    // =========================================================================

    @JvmStatic
    fun clearCache() {
        blueprints.clear()
    }
}

/**
 * LRU blueprint cache implementation.
 */
private class LruBlueprintCache : BlueprintCache {
    private val map = LruMap<String, ViewBlueprint>(128)

    override fun get(key: String): ViewBlueprint? = synchronized(map) { map[key] }
    override fun put(key: String, blueprint: ViewBlueprint) = synchronized(map) { map[key] = blueprint }
    override fun contains(key: String): Boolean = synchronized(map) { map.containsKey(key) }
    override fun clear() = synchronized(map) { map.clear() }
}

/**
 * Simple LRU map implementation using LinkedHashMap internally.
 * Avoids the removeEldestEntry override signature issue in Kotlin.
 */
private class LruMap<K, V>(private val maxSize: Int) {
    private val map = java.util.LinkedHashMap<K, V>(16, 0.75f, true)

    operator fun get(key: K): V? = synchronized(map) { map[key] }

    operator fun set(key: K, value: V) = synchronized(map) {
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
class InflateException @JvmOverloads constructor(message: String, cause: Throwable? = null) : Exception(message, cause)