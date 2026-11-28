package com.morpho.compose.nativeui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import java.util.concurrent.ConcurrentHashMap

/**
 * Draws one custom view type. [attrs] are the node's attributes as written in the layout, [children] draw its
 * child nodes in order, and [onAction] sends an action name to the host like the built-in views do.
 */
public fun interface ComposeTypeRenderer {
    @Composable
    public fun Render(
        attrs: Map<String, Any?>,
        modifier: Modifier,
        children: List<@Composable () -> Unit>,
        onAction: (String) -> Unit,
    )
}

/**
 * Where new Compose view types are registered at run time, for example by a loaded module. A layout node whose type
 * is registered here is drawn by its renderer; unregistering it makes the node draw nothing again. The layout path
 * (patches, hot reload) only produces layout text and cannot register anything; code comes in through modules.
 */
public object ComposeTypes {
    private val renderers = ConcurrentHashMap<String, ComposeTypeRenderer>()

    /** Registers (or replaces) the renderer for [type]. Returns what it replaced, so a module can restore it on unload. */
    public fun register(
        type: String,
        renderer: ComposeTypeRenderer,
    ): ComposeTypeRenderer? = renderers.put(type, renderer)

    /** Removes [type] only if [renderer] is still the registered one; returns true when it was removed. */
    public fun unregister(
        type: String,
        renderer: ComposeTypeRenderer,
    ): Boolean = renderers.remove(type, renderer)

    internal fun get(type: String): ComposeTypeRenderer? = renderers[type]
}
