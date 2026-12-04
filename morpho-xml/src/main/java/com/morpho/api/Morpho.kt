package com.morpho.api
import androidx.core.view.isNotEmpty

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

    @JvmStatic public var enableRenderNodeFastPath: Boolean
        get() = engine.enableRenderNodeFastPath
        set(value) {
            engine.enableRenderNodeFastPath = value
        }

    @JvmStatic public fun initialize(context: Context): Unit = engine.initialize(context)

    /**
     * Starts the one-time setup on a background thread and returns at once, so the first frame is not
     * held up by it. Async inflates wait for it on their own background thread; call [initialize] if
     * you need the setup finished before a synchronous inflate.
     */
    @JvmStatic public fun initializeAsync(context: Context): Unit = engine.initializeAsync(context)

    /**
     * Where `Include` and `ViewStub` layouts are read from, by name. Defaults to the app's assets
     * (name, then name.json, .mml, .xml). Return null for an unknown name.
     */
    @JvmStatic public fun setLayoutSource(opener: ((String) -> InputStream?)?) {
        com.morpho.core.inflate.LayoutSources.opener = opener
    }

    /**
     * Creates and attaches the fragments for the `Fragment` nodes under [root]. Pass the hosting
     * `FragmentActivity`. Returns one result per node (the fragment, or the reason it failed); a missing
     * class or a missing androidx.fragment never throws.
     */
    @JvmStatic public fun attachFragments(
        root: View,
        activity: android.app.Activity,
    ): List<Result<Any>> =
        com.morpho.core.inflate.FragmentHost
            .attach(root, activity)

    /**
     * Inflates a ViewStub left in the tree (a hidden container tagged with its layout), shows it, and
     * returns the inflated child. Fails if [stub] is not a stub or its layout cannot be opened.
     */
    @JvmStatic public fun inflateStub(stub: android.view.View): Result<View> {
        val name =
            (stub.tag as? String)
                ?.takeIf { it.startsWith(com.morpho.core.parser.IncludeResolver.STUB_TAG_PREFIX) }
                ?.removePrefix(com.morpho.core.parser.IncludeResolver.STUB_TAG_PREFIX)
                ?: return Result.failure(IllegalArgumentException("not a Morpho ViewStub"))
        val group = stub as? ViewGroup ?: return Result.failure(IllegalArgumentException("stub is not a container"))
        if (group.isNotEmpty()) return Result.success(group.getChildAt(0))
        val stream =
            com.morpho.core.inflate.LayoutSources.opener
                ?.invoke(name)
                ?: return Result.failure(IllegalStateException("layout '$name' could not be opened"))
        return inflateSync(group, stream).onSuccess { stub.visibility = View.VISIBLE }
    }

    @JvmStatic
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ): Unit = engine.inflateAsync(container, inputStream, cacheKey, onError, onComplete)

    /** Async inflate with data bindings; see [MorphoEngine.inflateAsync]. */
    @JvmStatic
    public fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String?,
        viewModel: Any?,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ): Unit = engine.inflateAsync(container, inputStream, cacheKey, viewModel, onError, onComplete)

    @JvmStatic
    @JvmOverloads
    public fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
    ): Result<View> = engine.inflateSync(container, inputStream, cacheKey)

    @JvmStatic
    @JvmOverloads
    public fun inflateWithBindings(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        viewModel: Any? = null,
    ): Result<View> = engine.inflateWithBindings(container, inputStream, cacheKey, viewModel)

    /**
     * Raw-bytes overloads. [bytes] may be MRPH binary (fastest, no text parsing),
     * JSON, MorphoML or Android layout XML; the format is detected from the content.
     */
    @JvmStatic
    @JvmOverloads
    public fun inflateSync(
        container: ViewGroup,
        bytes: ByteArray,
        cacheKey: String? = null,
    ): Result<View> = engine.inflateSync(container, java.io.ByteArrayInputStream(bytes), cacheKey)

    @JvmStatic
    @JvmOverloads
    public fun inflateAsync(
        container: ViewGroup,
        bytes: ByteArray,
        cacheKey: String? = null,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ): Unit = engine.inflateAsync(container, java.io.ByteArrayInputStream(bytes), cacheKey, onError, onComplete)

    /**
     * True when this process already holds the compiled plan for [cacheKey], so opening that
     * screen again needs no read and no parse. The plan is the resolved layout: view types,
     * attribute ids and already-typed values. Views are built from it fresh each time, because a
     * View has a single parent and cannot serve two live screens.
     */
    @JvmStatic public fun hasCompiled(cacheKey: String): Boolean = engine.hasCompiled(cacheKey)

    /**
     * Inflates [cacheKey] from the plan this process already holds, reading nothing. Falls back to
     * a parse error only if the plan is gone, so check [hasCompiled] first.
     */
    @JvmStatic
    @JvmOverloads
    public fun inflateCompiledAsync(
        container: ViewGroup,
        cacheKey: String,
        onError: (Exception) -> Unit = {},
        onComplete: (View) -> Unit = {},
    ): Unit = engine.inflateAsync(container, java.io.ByteArrayInputStream(ByteArray(0)), cacheKey, onError, onComplete)

    public fun parseBlueprint(bytes: ByteArray): Result<ViewBlueprint> = engine.parseBlueprint(java.io.ByteArrayInputStream(bytes))

    /**
     * Converts a layout in any supported text format to MRPH binary, and returns MRPH bytes
     * unchanged. Saving a layout this way means restoring it never re-parses text: the binary is
     * decoded in one forward pass. A document that cannot be converted is returned as it came in,
     * so saving never fails.
     */
    @JvmStatic public fun toBinary(bytes: ByteArray): ByteArray {
        if (com.morpho.core.parser.MorphoBinary.isBinary(bytes, bytes.size)) return bytes
        return try {
            val parser = com.morpho.core.parser.MoshiStreamingParser()
            val node = parser.parse(java.io.ByteArrayInputStream(bytes))
            com.morpho.core.parser.MorphoBinary.encode(node, parser.getDataBlock())
        } catch (e: Exception) {
            android.util.Log.w("Morpho", "Layout kept in its own format: MRPH conversion failed", e)
            bytes
        }
    }

    @JvmStatic public fun setViewModel(
        cacheKey: String,
        viewModel: Any,
    ): Unit = engine.setViewModel(cacheKey, viewModel)

    @JvmStatic public fun getBinder(cacheKey: String): ViewDataBinder? = engine.getBinder(cacheKey)

    @JvmStatic public fun rebind(cacheKey: String): Unit = engine.rebind(cacheKey)

    @JvmStatic public fun setBindingVariable(
        cacheKey: String,
        name: String,
        value: Any?,
    ): Unit = engine.setBindingVariable(cacheKey, name, value)

    public fun parseBlueprint(inputStream: InputStream): Result<ViewBlueprint> = engine.parseBlueprint(inputStream)

    public fun parseBlueprint(json: String): Result<ViewBlueprint> = engine.parseBlueprint(json)

    @JvmStatic public fun prefetch(
        context: Context,
        inputStream: InputStream,
        cacheKey: String,
    ): Unit = engine.prefetch(context, inputStream, cacheKey)

    @JvmStatic public fun prefetchAll(
        context: Context,
        inputs: List<Pair<String, InputStream>>,
    ): Unit = engine.prefetchAll(context, inputs)

    @JvmStatic public fun getCachedBlueprint(key: String): ViewBlueprint? = engine.getCachedBlueprint(key)

    @JvmStatic public fun getPackedAttrs(cacheKey: String): PackedAttributeArray? = engine.getPackedAttrs(cacheKey)

    @JvmStatic public fun setFallbackEnabled(enabled: Boolean): Unit = engine.setFallbackEnabled(enabled)

    @JvmStatic public fun clearCache(): Unit = engine.clearCache()

    /** Replaces how `@drawable/x`, `@anim/x`, `@style/x`, `@string/x` and other references become ids. */
    @JvmStatic public fun setResourceLookup(lookup: com.morpho.core.render.ResourceLookup) {
        com.morpho.core.render.MorphoResources.lookup = lookup
    }

    /** Builds a detached view tree from [blueprint], for example one list item per row. */
    @JvmStatic public fun inflate(
        context: Context,
        blueprint: ViewBlueprint,
    ): View =
        com.morpho.core.inflate
            .ViewInflator(context)
            .inflate(blueprint)
}
