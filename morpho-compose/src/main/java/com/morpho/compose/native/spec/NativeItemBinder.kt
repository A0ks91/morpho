package com.morpho.compose.nativeui

import com.morpho.core.parser.LayoutNode

/** Fills a list item template from one item: `@{item.field}` in attribute strings and bindings. */
public object NativeItemBinder {
    private val PLACEHOLDER = Regex("""@\{item\.([A-Za-z0-9_.]+)\}""")

    public fun bind(
        node: LayoutNode,
        item: Map<String, Any?>,
    ): LayoutNode {
        val filledBindings = node.bindings?.mapValues { (_, v) -> fill(v, item) }
        val attrs = node.attributes?.mapValues { (_, v) -> if (v is String) fill(v, item) else v }
        // A bound value (text="@{item.x}") is plain data here: fold it into the attributes the mapper reads.
        val merged = if (filledBindings.isNullOrEmpty()) attrs else (attrs.orEmpty() + filledBindings)
        return node.copy(attributes = merged, bindings = filledBindings, children = node.children?.map { bind(it, item) })
    }

    private fun fill(
        text: String,
        item: Map<String, Any?>,
    ): String {
        if (!text.contains("@{item.")) return text
        return PLACEHOLDER.replace(text) { m ->
            var cur: Any? = item
            for (part in m.groupValues[1].split('.')) cur = (cur as? Map<*, *>)?.get(part)
            cur?.toString().orEmpty()
        }
    }
}
