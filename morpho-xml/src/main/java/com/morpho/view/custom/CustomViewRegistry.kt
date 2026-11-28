package com.morpho.view.custom

import android.view.View
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap

/**
 * Interface for third-party developers to register their own view adapters.
 */
@com.morpho.annot.MorphoInternalApi public object CustomViewRegistry {
    
    public fun register(type: String, adapter: ViewAdapter<out View>) {
        ViewFactoryRegistry.register(type, adapter)
    }
}
