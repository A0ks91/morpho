package com.morpho.api

import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.inflate.RenderNodeFastPath
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.StreamingBlueprintReader
import com.morpho.core.parser.NativeBlueprintReader
import com.morpho.core.parser.BuiltMirLoader
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.HotLayoutTracker
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.TextViewAdapter
import com.morpho.view.adapter.ImageViewAdapter
import com.morpho.view.adapter.ButtonAdapter
import com.morpho.view.adapter.ScrollViewAdapter
import com.morpho.view.adapter.RecyclerViewAdapter
import com.morpho.view.adapter.MorphoTextureViewAdapter
import com.morpho.view.adapter.MorphoOptimizedViewGroupAdapter
import com.morpho.core.ir.IRCacheManager
import com.morpho.core.ir.IREncoder
import com.morpho.core.ir.IRDecoder
import com.morpho.generated.CompiledAdapters
import com.morpho.generated.CompiledAttributeSetters
import com.morpho.generated.PrecompiledBlueprints as GenBlueprints
import com.morpho.core.render.Attr
import com.morpho.core.parser.CompiledLayout
import com.morpho.core.events.ActionRegistry
import com.morpho.core.events.ToastAction
import com.morpho.core.pool.MemoryPressureManager
import com.morpho.core.pool.ViewPool
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.bind.BindingScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap

object Morpho {
    @PublishedApi
    internal val parser = MoshiStreamingParser()
    @PublishedApi
    internal val compiler = BlueprintCompiler()

    private val blueprints = object : LinkedHashMap<String, ViewBlueprint>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ViewBlueprint>?): Boolean {
            return size > 128
        }
    }
    private val scope = CoroutineScope(Dispatchers.Default)

    @Volatile
    private var isInitialized = false

    @Volatile
    @JvmStatic
    var enableBinaryCache = true

    @Volatile
    @JvmStatic
    var enablePrecompiled = true

    @Volatile
    @JvmStatic
    var enableMirAssets = true

    @Volatile
    private var fallbackEnabled = true

    @Volatile
    @JvmStatic
    var enableRenderNodeFastPath = true

    private const val TAG = "Morpho"

    @JvmStatic
    fun prefetchAll(context: Context, inputs: List<Pair<String, InputStream>>) {
        scope.launch {
            inputs.map { (key, stream) ->
                async { prefetch(context, stream, key) }
            }.awaitAll()
        }
    }

    @JvmStatic
    fun initialize(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            try {
                try { CompiledAdapters.registerAll() } catch (_: Exception) {}

                try { CompiledAttributeSetters.registerAll() } catch (_: Exception) {}

                ViewFactoryRegistry.register("TextView", TextViewAdapter())
                ViewFactoryRegistry.register("LinearLayout", LinearLayoutAdapter())
                ViewFactoryRegistry.register("ImageView", ImageViewAdapter())
                ViewFactoryRegistry.register("Button", ButtonAdapter())
                ViewFactoryRegistry.register("ScrollView", ScrollViewAdapter())
                ViewFactoryRegistry.register("RecyclerView", RecyclerViewAdapter())
                ViewFactoryRegistry.register("FrameLayout", MorphoOptimizedViewGroupAdapter())
                ViewFactoryRegistry.register("MorphoTextureView", MorphoTextureViewAdapter())

                ActionRegistry.register("toast", ToastAction())

                BuiltMirLoader.init()

                try {
                    val precompiled = GenBlueprints.getAllBlueprints()
                    if (precompiled.isNotEmpty()) {
                        ViewPool.warmupFromBlueprints(context, precompiled, 2)
                    }
                } catch (_: Exception) {}

                MemoryPressureManager.setLowMemoryListener {
                    synchronized(this) { blueprints.clear() }
                    BuiltMirLoader.clearCache()
                }

                if (enableRenderNodeFastPath) {
                    RenderNodeFastPath.setEnabled(true)
                }

                isInitialized = true
            } catch (e: Exception) {
                Log.e(TAG, "Initialization failed", e)
            }
        }
    }

    @JvmStatic
    fun prefetch(context: Context, inputStream: InputStream, cacheKey: String) {
        scope.launch {
            try {
                synchronized(blueprints) { if (blueprints.containsKey(cacheKey)) return@launch }

                if (enableMirAssets) {
                    BuiltMirLoader.loadFromAssets(context, cacheKey)?.let { bp ->
                        synchronized(blueprints) { blueprints[cacheKey] = bp }
                        HotLayoutTracker.recordAccess(cacheKey)
                        return@launch
                    }
                }

                var blueprint: ViewBlueprint? = null
                if (enableBinaryCache) {
                    val directBinary = IRCacheManager.loadDirectMapped(context, cacheKey)
                    if (directBinary == null) {
                        IRCacheManager.load(context, cacheKey)?.let { bytes ->
                            try {
                                blueprint = compiler.compile(IRDecoder.decode(bytes))
                            } catch (_: Exception) { }
                        }
                    }
                }
                if (blueprint == null) {
                    if (enableBinaryCache) {
                        val node = parser.parse(inputStream)
                        blueprint = compiler.compile(node)
                        try {
                            val ir = IREncoder.encode(node)
                            IRCacheManager.save(context, cacheKey, ir)
                        } catch (_: Exception) { }
                    } else {
                        blueprint = if (NativeBlueprintReader.isAvailable) {
                            NativeBlueprintReader(inputStream).read()
                        } else {
                            StreamingBlueprintReader(inputStream).read()
                        }
                    }
                }
                synchronized(blueprints) { blueprint?.let { blueprints[cacheKey] = it } }
                HotLayoutTracker.recordAccess(cacheKey)
            } catch (e: Exception) {
                Log.w(TAG, "Prefetch failed for key: $cacheKey", e)
            }
        }
    }

    @JvmStatic
    fun getPackedAttrs(cacheKey: String): PackedAttributeArray? {
        synchronized(blueprints) {
            return blueprints[cacheKey]?.packedAttrs
        }
    }

    @JvmStatic
    @JvmOverloads
    fun inflateAsync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null,
        onComplete: (View) -> Unit = {}
    ): Result<View> {
        val context = container.context
        return try {
            if (cacheKey != null) {
                synchronized(blueprints) {
                    blueprints[cacheKey]?.let { blueprint ->
                        val view = ViewInflator(context).inflate(blueprint)
                        container.addView(view)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(cacheKey)
                        return Result.success(view)
                    }
                }

                if (enablePrecompiled) {
                    try {
                        GenBlueprints.getBlueprint(cacheKey)?.let { blueprint ->
                            val view = ViewInflator(context).inflate(blueprint)
                            container.addView(view)
                            synchronized(blueprints) { blueprints[cacheKey] = blueprint }
                            onComplete(view)
                            HotLayoutTracker.recordAccess(cacheKey)
                            return Result.success(view)
                        }
                    } catch (_: Exception) { }
                }

                if (enableMirAssets) {
                    BuiltMirLoader.loadFromAssets(context, cacheKey)?.let { blueprint ->
                        val view = ViewInflator(context).inflate(blueprint)
                        container.addView(view)
                        synchronized(blueprints) { blueprints[cacheKey] = blueprint }
                        onComplete(view)
                        HotLayoutTracker.recordAccess(cacheKey)
                        return Result.success(view)
                    }
                }

                if (enableBinaryCache) {
                    val directBinary = IRCacheManager.loadDirectMapped(context, cacheKey)
                    if (directBinary != null) {
                        val view = com.morpho.core.inflate.DirectViewInflation.fromMappedBinary(context, directBinary).inflate(0)
                        container.addView(view)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(cacheKey)
                        return Result.success(view)
                    }

                    IRCacheManager.load(context, cacheKey)?.let { bytes ->
                        try {
                            val blueprint = compiler.compile(IRDecoder.decode(bytes))
                            val view = ViewInflator(context).inflate(blueprint)
                            container.addView(view)
                            synchronized(blueprints) { blueprints[cacheKey] = blueprint }
                            onComplete(view)
                            HotLayoutTracker.recordAccess(cacheKey)
                            return Result.success(view)
                        } catch (_: Exception) { }
                    }
                }
            }

            val blueprint: ViewBlueprint
            if (enableBinaryCache) {
                val node = parser.parse(inputStream)
                blueprint = compiler.compile(node)
                if (cacheKey != null) {
                    try {
                        val ir = IREncoder.encode(node)
                        IRCacheManager.save(context, cacheKey, ir)
                    } catch (_: Exception) { }
                }
            } else {
                if (enableMirAssets && cacheKey != null) {
                    val k = cacheKey
                    val mirBp = BuiltMirLoader.loadFromAssets(context, k)
                    if (mirBp != null) {
                        synchronized(blueprints) { blueprints[k] = mirBp }
                        val view = ViewInflator(context).inflate(mirBp)
                        container.addView(view)
                        onComplete(view)
                        HotLayoutTracker.recordAccess(k)
                        return Result.success(view)
                    }
                }
                blueprint = if (NativeBlueprintReader.isAvailable) {
                    NativeBlueprintReader(inputStream).read()
                } else {
                    StreamingBlueprintReader(inputStream).read()
                }
            }
            if (cacheKey != null) synchronized(blueprints) { blueprints[cacheKey] = blueprint }
            val view = ViewInflator(context).inflate(blueprint)
            container.addView(view)
            onComplete(view)
            if (cacheKey != null) HotLayoutTracker.recordAccess(cacheKey)
            Result.success(view)
        } catch (e: Exception) {
            Log.e(TAG, "Inflation failed", e)
            Result.failure(e)
        }
    }

    @JvmStatic
    @JvmOverloads
    fun inflateSync(
        container: ViewGroup,
        inputStream: InputStream,
        cacheKey: String? = null
    ): Result<View> {
        return try {
            val result = inflateAsync(container, inputStream, cacheKey) {}
            if (result.isSuccess) {
                result
            } else if (fallbackEnabled) {
                Result.success(container.getChildAt(0) ?: throw IllegalStateException("No view created"))
            } else {
                result
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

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

    @JvmStatic
    fun applyPatch(container: ViewGroup, patchJson: String): Result<Unit> {
        return try {
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val binders = ConcurrentHashMap<String, ViewDataBinder>()

    private fun compileWithData(inputStream: InputStream): CompiledLayout {
        val node = parser.parse(inputStream)
        val dataVars = parser.getDataBlock()?.variables ?: emptyMap()
        return compiler.compileWithBindings(node, dataVars)
    }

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
            val inflater = ViewInflator(container.context)
            val view = inflater.inflate(blueprint)

            if (cacheKey != null) {
                synchronized(blueprints) { blueprints[cacheKey] = blueprint }
            }

            if (viewModel != null || compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) ->
                    binder.setVariable(varName, Attr.fromString(varType))
                }
                if (viewModel != null) binder.bindViewModel(viewModel)
                compiled.bindings.forEach { (_, decls) ->
                    binder.bind(view, decls)
                }
                if (cacheKey != null) binders[cacheKey] = binder
            }

            container.addView(view)
            Result.success(view)
        } catch (e: Exception) {
            Log.e(TAG, "Binding inflation failed", e)
            Result.failure(e)
        }
    }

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
            val inflater = ViewInflator(container.context)
            val view = inflater.inflate(blueprint)

            if (compiled.bindings.isNotEmpty()) {
                val binder = ViewDataBinder()
                compiled.dataVariables.forEach { (varName, varType) ->
                    binder.setVariable(varName, Attr.fromString(varType))
                }
                compiled.bindings.forEach { (_, decls) ->
                    binder.bind(view, decls)
                }
                if (cacheKey != null) binders[cacheKey] = binder
            }

            container.addView(view)
            Result.success(view)
        } catch (e: Exception) {
            Log.e(TAG, "Scope inflation failed", e)
            Result.failure(e)
        }
    }

    @JvmStatic
    fun setViewModel(cacheKey: String, viewModel: Any) {
        binders[cacheKey]?.bindViewModel(viewModel)
    }

    @JvmStatic
    fun getBinder(cacheKey: String): ViewDataBinder? = binders[cacheKey]

    @JvmStatic
    fun rebind(cacheKey: String) {
        binders[cacheKey]?.rebindAll()
    }

    @JvmStatic
    fun setBindingVariable(cacheKey: String, name: String, value: Any?) {
        binders[cacheKey]?.setVariable(name, value)
    }

    @JvmStatic
    fun setBinaryCacheEnabled(enabled: Boolean) {
        enableBinaryCache = enabled
    }

    @JvmStatic
    fun setFallbackEnabled(enabled: Boolean) {
        fallbackEnabled = enabled
    }

    @JvmStatic
    fun getCachedBlueprint(key: String): ViewBlueprint? = synchronized(blueprints) { blueprints[key] }

    @JvmStatic
    fun clearCache() {
        synchronized(blueprints) { blueprints.clear() }
        BuiltMirLoader.clearCache()
    }
}

class InflateException @JvmOverloads constructor(message: String, cause: Throwable? = null) : Exception(message, cause)
