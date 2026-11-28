package com.morpho.compose.nativeui

/** Picks a background from per-state colors, like an Android state-list: the first matching state in priority order wins. */
public object StateSelector {
    /** Priority order: a disabled view ignores everything else. */
    public val STATES: List<String> = listOf("disabled", "pressed", "focused", "selected", "checked")

    public fun pick(
        base: Int?,
        byState: Map<String, Int>,
        active: Set<String>,
    ): Int? {
        for (st in STATES) if (st in active) byState[st]?.let { return it }
        return base
    }
}
