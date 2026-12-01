package com.morpho.compose.nativeui

import android.content.Context
import com.morpho.core.parser.LayoutNode
import com.morpho.core.render.MorphoResources
import com.morpho.core.render.ResourceResolver

/**
 * Resolves `@string/`, `@dimen/`, `@integer/` and `@bool/` references (from the app, `@android:` or any
 * library package) in a layout before it is mapped, so Compose reads the same resources as the view side.
 * Dimensions turn into dp text ("16.0dp"). Colors, drawables and styles resolve later with a Context
 * ([ColorRefs], images, shapes). A node with nothing to resolve is returned as is, with no copy.
 */
internal object NativeResources {
    private val TYPES = arrayOf("string", "dimen", "integer", "bool")

    fun resolve(
        ctx: Context,
        node: LayoutNode,
    ): LayoutNode {
        val attrs = resolveMap(ctx, node.attributes)
        val params = resolveMap(ctx, node.layoutParams)
        var kids = node.children
        var kidsChanged = false
        if (kids != null) {
            val out = ArrayList<LayoutNode>(kids.size)
            for (k in kids) {
                val r = resolve(ctx, k)
                if (r !== k) kidsChanged = true
                out.add(r)
            }
            if (kidsChanged) kids = out
        }
        if (attrs === node.attributes && params === node.layoutParams && !kidsChanged) return node
        return node.copy(attributes = attrs, layoutParams = params, children = kids)
    }

    private fun resolveMap(
        ctx: Context,
        m: Map<String, Any>?,
    ): Map<String, Any>? {
        if (m == null) return null
        var out: MutableMap<String, Any>? = null
        for ((k, v) in m) {
            if (v !is String || v.length < 4 || v[0] != '@') continue
            val ref = MorphoResources.parse(v) ?: continue
            if (ref.type == "array" && (k == "simpleItems" || k == "entries")) {
                val id = ctx.resources.getIdentifier(ref.name, "array", ref.pkg ?: ctx.packageName)
                val items = if (id != 0) runCatching { ctx.resources.getStringArray(id) }.getOrNull() else null
                if (items != null) {
                    if (out == null) out = LinkedHashMap(m)
                    out[k] = items.joinToString("\n")
                }
                continue
            }
            if (ref.type !in TYPES) continue
            val r = ResourceResolver.resolve(ctx, v) ?: continue
            val text =
                when {
                    ref.type == "dimen" && r is Float -> "${r / ctx.resources.displayMetrics.density}dp"
                    else -> r.toString()
                }
            if (out == null) out = LinkedHashMap(m)
            out[k] = text
        }
        return out ?: m
    }
}

/** Test access to [NativeResources] (the object itself is internal to the module). */
@com.morpho.annot.MorphoInternalApi
public object NativeResourcesForTest {
    public fun resolve(
        ctx: Context,
        node: LayoutNode,
    ): LayoutNode = NativeResources.resolve(ctx, node)
}
