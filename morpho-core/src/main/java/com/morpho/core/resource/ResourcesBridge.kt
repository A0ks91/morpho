package com.morpho.core.resource

import com.morpho.core.render.ResourceLookup

/** Resource kinds a generated [ResourcesBridge] can answer. */
public enum class ResourcesTypes(
    public val typeName: String,
) {
    COLOR("color"),
    STRING("string"),
    DIMEN("dimen"),
    INTEGER("integer"),
    BOOL("bool"),
    STYLE("style"),
    DRAWABLE("drawable"),
    ANIM("anim"),
    MIPMAP("mipmap"),
    ARRAY("array"),
    ;

    @com.morpho.annot.MorphoInternalApi public companion object {
        public fun fromTypeName(name: String): ResourcesTypes? = entries.firstOrNull { it.typeName == name }
    }
}

/**
 * Contract implemented by the table the Morpho Gradle plugin generates from `res/values`.
 * Returns the `R` id, or 0 when the name is not in the table.
 */
public fun interface ResourcesBridge {
    public fun getResId(
        type: ResourcesTypes,
        name: String,
    ): Int
}

/**
 * Turns a generated bridge into a [ResourceLookup]. Names the bridge does not know (it only
 * covers values resources, not drawables or animations) fall back to [fallback].
 *
 * Usage: `Morpho.setResourceLookup(MorphoResources.asLookup())` with the generated object.
 */
public fun ResourcesBridge.asLookup(fallback: ResourceLookup): ResourceLookup =
    ResourceLookup { context, type, name ->
        val kind = ResourcesTypes.fromTypeName(type)
        val id = if (kind != null) getResId(kind, name) else 0
        if (id != 0) id else fallback.id(context, type, name)
    }
