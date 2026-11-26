package com.morpho.view.adapter

import com.morpho.core.parser.ViewBlueprint

/**
 * Reads one attribute from whichever storage holds it (packed, typed strings,
 * sparse), so adapters do not each repeat the fallback chain.
 */
internal fun ViewBlueprint.string(id: Int): String? =
    typedAttrs?.getString(id) ?: getStringAttr(id)

/** Boolean that also accepts the strings "true" and "false". */
internal fun ViewBlueprint.flag(id: Int): Boolean? {
    if (!hasAttr(id)) return null
    string(id)?.let { return it.equals("true", ignoreCase = true) }
    return getBooleanAttr(id)
}

internal fun ViewBlueprint.intOrNull(id: Int): Int? = if (hasAttr(id)) getIntAttr(id) else null
internal fun ViewBlueprint.floatOrNull(id: Int): Float? = if (hasAttr(id)) getFloatAttr(id) else null
