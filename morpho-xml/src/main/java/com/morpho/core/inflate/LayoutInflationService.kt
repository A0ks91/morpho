package com.morpho.core.inflate

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.concurrent.DefaultMorphoDispatchers
import com.morpho.core.concurrent.MorphoDispatchers
import com.morpho.core.init.GeneratedCodeHooks
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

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
 * - every parse uses a fresh parser: the data block lives on the parser
 *   instance, so a shared parser races under parallel parses (F11).
 */
public class LayoutInflationService(
    private val compiler: BlueprintCompiler,
    private val blueprintCache: BlueprintCache,
    private val dispatchers: MorphoDispatchers = DefaultMorphoDispatchers,
    private val scope: CoroutineScope = CoroutineScope(dispatchers.default),
) {
    /**
     * Runs on the background thread after parsing and before the main-thread view creation. The engine
     * uses it to finish its one-time setup (widget registration) there, so the main thread never waits
     * for setup that a background warm-up is still doing.
     */
    @Volatile public var beforeShow: ((Context) -> Unit)? = null

    /**
     * True when a view patch targets this key, either directly or through the document `"name"` the
     * precompiled layout under this key declared at build time (GeneratedCodeHooks.precompiledDocumentName).
     * A patched key must re-parse, never serve a cached or precompiled blueprint.
     */
    private fun hasPatch(cacheKey: String): Boolean =
        com.morpho.core.inflate.ViewPatches.patch(cacheKey) != null ||
            GeneratedCodeHooks.precompiledDocumentName(cacheKey)?.let { com.morpho.core.inflate.ViewPatches.patch(it) != null } == true

    /**
     * Asynchronously inflates a layout from an input stream.
     * Parsing runs off the main thread; [onComplete] / [onError] are invoked
     * on the main thread. The stream is always closed.
     */
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onComplete: (View) -> Unit,
        onError: (Exception) -> Unit = {},
    ): Unit = inflateAsync(container, inputStream, cacheKey, null, onComplete, onError)

    /**
     * Asynchronously inflates and, when the layout declares bindings (or a [viewModel]
     * is given), applies them. [onBound] receives the inflated view and its compiled
     * layout on the main thread so the caller can register a binder.
     */
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any?,
        onComplete: (View) -> Unit,
        onError: (Exception) -> Unit = {},
        onBound: ((View, com.morpho.core.parser.CompiledLayout, String?) -> Unit)? = null,
    ) {
        val context = container.context
        scope.launch {
            try {
                val inflateAt = android.os.SystemClock.uptimeMillis()
                com.morpho.core.startup.MorphoStartup.mark("inflate-begin")
                val compiled: com.morpho.core.parser.CompiledLayout =
                    if (cacheKey != null) {
                        // A view patch registered for this key makes every cached or precompiled
                        // blueprint stale: the patch exists only as tree ops, so the layout is
                        // re-parsed and the ops applied (patches win over speed).
                        val patched = hasPatch(cacheKey)
                        val cacheAt = android.os.SystemClock.uptimeMillis()
                        val cached =
                            synchronized(compiledCacheLock) {
                                compiledCache[cacheKey]
                                    ?.takeIf { it.generation == com.morpho.core.inflate.ViewPatches.generation }
                                    ?.compiled
                            }
                        com.morpho.core.startup.MorphoStartup.span("cache-lookup", cacheAt)
                        com.morpho.core.startup.MorphoStartup.mark(if (cached != null) "cache-hit" else "cache-miss")
                        (
                            cached
                                ?: if (patched) null else GeneratedCodeHooks.precompiledLayout(cacheKey)
                        )?.also { closeQuietly(inputStream) }
                            ?: parseAndCacheCompiled(inputStream, cacheKey)
                    } else {
                        parseFresh(inputStream, null)
                    }
                com.morpho.core.startup.MorphoStartup.span("parse", inflateAt)
                beforeShow?.invoke(context)
                val showAt = android.os.SystemClock.uptimeMillis()
                withContext(dispatchers.main) {
                    val view = show(container, compiled.blueprint, cacheKey)
                    com.morpho.core.startup.MorphoStartup.span("build-views", showAt)
                    onBound?.invoke(view, compiled, cacheKey)
                    onComplete(view)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e // cancelled: not a failure to report
            } catch (e: Exception) {
                Log.e(TAG, "Inflation failed", e)
                withContext(dispatchers.main) { onError(e) }
            }
        }
    }

    // Bindings are part of the compiled layout, so both are cached together.
    // Synchronized: the service is a shared engine-level instance and async
    // inflates hit this map from background threads (full review F2).
    // The generation snapshots ViewPatches.generation: registering a view patch bumps it
    // and stale entries miss on read.
    private class CachedCompiled(
        val compiled: com.morpho.core.parser.CompiledLayout,
        val generation: Int,
    )

    private val compiledCache =
        object : LinkedHashMap<String, CachedCompiled>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedCompiled>?): Boolean =
                size > 64
        }
    private val compiledCacheLock = Any()

    private fun parseAndCacheCompiled(
        inputStream: InputStream,
        cacheKey: String,
    ): com.morpho.core.parser.CompiledLayout {
        val compiled = parseFresh(inputStream, cacheKey)
        storeBlueprint(cacheKey, compiled.blueprint)
        synchronized(compiledCacheLock) { compiledCache[cacheKey] = CachedCompiled(compiled, com.morpho.core.inflate.ViewPatches.generation) }
        return compiled
    }

    /**
     * Parses with a fresh parser and compiles with its data block. The data
     * block lives on the parser instance, so sharing the engine parser raced
     * under parallel parses (full review F11); a fresh parser per parse also
     * lets the async path hand data-variable defaults to the compiler like
     * the sync path does.
     */
    private fun parseFresh(
        inputStream: InputStream,
        patchKey: String?,
    ): com.morpho.core.parser.CompiledLayout {
        val readAt = android.os.SystemClock.uptimeMillis()
        val bytes = inputStream.use { it.readBytes() }
        com.morpho.core.startup.MorphoStartup.span("read-bytes", readAt)
        com.morpho.core.startup.MorphoStartup.value("document-bytes", bytes.size.toLong())
        // A version 6 document already carries the compiled plan: no tree, no compiler, and nothing to cache on the
        // way in. The plan names the catalogs it was written against, so a document from another build is refused
        // by PlanDocument rather than read with ids that mean something else.
        if (com.morpho.core.parser.PlanDocument.isPlan(bytes)) {
            val decodeAt = android.os.SystemClock.uptimeMillis()
            val content = com.morpho.core.parser.PlanDocument.decode(bytes)!!
            com.morpho.core.startup.MorphoStartup.span("plan-decode", decodeAt)
            com.morpho.core.startup.MorphoStartup.value("plan-nodes", countNodes(content.roots.first()).toLong())
            return com.morpho.core.parser.CompiledLayout(content.roots.first(), content.variables, content.bindings)
        }
        // The same text seen before is decoded from MRPH binary instead of parsed again. The cached
        // entry is the tree before includes are expanded, so an include is still resolved per load.
        // View patches apply after expansion, keyed by the layout's cache key or its own document
        // name when it declares one (ViewPatches.apply falls back to it), so even keyless inflates
        // of a self-named layout are patched.
        val parseAt = android.os.SystemClock.uptimeMillis()
        val cached = LayoutBinaryCache.readEntry(bytes)
        val node: com.morpho.core.parser.LayoutNode
        val data: com.morpho.core.parser.MoshiStreamingParser.DataBlock?
        if (cached != null) {
            node = com.morpho.core.inflate.ViewPatches.apply(patchKey, LayoutSources.expand(cached.node))
            data = cached.data
        } else {
            val p = MoshiStreamingParser()
            val parsed = p.parse(bytes.inputStream())
            data = p.getDataBlock()
            LayoutBinaryCache.write(bytes, parsed, data)
            node = com.morpho.core.inflate.ViewPatches.apply(patchKey, LayoutSources.expand(parsed))
        }
        com.morpho.core.startup.MorphoStartup.span("tree-parse", parseAt)
        val compileAt = android.os.SystemClock.uptimeMillis()
        val compiled = compiler.compileWithBindings(node, data?.variables ?: emptyMap())
        com.morpho.core.startup.MorphoStartup.span("compile", compileAt)
        com.morpho.core.startup.MorphoStartup.value("tree-nodes", countNodes(compiled.blueprint).toLong())
        return compiled
    }

    /** Nodes in a tree, so a cold-start line can be read against the screen it describes. */
    private fun countNodes(frame: com.morpho.core.parser.ViewFrame): Int {
        var n = 1
        for (child in frame.children) n += countNodes(child)
        return n
    }

    private fun parseAndCache(
        inputStream: InputStream,
        cacheKey: String,
    ): ViewBlueprint = parseAndCacheCompiled(inputStream, cacheKey).blueprint

    /** Stores a blueprint with the current view-patch generation stamped, like a parse would. */
    public fun cacheBlueprint(
        key: String,
        blueprint: ViewBlueprint,
    ): Unit = storeBlueprint(key, blueprint)

    /**
     * Shows [blueprint] in [container]. When the container already holds a tree that
     * Morpho inflated, the tree is patched in place with only the changes (incremental
     * reload: same view instances, no flicker, no state loss). Otherwise it is inflated
     * from scratch. Must run on the main thread.
     */
    private fun show(
        container: ViewGroup,
        blueprint: ViewBlueprint,
        cacheKey: String? = null,
    ): View {
        // A binding's last value is replayed before the tree is built, so a restored screen shows
        // real content on its first frame instead of an empty view waiting for data.
        val effective = withRememberedValues(blueprint, cacheKey)
        if (container.childCount == 1) {
            val existing = container.getChildAt(0)
            val patched =
                runCatching { ViewPatcher(container.context).patch(existing, effective) }
                    .onFailure { Log.w(TAG, "Incremental patch failed, rebuilding", it) }
                    .getOrNull()
            if (patched != null) return patched
        }
        val view = ViewInflator(container.context).inflate(effective)
        releaseChildren(container)
        container.addView(view)
        return view
    }

    /**
     * Replays the values bindings applied last time onto [blueprint], so the first frame after a
     * restore shows real content. Only attributes the blueprint already declares are overridden: a
     * remembered id the layout does not carry is ignored rather than invented, so a changed layout
     * can never have a stale value pushed into an unrelated attribute.
     */
    private fun withRememberedValues(
        blueprint: ViewBlueprint,
        cacheKey: String?,
    ): ViewBlueprint {
        if (cacheKey == null) return blueprint
        val values = com.morpho.api.MorphoBindingValues.snapshot(cacheKey)
        if (values.isEmpty()) return blueprint
        var attrs = blueprint.attrs
        var typed = blueprint.typedAttrs
        var packed = blueprint.packedAttrs
        var changed = false
        for ((attrId, value) in values) {
            // The packed store is what the int/float/bool getters read first, so a replay that
            // skipped it would be invisible there: override it too when it holds the attribute.
            val p = packed
            if (p != null && p.hasKey(attrId)) {
                packed = overridePacked(p, attrId, value)
                changed = true
            }
            val t = typed
            if (t != null && t.hasKey(attrId)) {
                // A remembered value lands in the bucket its runtime type picks, so a binding that
                // resolved a Double for a float attribute (or a Long for an int one) would slip into
                // the string bucket and never replay. Narrowing to the bucket's type keeps it.
                val narrowed =
                    when {
                        value is Double && t.floatKeys.binarySearch(attrId) >= 0 -> value.toFloat()
                        value is Long && value >= Int.MIN_VALUE && value <= Int.MAX_VALUE &&
                            t.intKeys.binarySearch(attrId) >= 0 -> value.toInt()
                        else -> value
                    }
                typed = overrideTyped(t, attrId, narrowed)
                changed = true
            } else if (attrs.indexOfKey(attrId) >= 0) {
                if (attrs === blueprint.attrs) attrs = blueprint.attrs.clone()
                attrs.put(attrId, value)
                changed = true
            }
        }
        if (!changed) return blueprint
        return blueprint.copy(attrs = attrs, typedAttrs = typed, packedAttrs = packed)
    }

    /**
     * Rebuilds a packed array with one attribute replaced. The value keeps the same packing the
     * compiler uses; a value that cannot be packed (a String) drops the entry instead, so the
     * packed store never answers a getter with a stale value the sparse and typed stores disagree
     * with.
     */
    private fun overridePacked(
        packed: com.morpho.core.parser.PackedAttributeArray,
        attrId: Int,
        value: Any?,
    ): com.morpho.core.parser.PackedAttributeArray {
        if (!packed.hasKey(attrId)) return packed
        val tagValue: Pair<Int, Int>? =
            when (value) {
                is Int -> 0 to value
                is Float -> 1 to value.toRawBits()
                is Boolean -> 2 to if (value) 1 else 0
                is Double -> 1 to value.toFloat().toRawBits()
                is Long -> 0 to value.toInt()
                else -> null
            }
        val old = packed.pairs
        val out = LongArray(if (tagValue == null) old.size - 1 else old.size)
        var n = 0
        for (pair in old) {
            if (((pair ushr 32).toInt() ushr 2) != attrId) out[n++] = pair
        }
        if (tagValue != null) out[n++] = com.morpho.core.parser.PackedAttributeArray.packPair(attrId, tagValue.first, tagValue.second)
        val result = if (n == out.size) out else out.copyOf(n)
        com.morpho.core.parser.PackedAttributeArray.sortPairsByKey(result)
        return com.morpho.core.parser.PackedAttributeArray.fromSortedPairs(result)
    }

    /**
     * Rebuilds a typed array with one attribute replaced. TypedAttributeArray is immutable and
     * packed by type, so the entry is replaced in its own type bucket and the arrays are rebuilt
     * sorted, which is what its binary-search getters require.
     */
    private fun overrideTyped(
        typed: com.morpho.core.parser.TypedAttributeArray,
        attrId: Int,
        value: Any?,
    ): com.morpho.core.parser.TypedAttributeArray {
        val cap = typed.intKeys.size + typed.floatKeys.size + typed.stringKeys.size + typed.boolKeys.size + 1
        val ids = ArrayList<Int>(cap)
        val vals = ArrayList<Any?>(cap)
        for (i in typed.intKeys.indices) {
            ids.add(typed.intKeys[i])
            vals.add(typed.intValues[i])
        }
        for (i in typed.floatKeys.indices) {
            ids.add(typed.floatKeys[i])
            vals.add(typed.floatValues[i])
        }
        for (i in typed.stringKeys.indices) {
            ids.add(typed.stringKeys[i])
            vals.add(typed.stringValues[i])
        }
        for (i in typed.boolKeys.indices) {
            ids.add(typed.boolKeys[i])
            vals.add(typed.boolValues[i])
        }
        val at = ids.indexOf(attrId)
        if (at >= 0) {
            vals[at] = value
        } else {
            ids.add(attrId)
            vals.add(value)
        }
        val order = ids.indices.sortedBy { ids[it] }
        val outIds = IntArray(order.size) { ids[order[it]] }
        val outVals = arrayOfNulls<Any>(order.size)
        for (i in order.indices) outVals[i] = vals[order[i]]
        return com.morpho.core.parser.TypedAttributeArray.fromIdsAndValues(outIds, outVals, order.size)
    }

    /** Returns a container's current children to the pool, deepest first (#11). */
    private fun releaseChildren(container: ViewGroup) {
        for (i in container.childCount - 1 downTo 0) {
            ViewInflator.release(container.getChildAt(i))
        }
        container.removeAllViews()
    }

    /**
     * Synchronously inflates a layout on the calling thread. Intended for tests and background
     * precompute; never call on the main thread for user-facing layouts.
     */
    public fun inflateBlocking(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
    ): InflationResult =
        try {
            val blueprint: ViewBlueprint =
                if (cacheKey != null) {
                    // A view patch on this key wins over every cache and the precompiled blueprint.
                    (cachedBlueprint(cacheKey) ?: if (!hasPatch(cacheKey)) GeneratedCodeHooks.precompiledBlueprint(cacheKey) else null)
                        ?.also { closeQuietly(inputStream) }
                        ?: parseAndCache(inputStream, cacheKey)
                } else {
                    parseFresh(inputStream, null).blueprint
                }
            InflationResult.success(show(container, blueprint, cacheKey))
        } catch (e: Exception) {
            Log.e(TAG, "Inflation failed", e)
            InflationResult.failure(e)
        }

    /**
     * Prefetches and caches a layout for later inflation. Parsing happens on
     * the service scope; no views are created.
     */
    public fun prefetch(
        context: Context,
        inputStream: InputStream,
        cacheKey: String,
    ) {
        scope.launch {
            try {
                // Already cached or precompiled: no parse needed, but the stream is still ours to close.
                // A view patch on this key prefetches the patched layout instead.
                val patched = hasPatch(cacheKey)
                if (!patched && (cachedBlueprint(cacheKey) != null || GeneratedCodeHooks.precompiledBlueprint(cacheKey) != null)) {
                    closeQuietly(inputStream)
                    return@launch
                }
                parseFresh(inputStream, cacheKey)
                    .blueprint
                    .let { storeBlueprint(cacheKey, it) }
            } catch (e: Exception) {
                Log.w(TAG, "Prefetch failed for key: $cacheKey", e)
            }
        }
    }

    /**
     * Prefetches multiple layouts in parallel. Each item gets its own parser
     * and compiler instances because the parser keeps instance-level buffers.
     */
    public fun prefetchAll(
        context: Context,
        inputs: List<Pair<String, InputStream>>,
    ) {
        // One path for every prefetch: the same parse, include expansion, patches and generation
        // stamp as a normal load. A private parse here stored blueprints with includes unexpanded.
        for ((key, stream) in inputs) prefetch(context, stream, key)
    }

    /**
     * Parses a blueprint without inflating.
     */
    public fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> =
        try {
            Result.success(parseFresh(inputStream, null).blueprint)
        } catch (e: com.morpho.core.error.MorphoException) {
            Result.failure(e)
        } catch (e: Exception) {
            // Nothing raw crosses the API: an unexpected failure becomes a typed parse error with the cause kept.
            Result.failure(com.morpho.core.error.MorphoParseException(message = "Layout could not be parsed: ${e.message ?: e.javaClass.simpleName}", cause = e))
        }

    public fun parseBlueprint(json: String): Result<ViewBlueprint> = parseBlueprint(json.byteInputStream())

    /**
     * Returns cached blueprint if available.
     */
    public fun getCachedBlueprint(key: String): ViewBlueprint? = cachedBlueprint(key)

    /**
     * True when a compiled plan for [key] is already in this process, so opening it again needs
     * no read and no parse. Callers use this to skip reading the saved bytes at all: the plan
     * already holds view types, attribute ids and typed values, so there is nothing left to parse.
     */
    public fun hasCompiled(key: String): Boolean =
        synchronized(compiledCacheLock) {
            compiledCache[key]?.generation == com.morpho.core.inflate.ViewPatches.generation
        }

    /**
     * Clears all caches.
     */
    public fun clearCache() {
        blueprintCache.clear()
        synchronized(compiledCacheLock) {
            compiledCache.clear()
            cacheGenerations.clear()
        }
    }

    // The generation a blueprintCache entry was stored under; a view patch change bumps
    // ViewPatches.generation and the entry misses on its next read (kept under compiledCacheLock).
    private val cacheGenerations = HashMap<String, Int>()

    private fun cachedBlueprint(key: String): ViewBlueprint? {
        val bp = blueprintCache.get(key) ?: return null
        return synchronized(compiledCacheLock) {
            bp.takeIf { cacheGenerations[key] == com.morpho.core.inflate.ViewPatches.generation }
        }
    }

    private fun storeBlueprint(
        key: String,
        blueprint: ViewBlueprint,
    ) {
        blueprintCache.put(key, blueprint)
        synchronized(compiledCacheLock) {
            // blueprintCache evicts on its own; without a cap this map kept every key ever stored.
            // Clearing only makes those entries miss once and re-parse, which is always correct.
            if (cacheGenerations.size >= MAX_GENERATIONS) cacheGenerations.clear()
            cacheGenerations[key] = com.morpho.core.inflate.ViewPatches.generation
        }
    }

    private fun closeQuietly(stream: InputStream) {
        try {
            stream.close()
        } catch (_: java.io.IOException) {
        }
    }

    private companion object {
        const val TAG = "Morpho"
        const val MAX_GENERATIONS = 512
    }
}

/**
 * Simple cache interface for blueprints - enables testing and swapping implementations.
 */
public interface BlueprintCache {
    public fun get(key: String): ViewBlueprint?

    public fun put(
        key: String,
        blueprint: ViewBlueprint,
    )

    public fun contains(key: String): Boolean

    public fun clear()
}

/**
 * Result wrapper for inflation operations.
 */
public sealed class InflationResult {
    public data class Success(
        val view: View,
    ) : InflationResult()

    public data class Failure(
        val exception: Exception,
    ) : InflationResult()

    public companion object {
        public fun success(view: View): Success = Success(view)

        public fun failure(e: Exception): Failure = Failure(e)
    }

    public val isSuccess: Boolean get() = this is Success
    public val isFailure: Boolean get() = this is Failure
    public val viewOrNull: View? get() = if (this is Success) view else null
    public val exceptionOrNull: Exception? get() = if (this is Failure) exception else null
}
