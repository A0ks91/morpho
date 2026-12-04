package com.morpho.core.parser

import com.morpho.core.lifecycle.PersistenceMode

/**
 * Intermediate AST representation of a parsed layout file.
 * This structure reflects the raw JSON/XML content before it is compiled
 * into a ViewBlueprint or binary IR.
 */
public data class LayoutNode(
    val type: String,
    val id: String? = null,
    val persistence: PersistenceMode = PersistenceMode.TRANSIENT,
    val attributes: Map<String, Any>? = null,
    val layoutParams: Map<String, Any>? = null,
    val children: List<LayoutNode>? = null,
    val interaction: Map<String, ActionBinding>? = null,
    val accessibility: AccessibilityMetadata? = null,
    val focusable: Boolean? = null,
    val touchMode: TouchMode? = null,
    val bindings: Map<String, String>? = null,
    /**
     * The layout document's own update identity, from its top-level `"name"` (JSON layouts only).
     * Only ever set on the root: it is how a layout names itself for view patches, so a layout
     * inflated without a cache key or include name can still be patched (see
     * `com.morpho.core.inflate.ViewPatches`). Null on nodes built by hand.
     */
    val name: String? = null,
)

/**
 * A layout document: an ordered list of roots, most documents holding exactly one.
 *
 * A document with several roots is a screen made of independent trees (a toolbar, a list, a
 * drawer) that share one parse and one data block but inflate, patch and roll back separately.
 * Root order is the order the document declares, and it is preserved through every format.
 */
public data class LayoutDocument(
    val roots: List<LayoutNode>,
    val data: MoshiStreamingParser.DataBlock? = null,
) {
    init {
        require(roots.isNotEmpty()) { "a layout document needs at least one root" }
    }

    /** The single root of a one-root document; throws when the document has several. */
    public fun single(): LayoutNode {
        require(roots.size == 1) { "document has ${roots.size} roots; pick one by id" }
        return roots[0]
    }

    /** The root with [id], or null when no root carries it. */
    public fun root(id: String): LayoutNode? = roots.firstOrNull { it.id == id }
}

public data class ActionBinding(
    val action: String,
    val target: String? = null,
    val debounceMs: Int? = null,
    val preventDoubleTap: Boolean? = null,
    val doubleTapWindowMs: Int? = null,
    val validator: String? = null,
)

public data class AccessibilityMetadata(
    val contentDescription: String? = null,
    val nextFocusDown: String? = null,
    val nextFocusUp: String? = null,
    val nextFocusLeft: String? = null,
    val nextFocusRight: String? = null,
    val nextFocusForward: String? = null,
)

public enum class TouchMode {
    CONSUME,
    PROPAGATE,
    INTERCEPT,
}
