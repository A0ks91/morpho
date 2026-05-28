package com.morpho.tooling

import android.content.Context
import android.view.View
import com.morpho.core.parser.LayoutNode
import com.morpho.api.Morpho

/**
 * IDE Preview Generator for Morpho layouts.
 * Provides preview rendering in Android Studio.
 */
object LayoutPreviewGenerator {
    
    /**
     * Generates a preview View for a layout file.
     * Used by Android Studio's layout preview.
     */
    fun generatePreview(
        context: Context,
        layoutFile: String,
        theme: String? = null
    ): View {
        val input = context.assets.open(layoutFile)
        val node = Morpho.parser.parse(input)
        return buildPreviewView(context, node)
    }

    /**
     * Generates preview for a LayoutNode tree.
     */
    fun generatePreview(context: Context, node: LayoutNode): View {
        return buildPreviewView(context, node)
    }

    private fun buildPreviewView(context: Context, node: LayoutNode): View {
        val blueprint = Morpho.compiler.compile(node)
        return Morpho.viewFactory.createView(context, blueprint)
    }

    /**
     * Preview configuration for Android Studio.
     */
    data class PreviewConfig(
        val layoutFile: String,
        val width: Int = 1080,
        val height: Int = 1920,
        val density: Float = 2.0f,
        val theme: String? = null,
        val locale: String = "en"
    )
}

/**
 * Stub for Android Studio plugin integration.
 * This enables layout preview in IDE.
 */
class LayoutPreviewStub(
    private val context: Context,
    private val config: LayoutPreviewGenerator.PreviewConfig
) {
    fun render(): View {
        return LayoutPreviewGenerator.generatePreview(
            context,
            config.layoutFile,
            config.theme
        )
    }

    fun renderWithState(stateMap: Map<String, Any>): View {
        val view = render()
        stateMap.forEach { (id, state) ->
            view.findViewWithTag<View>(id)?.apply {
                this.tag = state
            }
        }
        return view
    }
}

private fun <T : View> View.findViewWithTag(tag: Any): T? {
    if (this.tag == tag) return this as T
    if (this is android.view.ViewGroup) {
        for (i in 0 until childCount) {
            getChildAt(i).findViewWithTag<T>(tag)?.let { return it }
        }
    }
    return null
}