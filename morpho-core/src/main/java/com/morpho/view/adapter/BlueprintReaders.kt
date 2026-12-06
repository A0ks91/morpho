package com.morpho.view.adapter

import com.morpho.core.parser.ViewFrame

/**
 * Reads one attribute from whichever storage holds it (packed, typed strings,
 * sparse), so adapters do not each repeat the fallback chain.
 */
@com.morpho.annot.MorphoInternalApi public fun ViewFrame.string(id: Int): String? = getStringAttr(id)

/** Boolean that also accepts the strings "true" and "false". */
@com.morpho.annot.MorphoInternalApi public fun ViewFrame.flag(id: Int): Boolean? {
    if (!hasAttr(id)) return null
    string(id)?.let { return it.equals("true", ignoreCase = true) }
    return getBooleanAttr(id)
}

@com.morpho.annot.MorphoInternalApi public fun ViewFrame.intOrNull(id: Int): Int? = if (hasAttr(id)) getIntAttr(id) else null

@com.morpho.annot.MorphoInternalApi public fun ViewFrame.floatOrNull(id: Int): Float? = if (hasAttr(id)) getFloatAttr(id) else null
