package com.morpho.core.inflate

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.ir.DirectMappedBinary
import com.morpho.core.ir.IRCacheManager
import com.morpho.core.ir.IRDecoder
import com.morpho.core.ir.IREncoder
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.BuiltMirLoader
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.NativeBlueprintReader
import com.morpho.core.parser.StreamingBlueprintReader
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.HotLayoutTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Service responsible for layout inflation logic.
 *
 * This class follows the Single Responsibility Principle by:
 * - Encapsulating all inflation logic separate from Morpho API
 * - Providing multiple inflation strategies (async, sync, direct binary)
 * - Managing blueprint cache and hot layout tracking
 * - Supporting testability through dependency injection
 */
class LayoutInflationService(
    private val parser: MoshiStreamingParser,
    private val compiler: BlueprintCompiler,
    private val blueprintCache: BlueprintCache,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
    private val config: InflationConfig = InflationConfig()
) {

    /**
     * Asynchronously inflates a layout from an input stream.
     */
    fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onComplete: (View) -> Unit
    ): InflationResult {
        val context = container.context
        return try {
            // Fast path: cached blueprint
            cacheKey?.let { key ->
                blueprintCache.get(key)?.let { blueprint ->
                    val view = ViewInflator(context).inflate(blueprint)
                    container.addView(view)
                    onComplete(view)
                    HotLayoutTracker.recordAccess(key)
                    return InflationResult.success(view)
                }
            }

            // Try precompiled blueprints
            if (config.enablePrecompiled) {
                cacheKey?.let { key ->
                    try {
                        com.morpho.generated.PrecompiledBlueprints.getBlueprint(key)?.let { blueprint ->
                            val view = ViewInflator(context).inflate(blueprint)
                            container.addView(view)
                            blueprintCache.put(key, blueprint)
                            onComplete(view)
                            HotLayoutTracker.recordAccess(key)
                            return InflationResult.success(view)
                        }
                    } catch (e: Exception) {
                        Log.w("Morpho", "Failed to get precompiled blueprint for $key", e)
                    }
                }
            }

            // Try MIR assets
            if (config.enableMirAssets) {
                cacheKey?.let { key ->
                    BuiltMirLoader.loadFromAssets(context, key)?.let { blueprint ->
                        val view = ViewInflator(context).inflate(blueprint)
                        container.addView(view)
                        blueprintCache.put(key, blueprint)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(key)
                        return InflationResult.success(view)
                    }
                }
            }

            // Try binary cache (DirectMappedBinary)
            if (config.enableBinaryCache) {
                cacheKey?.let { key ->
                    val directBinary = IRCacheManager.loadDirectMapped(context, key)
                    if (directBinary != null) {
                        val view = DirectViewInflation.fromMappedBinary(context, directBinary).inflate(0)
                        container.addView(view)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(key)
                        return InflationResult.success(view)
                    }

                    // Try regular binary cache
                    IRCacheManager.load(context, key)?.let { bytes ->
                        try {
                            val blueprint = compiler.compile(IRDecoder.decode(bytes))
                            val view = ViewInflator(context).inflate(blueprint)
                            container.addView(view)
                            blueprintCache.put(key, blueprint)
                            onComplete(view)
                            HotLayoutTracker.recordAccess(key)
                            return InflationResult.success(view)
                        } catch (e: Exception) {
                            Log.w("Morpho", "Failed to load and decode IR from cache for $key", e)
                        }
                    }
                }
            }

            // Parse and compile from JSON
            val blueprint: ViewBlueprint
            if (config.enableBinaryCache) {
                val node = parser.parse(inputStream)
                blueprint = compiler.compile(node)
                cacheKey?.let { key ->
                    try {
                        val ir = IREncoder.encode(node)
                        IRCacheManager.save(context, key, ir)
                    } catch (e: Exception) {
                        Log.w("Morpho", "Failed to encode and save IR to cache for $key", e)
                    }
                }
            } else {
                if (config.enableMirAssets && cacheKey != null) {
                    BuiltMirLoader.loadFromAssets(context, cacheKey)?.let { mirBp ->
                        blueprintCache.put(cacheKey, mirBp)
                        val view = ViewInflator(context).inflate(mirBp)
                        container.addView(view)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(cacheKey)
                        return InflationResult.success(view)
                    }
                }
                blueprint = if (NativeBlueprintReader.isAvailable) {
                    NativeBlueprintReader(inputStream).read()
                } else {
                    StreamingBlueprintReader(inputStream).read()
                }
            }

            cacheKey?.let { blueprintCache.put(it, blueprint) }
            val view = ViewInflator(context).inflate(blueprint)
            container.addView(view)
            onComplete(view)
            cacheKey?.let { HotLayoutTracker.recordAccess(it) }
            InflationResult.success(view)
        } catch (e: Exception) {
            Log.e("Morpho", "Inflation failed", e)
            InflationResult.failure(e)
        }
    }

    /**
     * Synchronously inflates a layout.
     */
    @JvmOverloads
    fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        fallbackEnabled: Boolean = true
    ): InflationResult {
        val result = inflateAsync(container, inputStream, cacheKey) {}
        return if (result.isSuccess) {
            result
        } else if (fallbackEnabled) {
            InflationResult.success(container.getChildAt(0) ?: throw IllegalStateException("No view created"))
        } else {
            result
        }
    }

    /**
     * Prefetches and caches a layout for later inflation.
     */
    fun prefetch(context: Context, inputStream: InputStream, cacheKey: String) {
        scope.launch {
            try {
                if (blueprintCache.contains(cacheKey)) return@launch

                if (config.enableMirAssets) {
                    BuiltMirLoader.loadFromAssets(context, cacheKey)?.let { bp ->
                        blueprintCache.put(cacheKey, bp)
                        HotLayoutTracker.recordAccess(cacheKey)
                        return@launch
                    }
                }

                var blueprint: ViewBlueprint? = null
                if (config.enableBinaryCache) {
                    val directBinary = IRCacheManager.loadDirectMapped(context, cacheKey)
                    if (directBinary == null) {
                        IRCacheManager.load(context, cacheKey)?.let { bytes ->
                            try {
                                blueprint = compiler.compile(IRDecoder.decode(bytes))
                            } catch (e: Exception) {
                                Log.w("Morpho", "Failed to decode IR from cache", e)
                            }
                        }
                    }
                }
                if (blueprint == null) {
                    if (config.enableBinaryCache) {
                        val node = parser.parse(inputStream)
                        blueprint = compiler.compile(node)
                        try {
                            val ir = IREncoder.encode(node)
                            IRCacheManager.save(context, cacheKey, ir)
                        } catch (e: Exception) {
                            Log.w("Morpho", "Failed to encode and save IR to cache for $cacheKey", e)
                        }
                    } else {
                        if (config.enableMirAssets && cacheKey != null) {
                            BuiltMirLoader.loadFromAssets(context, cacheKey)?.let { mirBp ->
                                blueprintCache.put(cacheKey, mirBp)
                                HotLayoutTracker.recordAccess(cacheKey)
                                return@launch
                            }
                        }
                        blueprint = if (NativeBlueprintReader.isAvailable) {
                            NativeBlueprintReader(inputStream).read()
                        } else {
                            StreamingBlueprintReader(inputStream).read()
                        }
                    }
                }
                blueprint?.let { blueprintCache.put(cacheKey, it) }
                HotLayoutTracker.recordAccess(cacheKey)
            } catch (e: Exception) {
                Log.w("Morpho", "Prefetch failed for key: $cacheKey", e)
            }
        }
    }

    /**
     * Prefetches multiple layouts in parallel.
     */
    fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>) {
        scope.launch {
            coroutineScope {
                inputs.map { (key, stream) ->
                    async { prefetch(context, stream, key) }
                }.awaitAll()
            }
        }
    }

    /**
     * Parses a blueprint without inflating.
     */
    fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> {
        return try {
            val blueprint = if (NativeBlueprintReader.isAvailable) {
                NativeBlueprintReader(inputStream).read()
            } else {
                StreamingBlueprintReader(inputStream).read()
            }
            Result.success(blueprint)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseBlueprint(json: String): Result<ViewBlueprint> {
        return parseBlueprint(ByteArrayInputStream(json.toByteArray()))
    }

    /**
     * Returns cached blueprint if available.
     */
    fun getCachedBlueprint(key: String): ViewBlueprint? = blueprintCache.get(key)

    /**
     * Clears all caches.
     */
    fun clearCache() {
        blueprintCache.clear()
        BuiltMirLoader.clearCache()
    }
}

/**
 * Simple cache interface for blueprints - enables testing and swapping implementations.
 */
interface BlueprintCache {
    fun get(key: String): ViewBlueprint?
    fun put(key: String, blueprint: ViewBlueprint)
    fun contains(key: String): Boolean
    fun clear()
}

/**
 * Default implementation using LRU map with max 128 entries.
 */
class LruBlueprintCache : BlueprintCache {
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
class LruMap<K, V>(private val maxSize: Int) {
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
 * Configuration for inflation behavior - enables feature toggles without modifying Morpho object.
 */
data class InflationConfig(
    val enableBinaryCache: Boolean = true,
    val enablePrecompiled: Boolean = true,
    val enableMirAssets: Boolean = true,
    val enableRenderNodeFastPath: Boolean = true,
    val fallbackEnabled: Boolean = true
) {
    companion object {
        /**
         * Creates InflationConfig from Morpho's global settings.
         * This avoids circular dependency by taking values as parameters.
         */
        fun fromMorpho(
            enableBinaryCache: Boolean = true,
            enablePrecompiled: Boolean = true,
            enableMirAssets: Boolean = true,
            enableRenderNodeFastPath: Boolean = true,
            fallbackEnabled: Boolean = true
        ): InflationConfig {
            return InflationConfig(
                enableBinaryCache = enableBinaryCache,
                enablePrecompiled = enablePrecompiled,
                enableMirAssets = enableMirAssets,
                enableRenderNodeFastPath = enableRenderNodeFastPath,
                fallbackEnabled = fallbackEnabled
            )
        }
    }
}

/**
 * Result wrapper for inflation operations.
 */
sealed class InflationResult {
    data class Success(val view: View) : InflationResult()
    data class Failure(val exception: Exception) : InflationResult()

    companion object {
        fun success(view: View) = Success(view)
        fun failure(e: Exception) = Failure(e)
    }

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure
    val viewOrNull: View? get() = if (this is Success) view else null
    val exceptionOrNull: Exception? get() = if (this is Failure) exception else null
}