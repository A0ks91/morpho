package com.morpho.view.adapter

import android.content.Context
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.DirectAttributeSetters

/**
 * Base interface for view adapters that handle inflation and attribute application
 * for specific Android View types.
 */
interface ViewAdapter<T : View> {
    /**
     * Creates a new instance of the view.
     */
    fun createView(context: Context): T

    /**
     * Applies attributes from the blueprint to the view.
     * Default implementation uses generated CompiledAttributeSetters fast path.
     */
    fun applyAttributes(view: T, blueprint: ViewBlueprint) {
        DirectAttributeSetters.applyAll(view, blueprint)
    }
    
    /**
     * Applies a single attribute by ID (used by data binding).
     */
    fun applyAttribute(view: T, attrId: Int, value: Any) {
        DirectAttributeSetters.apply(view, attrId, value)
    }

    /**
     * Resets a view for reuse (optional override).
     */
    fun reset(view: T) {
        view.tag = null
        view.visibility = View.VISIBLE
        if (view is android.view.ViewGroup) {
            view.removeAllViews()
        }
    }
}
