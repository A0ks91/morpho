package com.morpho.view.adapter

import android.content.Context
import android.widget.FrameLayout
import com.morpho.core.parser.ViewBlueprint

/**
 * Adapter for [FrameLayout] used as a container for Compose-integrated Morpho layouts.
 *
 * This adapter allows Morpho to create and configure FrameLayout instances that can
 * host Compose content or serve as containers for Morpho-inflated views within Compose.
 */
class ComposeViewAdapter : ViewAdapter<FrameLayout> {
    override fun createView(context: Context): FrameLayout = FrameLayout(context)

    // Uses default applyAttributes implementation from ViewAdapter
    // Override if ComposeView-specific attribute handling is needed
}