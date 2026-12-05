package com.morpho

import android.app.Application
import android.content.Context
import com.morpho.runtime.ModuleManager
import com.morpho.runtime.MorphoUpdate

/**
 * The sample registers its update config before anything else, because cold-start activation runs from
 * a ContentProvider that the platform creates before `Application.onCreate`: `configure` would be too
 * late. With nothing staged, activation does nothing, so this costs the sample nothing at launch.
 */
class SampleApp : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        com.morpho.core.startup.MorphoStartup.enabled = true
        MorphoUpdate.bootstrap { _ ->
            MorphoUpdate.Config(
                // No server in the sample: the check is never run, activation only reads local state.
                endpoint = "https://example.invalid/morpho-manifest.json",
                allowUnsigned = true,
                manager = ModuleManager(),
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Start the adapter registration at process start, not when the first Activity appears: it is the one
        // cost that cannot be removed from the first frame, so it gets as much of a head start as it can.
        com.morpho.api.Morpho.initializeAsync(this)
    }
}
