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
    val bindings: Map<String, String>? = null
)

public data class ActionBinding(
    val action: String,
    val target: String? = null,
    val debounceMs: Int? = null,
    val preventDoubleTap: Boolean? = null,
    val doubleTapWindowMs: Int? = null,
    val validator: String? = null
)

public data class AccessibilityMetadata(
    val contentDescription: String? = null,
    val nextFocusDown: String? = null,
    val nextFocusUp: String? = null,
    val nextFocusLeft: String? = null,
    val nextFocusRight: String? = null,
    val nextFocusForward: String? = null
)

public enum class TouchMode {
    CONSUME, PROPAGATE, INTERCEPT
}
