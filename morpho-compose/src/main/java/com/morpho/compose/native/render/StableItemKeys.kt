package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Stable keys for lazy list items: an item's `id` field, so reordering or inserting keeps each row's state.
 * Returns null (index keys) unless every item has a distinct, non-blank id, because a duplicate key crashes Compose.
 */
@com.morpho.annot.MorphoInternalApi public fun stableItemKeys(data: List<Map<String, Any?>>): ((Int) -> Any)? {
    if (data.isEmpty()) return null
    val ids = ArrayList<String>(data.size)
    val seen = HashSet<String>(data.size * 2)
    for (item in data) {
        val id = item["id"]?.toString()?.takeIf { it.isNotBlank() } ?: return null
        if (!seen.add(id)) return null
        ids.add(id)
    }
    return { index -> ids[index] }
}
