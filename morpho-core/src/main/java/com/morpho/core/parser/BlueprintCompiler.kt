package com.morpho.core.parser
import androidx.core.util.size

import android.util.SparseArray
import com.morpho.core.bind.BindingDeclaration
import com.morpho.core.bind.ExpressionParser
import com.morpho.core.render.Attr

public data class CompiledLayout(
    val blueprint: ViewBlueprint,
    val dataVariables: Map<String, String> = emptyMap(),
    val bindings: Map<String, List<BindingDeclaration>> = emptyMap(),
)

public class BlueprintCompiler {
    /**
     * Compiles [node] to a [ViewBlueprint] without collecting binding declarations
     * (they are not part of the blueprint; use [compileWithBindings] when you need them).
     * Resolves each attribute name once and builds all three attribute stores from that.
     * Output equals `compileWithBindings(node).blueprint`; a test enforces it.
     */
    public fun compile(node: LayoutNode): ViewBlueprint = compile(node, if (AttributeDiagnostics.active) "root" else null)

    /**
     * [path] is null unless a diagnostic handler is installed, so a clean layout pays one flag read
     * per node and never builds a string. It is a parameter rather than a field because a compiler
     * instance is used from more than one thread.
     */
    private fun compile(
        node: LayoutNode,
        path: String?,
    ): ViewBlueprint {
        var n = node
        while (canFlatten(n)) n = n.children!![0]
        val stores = compileAttrStores(n.attributes, n.type, path ?: "root")
        val kids = n.children
        val children =
            if (kids == null) {
                emptyList()
            } else {
                val out = ArrayList<ViewBlueprint>(kids.size)
                for (i in kids.indices) {
                    val c = kids[i]
                    out.add(compile(c, path?.let { "$it/${c.type}[$i]" }))
                }
                out
            }
        return makeBlueprint(n, stores, children, path ?: "root")
    }

    /** The one place a node and its already compiled children become a blueprint; both compile paths use it. */
    private fun makeBlueprint(
        n: LayoutNode,
        stores: AttrStores,
        children: List<ViewBlueprint>,
        nodePath: String = "root",
    ): ViewBlueprint {
        val attributes = n.attributes
        val (iKeys, iActions) = compileInteractions(n.interaction ?: emptyMap(), n.type, nodePath)
        val (aKeys, aValues) = compileAccessibility(n.accessibility)
        var flags = 0
        if (n.focusable == true) flags = flags or 1
        if (!n.interaction.isNullOrEmpty()) flags = flags or 2
        val visibility =
            when (attributes?.get("visibility")) {
                "invisible" -> 1
                "gone" -> 2
                else -> 0
            }
        flags = flags or (visibility shl 2)
        val bp =
            ViewBlueprint(
                type = n.type,
                id = n.id,
                persistence = n.persistence,
                attrs = stores.sparse,
                typedAttrs = stores.typed,
                packedAttrs = stores.packed,
                interactKeys = iKeys,
                interactActions = iActions,
                accessKeys = aKeys,
                accessValues = aValues,
                layoutParams = compileLayoutParams(n.layoutParams ?: emptyMap(), if (stores.marginAttrs) attributes else null),
                children = children,
                flags = flags,
            )
        bp.rareAttrKeys() // worked out here so a first inflate does no scan
        return bp
    }

    /** The three attribute stores from one pass over the map: each name is resolved once. */
    private class AttrStores(
        val sparse: SparseArray<Any?>,
        val typed: TypedAttributeArray?,
        val packed: PackedAttributeArray?,
        /** Whether any `layoutMargin*` attribute is present, so the params path reads the attribute map only then. */
        val marginAttrs: Boolean = false,
    )

    private fun compileAttrStores(
        attributes: Map<String, Any>?,
        nodeType: String,
        nodePath: String,
    ): AttrStores {
        if (attributes == null || attributes.isEmpty()) {
            return AttrStores(
                SparseArray(),
                if (attributes != null) TypedAttributeArray.fromIdsAndValues(IntArray(0), arrayOfNulls(0), 0) else null,
                null,
            )
        }
        val size = attributes.size
        val ids = IntArray(size)
        val vals = arrayOfNulls<Any?>(size)
        val sparse = SparseArray<Any?>(size)
        var i = 0
        var marginAttrs = false
        for ((k, v) in attributes) {
            // 0 means no catalog knows the name: the attribute is left off the node rather than
            // stored under an id another attribute could also claim.
            val id = attrIdFor(k, nodeType, nodePath)
            if (id == 0) continue
            if (id in Attr.LAYOUT_MARGIN..Attr.LAYOUT_MARGIN_END) marginAttrs = true
            ids[i] = id
            vals[i] = v
            sparse.put(id, v)
            i++
        }
        if (i < size) {
            // Unknown names were left out, so the arrays are only as long as what resolved.
            return AttrStores(
                sparse,
                TypedAttributeArray.fromIdsAndValues(ids.copyOf(i), vals.copyOf(i), i),
                packFrom(ids, vals, i),
                marginAttrs,
            )
        }
        return AttrStores(sparse, TypedAttributeArray.fromIdsAndValues(ids, vals, size), packFrom(ids, vals, size), marginAttrs)
    }

    private fun packFrom(
        ids: IntArray,
        vals: Array<Any?>,
        size: Int,
    ): PackedAttributeArray? {
        val pairs = LongArray(size)
        var count = 0
        for (i in 0 until size) {
            val id = ids[i]
            val v = vals[i]
            val packed: Long? = if (v is String) packStringValue(id, v) else PackedAttributeArray.packNumber(id, v)
            if (packed != null) pairs[count++] = packed
        }
        if (count == 0) return null
        val finalPairs = if (count < size) pairs.copyOf(count) else pairs
        PackedAttributeArray.sortPairsByKey(finalPairs)
        return PackedAttributeArray.fromSortedPairs(finalPairs)
    }

    public fun compileWithBindings(
        node: LayoutNode,
        dataVariables: Map<String, String> = emptyMap(),
        path: String = "root",
    ): CompiledLayout {
        // One map for the whole document. Each level used to build its own map and merge its children's, so a
        // layout with no bindings at all paid the same map churn as one full of them.
        val bindings = LinkedHashMap<String, MutableList<BindingDeclaration>>()
        val blueprint = compileWithBindings(node, dataVariables, path, bindings)
        return CompiledLayout(blueprint = blueprint, dataVariables = dataVariables, bindings = bindings)
    }

    private fun compileWithBindings(
        node: LayoutNode,
        dataVariables: Map<String, String>,
        path: String,
        into: LinkedHashMap<String, MutableList<BindingDeclaration>>,
    ): ViewBlueprint {
        if (canFlatten(node)) {
            return compileWithBindings(node.children!![0], dataVariables, path, into)
        }

        val stores = compileAttrStores(node.attributes, node.type, path)
        val declarations = bindingDeclarations(node, stores.sparse)
        if (declarations != null) addBindings(into, node.id ?: path, declarations)

        val children =
            node.children?.mapIndexed { i, child ->
                // Unique key per node (review round 1 #9): every node used to
                // store under "root", so siblings overwrote each other's bindings.
                compileWithBindings(child, dataVariables, "$path/${child.type}[$i]", into)
            } ?: emptyList()

        return makeBlueprint(node, stores, children)
    }

    /** What [node] binds, or null when it binds nothing - which is almost every node in almost every layout. */
    private fun bindingDeclarations(
        node: LayoutNode,
        attrs: SparseArray<Any?>,
    ): List<BindingDeclaration>? {
        var found: MutableList<BindingDeclaration>? = null
        val size = attrs.size
        for (i in 0 until size) {
            val value = attrs.valueAt(i)
            if (value !is String || !ExpressionParser.hasExpression(value)) continue
            val list = found ?: mutableListOf<BindingDeclaration>().also { found = it }
            ExpressionParser.extractDeclarations(value).forEach { (expr, isTwoWay) ->
                list.add(BindingDeclaration(attrs.keyAt(i), expr, isTwoWay))
            }
        }
        node.bindings?.forEach { (attrName, exprSource) ->
            val attrId = Attr.fromString(attrName)
            if (attrId != 0) {
                val isTwoWay = ExpressionParser.isTwoWay(exprSource)
                val cleanSource = ExpressionParser.stripTwoWay(exprSource)
                val list = found ?: mutableListOf<BindingDeclaration>().also { found = it }
                ExpressionParser.extractExpressions(cleanSource).forEach { expr ->
                    list.add(BindingDeclaration(attrId, expr, isTwoWay))
                }
            }
        }
        return found
    }

    private fun addBindings(
        into: MutableMap<String, MutableList<BindingDeclaration>>,
        key: String,
        declarations: List<BindingDeclaration>,
    ) {
        val existing = into[key]
        if (existing == null) {
            into[key] = declarations.toMutableList()
            return
        }
        // Duplicate view id in the layout: merge instead of silently dropping
        // one node's bindings, and warn so the developer fixes the layout.
        android.util.Log.w(TAG, "Duplicate binding key '$key' (duplicate view id?); merging declarations")
        existing.addAll(declarations)
    }

    /**
     * Resolves string attribute values at compile time (review round 1 #4):
     * hex colors ("#RRGGBB", "#AARRGGBB", "#RGB", "#RGBA"), dimensions
     * ("16dp", "8sp" -> px ints via system metrics), and plain numeric
     * strings. Unresolvable strings stay out of the packed array as before.
     */
    private fun packStringValue(
        id: Int,
        v: String,
    ): Long? {
        val t = v.trim()
        if (t.isEmpty()) return null
        val c = t[0]
        // Fast gate: only colors, dimensions and plain numbers can pack.
        // Names, text, enum values and @refs skipped every parse attempt
        // below; this was the top compile cost (measured ~8us of ~15us per
        // 8-node layout).
        if (c != '#' && !c.isDigit() && c != '-' && c != '+' && c != '.') return null
        if (c == '#') {
            // Colors are density-independent, so their resolution is cached.
            // (Dimensions are NOT cached: they depend on the system display
            // metrics, which can change.)
            val encoded =
                colorCache[t] ?: run {
                    val color =
                        com.morpho.core.render.ResourceResolver
                            .resolveColorLiteral(t)
                    val e = if (color == null) UNRESOLVABLE else (1L shl 32) or (color.toLong() and 0xFFFFFFFFL)
                    if (colorCache.size < MAX_COLOR_CACHE) colorCache[t] = e
                    e
                }
            if (encoded == UNRESOLVABLE) return null
            return PackedAttributeArray.packPair(id, 0, encoded.toInt())
        }
        com.morpho.core.render.ResourceResolver.resolveDimensionPx(t)?.let { px ->
            return PackedAttributeArray.packPair(id, 0, px)
        }
        t.toIntOrNull()?.let { return PackedAttributeArray.packPair(id, 0, it) }
        t.toFloatOrNull()?.let { return PackedAttributeArray.packPair(id, 1, it.toRawBits()) }
        return null
    }

    private fun canFlatten(node: LayoutNode): Boolean {
        if (node.children?.size != 1) return false
        if (node.type != "FrameLayout" && node.type != "LinearLayout") return false
        // Strict (review round 1 #8): flattening drops the parent node, so any
        // data on it - layoutParams, interactions, accessibility, bindings,
        // focus, persistence, attributes - would be silently lost.
        if (node.id != null) return false
        if (!node.attributes.isNullOrEmpty()) return false
        if (!node.layoutParams.isNullOrEmpty()) return false
        if (!node.interaction.isNullOrEmpty()) return false
        if (node.accessibility != null) return false
        if (!node.bindings.isNullOrEmpty()) return false
        if (node.focusable != null) return false
        if (node.touchMode != null) return false
        if (node.persistence != com.morpho.core.lifecycle.PersistenceMode.TRANSIENT) return false
        return true
    }

    // Unknown attribute names used to collapse to ID 0 and silently
    // overwrite each other (deep review D15); register them as custom attrs
    // so they keep their own IDs and stay readable by adapters. "tag" is a
    // real attribute (Attr.TAG) applied to View.tag.
    private fun attrIdFor(
        name: String,
        nodeType: String,
        nodePath: String,
    ): Int {
        val id = Attr.fromString(name)
        if (id != 0) return id
        // No catalog knows this name, so the node is built without it and the name is reported.
        // Nothing is registered: an id invented at runtime could differ from the one generated code
        // holds, and the two would then disagree about the same attribute.
        AttributeDiagnostics.report(name, nodeType, nodePath)
        return 0
    }

    private fun compileInteractions(
        interact: Map<String, ActionBinding>,
        nodeType: String,
        nodePath: String,
    ): Pair<IntArray, Array<ActionBinding>> {
        if (interact.isEmpty()) return Pair(EMPTY_INT_ARRAY, EMPTY_ACTIONS)
        val size = interact.size
        val keys = IntArray(size)
        val values = arrayOfNulls<ActionBinding>(size)
        var i = 0
        for ((k, v) in interact) {
            val id = attrIdFor(k, nodeType, nodePath)
            if (id == 0) continue
            keys[i] = id
            values[i] = v
            i++
        }
        if (i < size) {
            // A name no catalog knows is left out, so the arrays carry only the events that resolved.
            return Pair(keys.copyOf(i), values.copyOf(i) as Array<ActionBinding>)
        }
        @Suppress("UNCHECKED_CAST")
        return Pair(keys, values as Array<ActionBinding>)
    }

    private fun compileAccessibility(acc: AccessibilityMetadata?): Pair<IntArray, Array<String?>> {
        if (acc == null) return Pair(EMPTY_INT_ARRAY, EMPTY_STRINGS)
        // Order matters: the KSP generator mirrors it.
        val ids = intArrayOf(Attr.CONTENT_DESCRIPTION, Attr.NEXT_FOCUS_DOWN, Attr.NEXT_FOCUS_UP, Attr.NEXT_FOCUS_LEFT, Attr.NEXT_FOCUS_RIGHT, Attr.NEXT_FOCUS_FORWARD)
        val vals = arrayOf(acc.contentDescription, acc.nextFocusDown, acc.nextFocusUp, acc.nextFocusLeft, acc.nextFocusRight, acc.nextFocusForward)
        var count = 0
        for (v in vals) if (v != null) count++
        if (count == 0) return Pair(EMPTY_INT_ARRAY, EMPTY_STRINGS)
        val keys = IntArray(count)
        val values = arrayOfNulls<String>(count)
        var i = 0
        for (k in ids.indices) {
            val v = vals[k] ?: continue
            keys[i] = ids[k]
            values[i] = v
            i++
        }
        return Pair(keys, values)
    }

    /**
     * [attributes] is the node's attribute map: the `layoutMargin*` attributes are the same margins
     * written as attributes, and they have to reach the layout params here, because a view has no
     * layout params yet when its attributes are applied. A layout-params entry wins over the attribute.
     */
    private fun compileLayoutParams(
        params: Map<String, Any>,
        attributes: Map<String, Any>? = null,
    ): LayoutParamsBlueprint {
        if (params.isEmpty() && attributes.isNullOrEmpty()) {
            return LayoutParamsBlueprint.DEFAULT
        }
        fun param(name: String): Any? = params[name] ?: attributes?.get(name)

        val width = parseDimension(param("width")) ?: LayoutParamsBlueprint.WRAP_CONTENT
        val height = parseDimension(param("height")) ?: LayoutParamsBlueprint.WRAP_CONTENT

        val margin = px(param("layoutMargin")) ?: px(params["margin"]) ?: 0
        val horizontal = px(params["marginHorizontal"]) ?: margin
        val vertical = px(params["marginVertical"]) ?: margin
        val left = px(params["marginLeft"]) ?: px(attributes?.get("layoutMarginLeft")) ?: horizontal
        val top = px(params["marginTop"]) ?: px(attributes?.get("layoutMarginTop")) ?: vertical
        val right = px(params["marginRight"]) ?: px(attributes?.get("layoutMarginRight")) ?: horizontal
        val bottom = px(params["marginBottom"]) ?: px(attributes?.get("layoutMarginBottom")) ?: vertical
        val start = px(params["marginStart"]) ?: px(attributes?.get("layoutMarginStart")) ?: Int.MIN_VALUE
        val end = px(params["marginEnd"]) ?: px(attributes?.get("layoutMarginEnd")) ?: Int.MIN_VALUE
        val margins =
            if (left == 0 && top == 0 && right == 0 && bottom == 0 && start == Int.MIN_VALUE && end == Int.MIN_VALUE) {
                Margins.ZERO
            } else {
                Margins(left = left, top = top, right = right, bottom = bottom, start = start, end = end)
            }
        val gravityValue = params["layoutGravity"] ?: params["layout_gravity"] ?: params["gravity"]
        var extras: HashMap<String, Any>? = null
        for ((k, v) in params) if (k !in CORE_PARAMS) (extras ?: HashMap<String, Any>().also { extras = it })[k] = v

        return LayoutParamsBlueprint(
            width = width,
            height = height,
            margins = margins,
            weight = (params["weight"] as? Number)?.toFloat() ?: 0f,
            gravity =
                if (gravityValue == null) {
                    -1
                } else {
                    com.morpho.core.render.GravityParser
                        .parse(gravityValue)
                },
            extras = extras,
        )
    }

    private fun parseDimension(value: Any?): Int? =
        when (value) {
            "match_parent" -> LayoutParamsBlueprint.MATCH_PARENT
            "wrap_content" -> LayoutParamsBlueprint.WRAP_CONTENT
            else -> px(value)
        }

    /** Pixels from a number or a dimension string such as "16dp" (needed by MorphoML and XML imports). */
    private fun px(value: Any?): Int? =
        when (value) {
            is Number -> value.toInt()
            is String ->
                com.morpho.core.render.ResourceResolver
                    .resolveDimensionPx(value) ?: value.toIntOrNull()
            else -> null
        }

    private companion object {
        const val TAG = "BlueprintCompiler"
        val EMPTY_INT_ARRAY = IntArray(0)
        val EMPTY_ACTIONS: Array<ActionBinding> = emptyArray()
        val EMPTY_STRINGS: Array<String?> = emptyArray()
        val CORE_PARAMS =
            setOf(
                "width",
                "height",
                "margin",
                "marginHorizontal",
                "marginVertical",
                "marginLeft",
                "marginTop",
                "marginRight",
                "marginBottom",
                "marginStart",
                "marginEnd",
                "weight",
                "gravity",
                "layoutGravity",
                "layout_gravity",
            )

        // Bounded cache of resolved color literals: (1L shl 32) | argb, or UNRESOLVABLE.
        const val MAX_COLOR_CACHE = 512
        const val UNRESOLVABLE = 0L
        val colorCache = java.util.concurrent.ConcurrentHashMap<String, Long>(64)
    }
}
