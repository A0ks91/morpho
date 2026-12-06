package com.morpho.view.adapter

import android.content.Context
import android.widget.FrameLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame

/**
 * Adapter for [FrameLayout] used as a container for Compose-integrated Morpho layouts.
 *
 * This adapter allows Morpho to create and configure FrameLayout instances that can
 * host Compose content or serve as containers for Morpho-inflated views within Compose.
 */
internal class ComposeViewAdapter : ViewAdapter<FrameLayout> {
    override fun createView(context: Context): FrameLayout = FrameLayout(context)

    override fun applyAttributes(
        view: FrameLayout,
        frame: ViewFrame,
    ) {
        // The interface default routes to DirectAttributeSetters, which is a
        // no-op; apply common attributes explicitly.
        ViewPropertyApplier.applyCommonAttributes(view, frame)
    }
}
