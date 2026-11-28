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

    /**
     * Rebuilds the compiled layout (blueprint plus binding table) for a precompiled blueprint.
     * [table] maps the binding key (view id, or tree path like "root/TextView[1]", exactly as
     * BlueprintCompiler.compileWithBindings keys them) to entries of [attrName, rawSource, kind],
     * where kind is "a" for an `@{}` value found in an attribute and "b" for the node's
     * top-level "bindings" map. Expressions are parsed here, at load, because expression ids are
     * interned per process and cannot be baked at build time.
     */
    public fun compiled(
        blueprint: ViewBlueprint,
        table: Map<String, List<Array<String>>>?,
        dataVariables: Map<String, String>?,
    ): CompiledLayout {
        val out = LinkedHashMap<String, List<com.morpho.core.bind.BindingDeclaration>>()
        table?.forEach { (key, entries) ->
            val decls = ArrayList<com.morpho.core.bind.BindingDeclaration>()
            for (e in entries) {
                if (e.size < 3) continue
                val raw = e[1]
                if (e[2] == "a") {
                    if (!com.morpho.core.bind.ExpressionParser
                            .hasExpression(raw)
                    ) {
                        continue
                    }
                    val id =
                        com.morpho.core.bind.ExpressionParser
                            .idFor(e[0])
                    com.morpho.core.bind.ExpressionParser.extractDeclarations(raw).forEach { (expr, twoWay) ->
                        decls.add(
                            com.morpho.core.bind
                                .BindingDeclaration(id, expr, twoWay),
                        )
                    }
                } else {
                    val id =
                        com.morpho.core.render.Attr
                            .fromString(e[0])
                    if (id == 0) continue
                    val twoWay =
                        com.morpho.core.bind.ExpressionParser
                            .isTwoWay(raw)
                    val clean =
                        com.morpho.core.bind.ExpressionParser
                            .stripTwoWay(raw)
                    com.morpho.core.bind.ExpressionParser.extractExpressions(clean).forEach { expr ->
                        decls.add(
                            com.morpho.core.bind
                                .BindingDeclaration(id, expr, twoWay),
                        )
                    }
                }
            }
            if (decls.isNotEmpty()) out[key] = decls
        }
        return CompiledLayout(blueprint, dataVariables ?: emptyMap(), out)
    }
}
