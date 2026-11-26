package com.morpho.core.inflate

import com.morpho.core.concurrent.DefaultMorphoDispatchers
import com.morpho.core.concurrent.MorphoDispatchers
import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Service responsible for layout inflation logic.
 *
 * Review fixes applied (round 1 #5/#20, round 2 ACB-135):
 * - inflateAsync is genuinely asynchronous: parse + compile run on the
 *   service scope, view creation and callbacks run on the main thread.
 * - The broken cache cascade (precompiled codegen / .mir assets / two
 *   incompatible binary formats / native mmap) is removed. The cascade is now:
 *   in-memory blueprint cache -> parse. The binary formats disagreed with each
 *   other and corrupted layouts on the second load; they return only when one
 *   format is rebuilt with round-trip tests.
 * - onError is always called on failure (previously the caller hung forever).
 * - The fake fallback that returned container.getChildAt(0) as "success" is
 *   gone: a failure is a failure.
 * - prefetch parses on a background thread with a fresh parser per item
 *   (the shared parser has instance-level buffers and is not re-entrant).
 */
internal class LayoutInflationService(
    private val parser: MoshiStreamingParser,
    private val compiler: BlueprintCompiler,
    private val blueprintCache: BlueprintCache,
    private val dispatchers: MorphoDispatchers = DefaultMorphoDispatchers,
    private val scope: CoroutineScope = CoroutineScope(dispatchers.default),
    private val config: InflationConfig = InflationConfig()
) {

    /**
     * Asynchronously inflates a layout from an input stream.
     * Parsing runs off the main thread; [onComplete] / [onError] are invoked
     * on the main thread. The stream is always closed.
     */
    fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onComplete: (View) -> Unit,
        onError: (Exception) -> Unit = {}
    ) {
        val context = container.context
        scope.launch {
            try {
                val blueprint: ViewBlueprint = if (cacheKey != null) {
                    blueprintCache.get(cacheKey) ?: parseAndCache(inputStream, cacheKey)
                } else {
                    inputStream.use { compiler.compile(parser.parse(it)) }
                }
                withContext(dispatchers.main) {
                    onComplete(show(container, blueprint))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Inflation failed", e)
                withContext(dispatchers.main) { onError(e) }
            }
        }
    }

    private fun parseAndCache(inputStream: InputStream, cacheKey: String): ViewBlueprint {
        val blueprint = inputStream.use { compiler.compile(parser.parse(it)) }
        blueprintCache.put(cacheKey, blueprint)
        return blueprint
    }

    /**
     * Synchronously inflates a layout on the calling thread.
     * Intended for tests and background precompute; never call on the main
     * thread for user-facing layouts.
     */
    /**
     * Shows [blueprint] in [container]. When the container already holds a tree that
     * Morpho inflated, the tree is patched in place with only the changes (incremental
     * reload: same view instances, no flicker, no state loss). Otherwise it is inflated
     * from scratch. Must run on the main thread.
     */
    private fun show(container: ViewGroup, blueprint: ViewBlueprint): View {
        if (container.childCount == 1) {
            val existing = container.getChildAt(0)
            val patched = runCatching { ViewPatcher(container.context).patch(existing, blueprint) }
                .onFailure { Log.w(TAG, "Incremental patch failed, rebuilding", it) }
                .getOrNull()
            if (patched != null) return patched
        }
        val view = ViewInflator(container.context).inflate(blueprint)
        releaseChildren(container)
        container.addView(view)
        return view
    }

    /** Returns a container's current children to the pool, deepest first (#11). */
    private fun releaseChildren(container: ViewGroup) {
        for (i in container.childCount - 1 downTo 0) {
            releaseRecursive(container.getChildAt(i))
        }
        container.removeAllViews()
    }

    private fun releaseRecursive(view: View) {
        if (view is ViewGroup) {
            for (i in view.childCount - 1 downTo 0) releaseRecursive(view.getChildAt(i))
            view.removeAllViews()
        }
        com.morpho.core.dispatch.EventDispatcher.evictView(view)
        val type = MorphoTags.getViewType(view)
        if (type != null) ViewPool.release(type, view)
    }

    fun inflateBlocking(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null
    ): InflationResult {
        return try {
            val blueprint: ViewBlueprint = if (cacheKey != null) {
                blueprintCache.get(cacheKey) ?: parseAndCache(inputStream, cacheKey)
            } else {
                inputStream.use { compiler.compile(parser.parse(it)) }
            }
            InflationResult.success(show(container, blueprint))
        } catch (e: Exception) {
            Log.e(TAG, "Inflation failed", e)
            InflationResult.failure(e)
        }
    }

    /**
     * Prefetches and caches a layout for later inflation. Parsing happens on
     * the service scope; no views are created.
     */
    fun prefetch(context: Context, inputStream: InputStream, cacheKey: String) {
        scope.launch {
            try {
                if (blueprintCache.contains(cacheKey)) return@launch
                inputStream.use { compiler.compile(parser.parse(it)) }
                    .let { blueprintCache.put(cacheKey, it) }
            } catch (e: Exception) {
                Log.w(TAG, "Prefetch failed for key: $cacheKey", e)
            }
        }
    }

    /**
     * Prefetches multiple layouts in parallel. Each item gets its own parser
     * and compiler instances because the parser keeps instance-level buffers.
     */
    fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>) {
        for ((key, stream) in inputs) {
            scope.launch {
                try {
                    if (blueprintCache.contains(key)) return@launch
                    val itemParser = MoshiStreamingParser()
                    val itemCompiler = BlueprintCompiler()
                    stream.use { itemCompiler.compile(itemParser.parse(it)) }
                        .let { blueprintCache.put(key, it) }
                } catch (e: Exception) {
                    Log.w(TAG, "Prefetch failed for key: $key", e)
                }
            }
        }
    }

    /**
     * Parses a blueprint without inflating.
     */
    fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> {
        return try {
            Result.success(inputStream.use { compiler.compile(parser.parse(it)) })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseBlueprint(json: String): Result<ViewBlueprint> =
        parseBlueprint(json.byteInputStream())

    /**
     * Returns cached blueprint if available.
     */
    fun getCachedBlueprint(key: String): ViewBlueprint? = blueprintCache.get(key)

    /**
     * Clears all caches.
     */
    fun clearCache() {
        blueprintCache.clear()
    }

    private companion object {
        const val TAG = "Morpho"
    }
}

/**
 * Simple cache interface for blueprints - enables testing and swapping implementations.
 */
internal interface BlueprintCache {
    fun get(key: String): ViewBlueprint?
    fun put(key: String, blueprint: ViewBlueprint)
    fun contains(key: String): Boolean
    fun clear()
}

/**
 * Default implementation using LRU map with max 128 entries.
 */
internal class LruBlueprintCache : BlueprintCache {
    private val map = LruMap<String, ViewBlueprint>(128)

    override fun get(key: String): ViewBlueprint? = synchronized(map) { map[key] }
    override fun put(key: String, blueprint: ViewBlueprint) = synchronized(map) { map[key] = blueprint }
    override fun contains(key: String): Boolean = synchronized(map) { map.containsKey(key) }
    override fun clear() = synchronized(map) { map.clear() }
}

/**
 * Simple LRU map implementation using LinkedHashMap internally.
 */
internal class LruMap<K, V>(private val maxSize: Int) {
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
 * Configuration for inflation behavior.
 *
 * enableBinaryCache / enablePrecompiled / enableMirAssets are kept as
 * deprecated no-ops so existing call sites keep compiling; the backing
 * formats were removed (see class docs). They return when one binary format
 * is rebuilt with round-trip tests.
 */
internal data class InflationConfig(
    @Deprecated("Binary cache formats were removed; this flag currently has no effect")
    val enableBinaryCache: Boolean = false,
    @Deprecated("Precompiled codegen is not wired into the build; this flag currently has no effect")
    val enablePrecompiled: Boolean = false,
    @Deprecated("MIR assets were removed; this flag currently has no effect")
    val enableMirAssets: Boolean = false,
    val enableRenderNodeFastPath: Boolean = false,
    val fallbackEnabled: Boolean = true
) {
    companion object {
        fun fromMorpho(
            enableBinaryCache: Boolean = false,
            enablePrecompiled: Boolean = false,
            enableMirAssets: Boolean = false,
            enableRenderNodeFastPath: Boolean = false,
            fallbackEnabled: Boolean = true
        ): InflationConfig {
            return InflationConfig(
                enableRenderNodeFastPath = enableRenderNodeFastPath,
                fallbackEnabled = fallbackEnabled
            )
        }
    }
}

/**
 * Result wrapper for inflation operations.
 */
internal sealed class InflationResult {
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
