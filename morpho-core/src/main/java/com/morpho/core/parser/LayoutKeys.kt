package com.morpho.core.parser

/** Name rules shared by the XML and Compose renderers for layout-param keys. */
@com.morpho.annot.MorphoInternalApi
public object LayoutKeys {
    /** Lowercases and drops underscores, a `layout` prefix, a `constraint`/`constrain` prefix and a trailing `of`. */
    public fun normalize(key: String): String {
        var k = key.lowercase().replace("_", "")
        if (k.startsWith("layout")) k = k.removePrefix("layout")
        if (k.startsWith("constraint")) {
            k = k.removePrefix("constraint")
        } else if (k.startsWith("constrain")) {
            k = k.removePrefix("constrain")
        }
        if (k.endsWith("of")) k = k.removeSuffix("of")
        return k
    }
}
