package com.morpho.core.parser

import android.util.SparseArray
import com.morpho.core.render.Attr
import com.morpho.core.bind.ExpressionParser
import com.morpho.core.bind.BindingDeclaration

data class CompiledLayout(
    val blueprint: ViewBlueprint,
    val dataVariables: Map<String, String> = emptyMap(),
    val bindings: Map<String, List<BindingDeclaration>> = emptyMap()
)

class BlueprintCompiler {

    fun compile(node: LayoutNode): ViewBlueprint {
        return compileWithBindings(node).blueprint
    }

    fun compileWithBindings(node: LayoutNode, dataVariables: Map<String, String> = emptyMap()): CompiledLayout {
        if (canFlatten(node)) {
            return compileWithBindings(node.children!![0])
        }

        val attrs = compileAttributes(node.attributes ?: emptyMap())
        val typedAttrs = if (node.attributes != null) TypedAttributeArray.fromAttributes(node.attributes) else null
        val packedAttrs = if (node.attributes != null) compilePackedAttributes(node.attributes!!) else null
        val (iKeys, iActions) = compileInteractions(node.interaction ?: emptyMap())
        val (aKeys, aValues) = compileAccessibility(node.accessibility)

        val nodeBindings = mutableListOf<BindingDeclaration>()

        val size = attrs.size()
        for (i in 0 until size) {
            val key = attrs.keyAt(i)
            val value = attrs.valueAt(i)
            if (value is String && ExpressionParser.hasExpression(value)) {
                val declarations = ExpressionParser.extractDeclarations(value)
                declarations.forEach { (expr, isTwoWay) ->
                    nodeBindings.add(BindingDeclaration(key, expr, isTwoWay))
                }
            }
        }

        node.bindings?.forEach { (attrName, exprSource) ->
            val attrId = Attr.fromString(attrName)
            if (attrId != 0 || attrName == "tag") {
                val isTwoWay = ExpressionParser.isTwoWay(exprSource)
                val cleanSource = ExpressionParser.stripTwoWay(exprSource)
                val expressions = ExpressionParser.extractExpressions(cleanSource)
                expressions.forEach { expr ->
                    nodeBindings.add(BindingDeclaration(attrId, expr, isTwoWay))
                }
            }
        }

        var flags = 0
        if (node.focusable == true) flags = flags or 1
        if (node.interaction != null && node.interaction.isNotEmpty()) flags = flags or 2
        val visibility = when (node.attributes?.get("visibility")) {
            "invisible" -> 1
            "gone" -> 2
            else -> 0
        }
        flags = flags or (visibility shl 2)

        val children = node.children?.map { compileWithBindings(it) } ?: emptyList()
        val childBindings = children.flatMap { it.bindings.entries }

        val allBindings = mutableMapOf<String, List<BindingDeclaration>>()
        if (nodeBindings.isNotEmpty()) allBindings["root"] = nodeBindings
        childBindings.forEach { (key, value) -> allBindings.put(key, value) }

        return CompiledLayout(
            blueprint = ViewBlueprint(
                type = node.type,
                id = node.id,
                persistence = node.persistence,
                attrs = attrs,
                typedAttrs = typedAttrs,
                packedAttrs = packedAttrs,
                interactKeys = iKeys,
                interactActions = iActions,
                accessKeys = aKeys,
                accessValues = aValues,
                layoutParams = compileLayoutParams(node.layoutParams ?: emptyMap()),
                children = children.map { it.blueprint },
                flags = flags
            ),
            dataVariables = dataVariables,
            bindings = allBindings
        )
    }

    private fun canFlatten(node: LayoutNode): Boolean {
        if (node.children?.size != 1) return false
        if (node.id != null) return false
        val attrs = node.attributes ?: emptyMap()
        if (attrs.containsKey("background") || attrs.containsKey("padding") || attrs.containsKey("alpha")) return false
        return node.type == "FrameLayout" || node.type == "LinearLayout"
    }

    private fun compileAttributes(attrs: Map<String, Any>): SparseArray<Any?> {
        val sparse = SparseArray<Any?>(attrs.size)
        attrs.forEach { (k, v) -> sparse.put(Attr.fromString(k), v) }
        return sparse
    }

    // More efficient attribute compilation using PackedAttributeArray
    private fun compilePackedAttributes(attrs: Map<String, Any>): PackedAttributeArray? {
        val size = attrs.size
        if (size == 0) return null

        // Pre-allocate arrays for known size - avoids list allocations
        val pairs = LongArray(size)
        var count = 0

        for ((k, v) in attrs) {
            val id = Attr.fromString(k)
            val packed: Long? = when (v) {
                is Int -> (id.toLong() shl 32) or (v.toLong() and 0xFFFFFFFFL)
                is Float -> (id.toLong() shl 32) or (v.toRawBits().toLong() and 0xFFFFFFFFL)
                is Boolean -> (id.toLong() shl 32) or (if (v) 1L else 0L)
                is Double -> (id.toLong() shl 32) or (v.toFloat().toRawBits().toLong() and 0xFFFFFFFFL)
                is Long -> (id.toLong() shl 32) or (v.toInt().toLong() and 0xFFFFFFFFL)
                else -> null
            }
            packed?.let {
                pairs[count] = it
                count++
            }
        }

        if (count == 0) return null

        // Resize if needed (for skipped String values)
        val finalPairs = if (count < size) pairs.copyOf(count) else pairs

        // Sort by key (upper 32 bits) using quicksort
        sortPairsByKey(finalPairs)

        return PackedAttributeArray.fromSortedPairs(finalPairs)
    }

    // In-place quicksort on LongArray by upper 32 bits (key)
    private fun sortPairsByKey(pairs: LongArray) {
        if (pairs.size <= 1) return
        val stack = IntArray(32)
        var top = 0
        stack[top++] = 0
        stack[top++] = pairs.size - 1
        while (top >= 2) {
            val high = stack[--top]
            val low = stack[--top]
            if (low >= high) continue
            val pivot = pairs[(low + high) ushr 1]
            var i = low
            var j = high
            while (i <= j) {
                while ((pairs[i] ushr 32) < (pivot ushr 32)) i++
                while ((pairs[j] ushr 32) > (pivot ushr 32)) j--
                if (i <= j) {
                    val tmp = pairs[i]; pairs[i] = pairs[j]; pairs[j] = tmp
                    i++; j--
                }
            }
            if (low < j) { stack[top++] = low; stack[top++] = j }
            if (i < high) { stack[top++] = i; stack[top++] = high }
        }
    }

    private fun compileInteractions(interact: Map<String, ActionBinding>): Pair<IntArray, Array<ActionBinding>> {
        if (interact.isEmpty()) return Pair(IntArray(0), emptyArray())

        val keys = mutableListOf<Int>()
        val values = mutableListOf<ActionBinding>()
        interact.forEach { (k, v) ->
            keys.add(Attr.fromString(k))
            values.add(v)
        }
        return Pair(keys.toIntArray(), values.toTypedArray())
    }

    private fun compileAccessibility(acc: AccessibilityMetadata?): Pair<IntArray, Array<String?>> {
        if (acc == null) return Pair(IntArray(0), emptyArray())

        val keys = mutableListOf<Int>()
        val values = mutableListOf<String>()
        acc.contentDescription?.let { keys.add(Attr.CONTENT_DESCRIPTION); values.add(it) }
        acc.nextFocusDown?.let { keys.add(Attr.NEXT_FOCUS_DOWN); values.add(it) }
        acc.nextFocusUp?.let { keys.add(Attr.NEXT_FOCUS_UP); values.add(it) }

        return Pair(keys.toIntArray(), values.toTypedArray())
    }

    private fun compileLayoutParams(params: Map<String, Any>): LayoutParamsBlueprint {
        if (params.isEmpty()) {
            return LayoutParamsBlueprint.DEFAULT
        }

        val width = parseDimension(params["width"]) ?: LayoutParamsBlueprint.WRAP_CONTENT
        val height = parseDimension(params["height"]) ?: LayoutParamsBlueprint.WRAP_CONTENT

        val margin = (params["margin"] as? Number)?.toInt() ?: 0
        val margins = Margins(
            left = (params["marginLeft"] as? Number)?.toInt() ?: margin,
            top = (params["marginTop"] as? Number)?.toInt() ?: margin,
            right = (params["marginRight"] as? Number)?.toInt() ?: margin,
            bottom = (params["marginBottom"] as? Number)?.toInt() ?: margin
        )

        return LayoutParamsBlueprint(
            width = width,
            height = height,
            margins = margins,
            weight = (params["weight"] as? Number)?.toFloat() ?: 0f,
            gravity = -1
        )
    }

    private fun parseDimension(value: Any?): Int? {
        return when (value) {
            "match_parent" -> LayoutParamsBlueprint.MATCH_PARENT
            "wrap_content" -> LayoutParamsBlueprint.WRAP_CONTENT
            is Number -> value.toInt()
            else -> null
        }
    }
}
