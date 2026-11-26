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
object Morpho {

    /** The default engine behind the static API. */
    @JvmStatic
    val engine: MorphoEngine = MorphoEngine()

    @PublishedApi
    internal val parser: MoshiStreamingParser get() = engine.parser

    @PublishedApi
    internal val compiler: BlueprintCompiler get() = engine.compiler

    @JvmStatic var enableBinaryCache: Boolean
        get() = engine.enableBinaryCache
        set(value) { engine.enableBinaryCache = value }

    @JvmStatic var enablePrecompiled: Boolean
        get() = engine.enablePrecompiled
        set(value) { engine.enablePrecompiled = value }

    @JvmStatic var enableMirAssets: Boolean
        get() = engine.enableMirAssets
        set(value) { engine.enableMirAssets = value }

    @JvmStatic var enableRenderNodeFastPath: Boolean
        get() = engine.enableRenderNodeFastPath
        set(value) { engine.enableRenderNodeFastPath = value }

    @JvmStatic fun initialize(context: Context) = engine.initialize(context)

    @JvmStatic
    @JvmOverloads
    fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {}
    ) = engine.inflateAsync(container, inputStream, cacheKey, onError, onComplete)

    @JvmStatic
    @JvmOverloads
    fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null
    ): Result<View> = engine.inflateSync(container, inputStream, cacheKey)

    @JvmStatic
    @JvmOverloads
    fun inflateWithBindings(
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
    fun inflateSync(container: ViewGroup, bytes: ByteArray, cacheKey: String? = null): Result<View> =
        engine.inflateSync(container, java.io.ByteArrayInputStream(bytes), cacheKey)

    @JvmStatic
    @JvmOverloads
    fun inflateAsync(
        container: ViewGroup,
        bytes: ByteArray,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {}
    ) = engine.inflateAsync(container, java.io.ByteArrayInputStream(bytes), cacheKey, onError, onComplete)

    fun parseBlueprint(bytes: ByteArray): Result<ViewBlueprint> =
        engine.parseBlueprint(java.io.ByteArrayInputStream(bytes))

    @JvmStatic fun setViewModel(cacheKey: String, viewModel: Any) = engine.setViewModel(cacheKey, viewModel)
    @JvmStatic fun getBinder(cacheKey: String): ViewDataBinder? = engine.getBinder(cacheKey)
    @JvmStatic fun rebind(cacheKey: String) = engine.rebind(cacheKey)
    @JvmStatic fun setBindingVariable(cacheKey: String, name: String, value: Any?) =
        engine.setBindingVariable(cacheKey, name, value)

    fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> = engine.parseBlueprint(inputStream)
    fun parseBlueprint(json: String): Result<ViewBlueprint> = engine.parseBlueprint(json)

    @JvmStatic fun prefetch(context: Context, inputStream: InputStream, cacheKey: String) =
        engine.prefetch(context, inputStream, cacheKey)

    @JvmStatic fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>) =
        engine.prefetchAll(context, inputs)

    @JvmStatic fun getCachedBlueprint(key: String): ViewBlueprint? = engine.getCachedBlueprint(key)
    @JvmStatic fun getPackedAttrs(cacheKey: String): PackedAttributeArray? = engine.getPackedAttrs(cacheKey)

    @JvmStatic fun setBinaryCacheEnabled(enabled: Boolean) = engine.setBinaryCacheEnabled(enabled)
    @JvmStatic fun setFallbackEnabled(enabled: Boolean) = engine.setFallbackEnabled(enabled)
    @JvmStatic fun clearCache() = engine.clearCache()
}
