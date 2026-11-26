package com.morpho.api

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import java.io.InputStream

/**
 * Static entry point for Morpho. Every call delegates to [engine], a
 * [MorphoEngine] built with its dependencies passed in the constructor.
 *
 * Existing `Morpho.xxx` call sites keep working. New code and tests can create
 * their own [MorphoEngine] instead of sharing this global one.
 */
public object Morpho {

    /** The default engine behind the static API. */
    @JvmStatic
    public val engine: MorphoEngine = MorphoEngine()

    @PublishedApi
    internal val parser: MoshiStreamingParser get() = engine.parser

    @PublishedApi
    internal val compiler: BlueprintCompiler get() = engine.compiler

    @JvmStatic public var enableBinaryCache: Boolean
        get() = engine.enableBinaryCache
        set(value) { engine.enableBinaryCache = value }

    @JvmStatic public var enablePrecompiled: Boolean
        get() = engine.enablePrecompiled
        set(value) { engine.enablePrecompiled = value }

    @JvmStatic public var enableMirAssets: Boolean
        get() = engine.enableMirAssets
        set(value) { engine.enableMirAssets = value }

    @JvmStatic public var enableRenderNodeFastPath: Boolean
        get() = engine.enableRenderNodeFastPath
        set(value) { engine.enableRenderNodeFastPath = value }

    @JvmStatic public fun initialize(context: Context): Unit = engine.initialize(context)

    @JvmStatic
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {}
    ): Unit = engine.inflateAsync(container, inputStream, cacheKey, onError, onComplete)

    @JvmStatic
    @JvmOverloads
    public fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null
    ): Result<View> = engine.inflateSync(container, inputStream, cacheKey)

    @JvmStatic
    @JvmOverloads
    public fun inflateWithBindings(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any? = null
    ): Result<View> = engine.inflateWithBindings(container, inputStream, cacheKey, viewModel)

    /**
     * Raw-bytes overloads. [bytes] may be MRPH binary (fastest, no text parsing),
     * JSON, MorphoML or Android layout XML; the format is detected from the content.
     */
    @JvmStatic
    @JvmOverloads
    public fun inflateSync(container: ViewGroup, bytes: ByteArray, cacheKey: String? = null): Result<View> =
        engine.inflateSync(container, java.io.ByteArrayInputStream(bytes), cacheKey)

    @JvmStatic
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        bytes: ByteArray,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {}
    ): Unit = engine.inflateAsync(container, java.io.ByteArrayInputStream(bytes), cacheKey, onError, onComplete)

    public fun parseBlueprint(bytes: ByteArray): Result<ViewBlueprint> =
        engine.parseBlueprint(java.io.ByteArrayInputStream(bytes))

    @JvmStatic public fun setViewModel(cacheKey: String, viewModel: Any): Unit = engine.setViewModel(cacheKey, viewModel)
    @JvmStatic public fun getBinder(cacheKey: String): ViewDataBinder? = engine.getBinder(cacheKey)
    @JvmStatic public fun rebind(cacheKey: String): Unit = engine.rebind(cacheKey)
    @JvmStatic public fun setBindingVariable(cacheKey: String, name: String, value: Any?): Unit =
        engine.setBindingVariable(cacheKey, name, value)

    public fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> = engine.parseBlueprint(inputStream)
    public fun parseBlueprint(json: String): Result<ViewBlueprint> = engine.parseBlueprint(json)

    @JvmStatic public fun prefetch(context: Context, inputStream: InputStream, cacheKey: String): Unit =
        engine.prefetch(context, inputStream, cacheKey)

    @JvmStatic public fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>): Unit =
        engine.prefetchAll(context, inputs)

    @JvmStatic public fun getCachedBlueprint(key: String): ViewBlueprint? = engine.getCachedBlueprint(key)
    @JvmStatic public fun getPackedAttrs(cacheKey: String): PackedAttributeArray? = engine.getPackedAttrs(cacheKey)

    @JvmStatic public fun setBinaryCacheEnabled(enabled: Boolean): Unit = engine.setBinaryCacheEnabled(enabled)
    @JvmStatic public fun setFallbackEnabled(enabled: Boolean): Unit = engine.setFallbackEnabled(enabled)
    @JvmStatic public fun clearCache(): Unit = engine.clearCache()

    /** Replaces how `@drawable/x`, `@anim/x`, `@style/x`, `@string/x` and other references become ids. */
    @JvmStatic public fun setResourceLookup(lookup: com.morpho.core.render.ResourceLookup) {
        com.morpho.core.render.MorphoResources.lookup = lookup
    }

    /** Builds a detached view tree from [blueprint], for example one list item per row. */
    @JvmStatic public fun inflate(context: Context, blueprint: ViewBlueprint): View =
        com.morpho.core.inflate.ViewInflator(context).inflate(blueprint)
}
