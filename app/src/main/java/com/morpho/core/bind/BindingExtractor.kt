package com.morpho.core.bind

import com.morpho.core.render.Attr
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint

class BindingExtractor {
    data class BoundView(
        val viewPath: List<Int>,
        val declarations: List<BindingDeclaration>
    )

    fun extract(layout: LayoutNode): List<BoundView> {
        val result = mutableListOf<BoundView>()
        traverse(layout, emptyList(), result)
        return result
    }

    fun compileToBlueprints(
        blueprint: ViewBlueprint,
        bindings: List<BindingDeclaration>
    ): BoundBlueprint {
        val bindingMap = bindings.associateBy { it.attrId }
        val hasBindings = bindings.any { ExpressionParser.hasExpression(blueprint.getAttr(it.attrId)?.toString() ?: "") }
        return BoundBlueprint(blueprint, bindings, hasBindings)
    }

    private fun traverse(
        node: LayoutNode,
        path: List<Int>,
        result: MutableList<BoundView>
    ) {
        val bindings = node.bindings
        if (bindings != null && bindings.isNotEmpty()) {
            val declarations = bindings.mapNotNull { (attrName, exprSource) ->
                val attrId = Attr.fromString(attrName)
                if (attrId == 0 && attrName != "tag") return@mapNotNull null
                val expression = ExpressionParser.getOrParse(exprSource)
                BindingDeclaration(attrId, expression)
            }
            if (declarations.isNotEmpty()) {
                result.add(BoundView(path, declarations))
            }
        }

        node.children?.forEachIndexed { index, child ->
            traverse(child, path + index, result)
        }
    }

    fun extractBindingsFromBlueprint(blueprint: ViewBlueprint): List<BindingDeclaration> {
        val result = mutableListOf<BindingDeclaration>()
        val size = blueprint.attrs.size()
        for (i in 0 until size) {
            val key = blueprint.attrs.keyAt(i)
            val value = blueprint.attrs.valueAt(i)?.toString() ?: continue
            if (ExpressionParser.hasExpression(value)) {
                val expr = ExpressionParser.getOrParse(value)
                result.add(BindingDeclaration(key, expr))
            }
        }
        return result
    }
}

data class BoundBlueprint(
    val blueprint: ViewBlueprint,
    val bindings: List<BindingDeclaration>,
    val hasBindings: Boolean
)

data class LayoutBinding(
    val variableName: String,
    val className: String
)
