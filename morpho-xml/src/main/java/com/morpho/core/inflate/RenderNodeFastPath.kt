package com.morpho.core.inflate

import android.os.Build
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * RenderNode fast path: an opt-in, per-view hardware layer.
 *
 * The developer marks a view that will not change with `cacheLayer="true"`
 * (works in XML, JSON, MorphoML and binary - every format lands in the same
 * attribute store). Only marked views get [View.LAYER_TYPE_HARDWARE]; unmarked
 * views are never touched, so the default is off and costs nothing. The global
 * [com.morpho.api.Morpho.enableRenderNodeFastPath] switch disables the feature
 * entirely.
 *
 * A hardware layer is always correct (Android re-records it on invalidate), it
 * is a speed/memory tradeoff: faster redraws for static views, GPU memory per
 * layer. That is why the marker belongs on views that stay visually static.
 */
@com.morpho.annot.MorphoInternalApi public object RenderNodeFastPath {
    private var enabled = true

    public fun isSupported(): Boolean = enabled && Build.VERSION.SDK_INT >= 11

    /** Applies the hardware layer when [blueprint] is marked with cacheLayer. */
    public fun applyIfMarked(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        if (!isSupported()) return
        if (blueprint.getBooleanAttr(Attr.CACHE_LAYER, false)) {
            view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
    }

    public fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }
}
