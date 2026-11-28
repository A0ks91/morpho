package com.morpho.integration

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.morpho.api.Morpho
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.state.StateManager
import java.io.InputStream

/**
 * Morpho Style: Tiered API.
 * Handles lifecycle, state saving, and inflation automatically.
 */
public class MorphoDelegate(
    private val context: Context,
    private val container: ViewGroup,
    private val layoutSource: InputStream,
    private val cacheKey: String,
) : DefaultLifecycleObserver {
    private var rootView: View? = null
    private val scopeName = context.javaClass.simpleName

    public fun bind(lifecycleOwner: LifecycleOwner) {
        lifecycleOwner.lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        Morpho.inflateAsync(container, layoutSource, cacheKey) { view ->
            rootView = view
            // Restore State automatically
            StateManager.restoreState(context, scopeName, view)
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        // The transient view pool is process-wide and shared by every screen: clearing it here would
        // evict other screens' warm views. It is size-bounded and trimmed by MemoryPressureManager.
        StateManager.clearState(scopeName)
        com.morpho.core.dispatch.EventDispatcher
            .evictView(rootView ?: return)
        rootView = null
    }

    override fun onStop(owner: LifecycleOwner) {
        rootView?.let {
            // Save State automatically
            StateManager.saveState(context, scopeName, it)
        }
    }

    public companion object {
        public fun inflateBlueprint(
            context: Context,
            blueprint: ViewBlueprint,
        ): View {
            val inflater =
                com.morpho.core.inflate
                    .ViewInflator(context)
            return inflater.inflate(blueprint)
        }

        public fun cleanup(container: ViewGroup) {
            container.removeAllViews()
        }
    }
}
