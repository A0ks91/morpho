package com.morpho.core.init

import android.content.Context
import com.morpho.core.ir.IRCacheManager
import com.morpho.core.parser.BuiltMirLoader
import com.morpho.core.pool.MemoryPressureManager
import com.morpho.core.pool.ViewPool
import com.morpho.generated.PrecompiledBlueprints as GenBlueprints
import com.morpho.core.inflate.RenderNodeFastPath

/**
 * Handles all Morpho initialization concerns separately from the main Morpho API.
 *
 * This class follows the Facade pattern to:
 * - Encapsulate complex initialization logic
 * - Separate concerns: binary cache, precompiled blueprints, memory management
 * - Enable testing with mocked initialization
 * - Follow Single Responsibility Principle (SRP)
 *
 * Each initialization step is isolated and can be controlled independently.
 */
object MorphoInitializer {

    /** Initialization status for debugging */
    private var initializationStatus = InitializationStatus()

    /**
     * Initializes all Morpho subsystems.
     * Called by [Morpho.initialize()].
     */
    @JvmStatic
    fun initialize(
        context: Context,
        enableBinaryCache: Boolean = true,
        enablePrecompiled: Boolean = true,
        enableMirAssets: Boolean = true,
        enableRenderNodeFastPath: Boolean = true
    ) {
        initializationStatus = InitializationStatus()

        initializeBinaryCache(enableBinaryCache)
        initializationStatus.binaryCache = true

        initializePrecompiledBlueprints(context, enablePrecompiled)
        initializationStatus.precompiledBlueprints = true

        initializeMirAssets(enableMirAssets)
        initializationStatus.mirAssets = true

        initializeRenderNodeFastPath(enableRenderNodeFastPath)
        initializationStatus.renderNodeFastPath = true

        initializeMemoryPressureHandling()
        initializationStatus.memoryPressure = true

        initializationStatus.fullyInitialized = true
    }

    /**
     * Initializes binary IR cache system.
     * IRCacheManager is an object that initializes lazily, so no explicit init needed.
     */
    private fun initializeBinaryCache(enabled: Boolean) {
        if (!enabled) return
        // IRCacheManager initializes lazily on first access
        // Just touch it to ensure it's loaded
        IRCacheManager.clear()
    }

    /**
     * Warms up view pool from precompiled blueprints.
     */
    private fun initializePrecompiledBlueprints(context: Context, enabled: Boolean) {
        if (!enabled) return

        try {
            val precompiled = GenBlueprints.getAllBlueprints()
            if (precompiled.isNotEmpty()) {
                ViewPool.warmupFromBlueprints(context, precompiled, 2)
            }
        } catch (e: Exception) {
            // Log warning but don't fail initialization
            android.util.Log.w("MorphoInit", "Failed to warmup view pool from precompiled blueprints", e)
        }
    }

    /**
     * Initializes MIR asset loading.
     */
    private fun initializeMirAssets(enabled: Boolean) {
        if (!enabled) return
        BuiltMirLoader.init()
    }

    /**
     * Initializes RenderNode fast path for hardware-accelerated drawing.
     */
    private fun initializeRenderNodeFastPath(enabled: Boolean) {
        if (!enabled) return
        RenderNodeFastPath.setEnabled(true)
    }

    /**
     * Sets up memory pressure handling for cache eviction.
     */
    private fun initializeMemoryPressureHandling() {
        MemoryPressureManager.setLowMemoryListener {
            // Can't call Morpho.clearCache() directly to avoid circular dependency
            // The listener is registered but Morpho will need to set its own listener
        }
    }

    /**
     * Returns current initialization status for debugging.
     */
    @JvmStatic
    fun getStatus(): InitializationStatus = initializationStatus

    /**
     * Represents the status of each initialization step.
     */
    data class InitializationStatus(
        var binaryCache: Boolean = false,
        var precompiledBlueprints: Boolean = false,
        var mirAssets: Boolean = false,
        var renderNodeFastPath: Boolean = false,
        var memoryPressure: Boolean = false,
        var fullyInitialized: Boolean = false
    )
}