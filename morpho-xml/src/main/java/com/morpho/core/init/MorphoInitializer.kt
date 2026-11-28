package com.morpho.core.init

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import com.morpho.core.inflate.RenderNodeFastPath
import com.morpho.core.pool.MemoryPressureManager

/**
 * Handles initialization of Morpho subsystems.
 * Separated from the [com.morpho.api.Morpho] object for Single Responsibility.
 *
 * Initialization performs real work only:
 * - render-node fast path (off by default; the compositor it needs was removed
 *   in review round 2)
 * - memory-pressure wiring via [ComponentCallbacks2] on the application context
 *
 * The binary cache / precompiled / MIR subsystems were deleted in review
 * rounds 1-3 (one parser, one format), so no cache clearing happens here:
 * caches are only cleared in response to real memory pressure.
 */
public object MorphoInitializer {
    private const val TAG = "MorphoInitializer"
    private val callbacksRegistered =
        java.util.concurrent.atomic
            .AtomicBoolean(false)

    /**
     * Initializes Morpho subsystems.
     *
     * @param context Android context
     * @param enableRenderNodeFastPath Enable RenderNode fast path (default false).
     *   Returns false from the status when the fast path is not available.
     */
    public fun initialize(
        context: Context,
        enableRenderNodeFastPath: Boolean = false,
    ): InitializationStatus {
        var renderNodeEnabled = false

        // RenderNode fast path: off by default and never reported as enabled
        // when the underlying support is missing (review round 1 #22).
        if (enableRenderNodeFastPath) {
            renderNodeEnabled =
                try {
                    if (RenderNodeFastPath.isSupported()) {
                        RenderNodeFastPath.setEnabled(true)
                        true
                    } else {
                        Log.i(TAG, "RenderNode fast path not supported; staying on standard path")
                        false
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to enable RenderNode fast path", e)
                    false
                }
        }

        // Wire real memory pressure handling: forward ComponentCallbacks2 events
        // to MemoryPressureManager, which trims the view pool and caches.
        // Registered once per process, no matter how often initialize() runs.
        if (callbacksRegistered.compareAndSet(false, true)) {
            try {
                (context.applicationContext as? android.app.Application)?.registerActivityLifecycleCallbacks(
                    object : android.app.Application.ActivityLifecycleCallbacks {
                        override fun onActivityDestroyed(activity: android.app.Activity) = com.morpho.core.pool.ViewPool.dropViewsOf(activity)

                        override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}

                        override fun onActivityStarted(activity: android.app.Activity) {}

                        override fun onActivityResumed(activity: android.app.Activity) {}

                        override fun onActivityPaused(activity: android.app.Activity) {}

                        override fun onActivityStopped(activity: android.app.Activity) {}

                        override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
                    },
                )
                context.applicationContext.registerComponentCallbacks(
                    object : ComponentCallbacks2 {
                        // Resolved dimens, colors and tokens depend on locale, theme and night mode.
                        override fun onConfigurationChanged(newConfig: Configuration) =
                            com.morpho.core.render.ResourceResolver
                                .clearCache()

                        @Suppress("OVERRIDE_DEPRECATION")
                        override fun onLowMemory() = MemoryPressureManager.onLowMemory()

                        override fun onTrimMemory(level: Int) = MemoryPressureManager.onTrim(level)
                    },
                )
            } catch (e: Exception) {
                callbacksRegistered.set(false)
                Log.w(TAG, "Failed to register memory callbacks", e)
            }
        }

        // Pick up KSP-generated registrations (adapters, direct setters) when
        // the consuming module applied the processor; a no-op otherwise.
        GeneratedCodeHooks.registerAll()

        return InitializationStatus(renderNodeEnabled)
    }

    /**
     * Status returned after initialization, reflecting what actually happened.
     */
    public data class InitializationStatus(
        val renderNodeEnabled: Boolean = false,
    ) {
        public fun isFullyEnabled(): Boolean = renderNodeEnabled
    }
}
