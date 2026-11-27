package com.morpho.core.parser

import com.morpho.core.render.GravityParser
import com.morpho.core.render.ResourceResolver

/**
 * Public hooks for KSP-generated precompiled blueprints, so generated code in a
 * consumer module never touches module-internal helpers. Each function mirrors
 * the runtime compiler exactly; keep them in sync with [BlueprintCompiler].
 */
public object PrecompiledSupport {

    /** Same as BlueprintCompiler: GravityParser.parse, accepting names joined by `|`, numbers, or flags. */
    public fun gravity(value: Any?): Int = GravityParser.parse(value)

    /** Same as BlueprintCompiler.parseDimension for a string: resolve units, then a plain number, else WRAP_CONTENT. */
    public fun dimensionPx(value: String): Int =
        ResourceResolver.resolveDimensionPx(value) ?: value.toIntOrNull() ?: LayoutParamsBlueprint.WRAP_CONTENT
}
