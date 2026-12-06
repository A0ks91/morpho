package com.morpho.view.adapter

import android.content.Context
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.DirectAttributeSetters

/**
 * Base interface for view adapters that handle inflation and attribute application
 * for specific Android View types.
 */
public interface ViewAdapter<T : View> {
    /**
     * Creates a new instance of the view.
     */
    public fun createView(context: Context): T

    /**
     * A theme overlay (style resource id) the view must be created under, for attrs the view only reads in its constructor
     * (Android has no setter). 0 means none. The pool keeps one set of views per overlay, so a reused view always has the right values.
     */
    public fun constructionOverlay(frame: ViewFrame): Int = 0

    /**
     * Applies attributes from the frame to the view.
     * Default applies the common attributes; adapters override to add
     * type-specific handling. (Previously routed to DirectAttributeSetters,
     * which has no registered setters and applied nothing.)
     */
    /**
     * Applies the node's attributes to the view. [ViewFrame] is all an adapter may read: a compiled node and a node
     * read from a plan both arrive here, and no adapter needs to know which it was.
     */
    public fun applyAttributes(
        view: T,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
    }

    /**
     * Applies a single attribute by ID (used by data binding).
     */
    public fun applyAttribute(
        view: T,
        attrId: Int,
        value: Any,
    ) {
        DirectAttributeSetters.apply(view, attrId, value)
    }

    /**
     * Called by the view pool when a view of this adapter's class goes back to the pool, after the generic reset.
     * Clears state only this adapter sets (a Material icon, say). Unlike [reset] it must never remove children.
     */
    public fun resetForPool(view: T) {}

    /**
     * Called once, right after this adapter created the view, so [resetForPool] can put back the values the view
     * was created with: a layout's orientation and gravity, a switch's text on and off. Those rows only run when a
     * layout names the attribute, so without a record a recycled view keeps the previous layout's value.
     */
    public fun captureDefaults(view: T) {}

    /**
     * Resets a view for reuse (optional override).
     */
    public fun reset(view: T) {
        view.tag = null
        view.visibility = View.VISIBLE
        if (view is android.view.ViewGroup) {
            view.removeAllViews()
        }
    }
}
