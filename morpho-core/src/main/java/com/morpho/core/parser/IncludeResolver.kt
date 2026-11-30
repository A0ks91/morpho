package com.morpho.core.parser

/**
 * Expands `Include`, `ViewStub` and `Fragment` nodes before compilation. Pure: no Android types.
 *
 * - `Include(layout: "name")` is replaced by the loaded layout. The include's `id`, `layoutParams` and
 *   `visibility` override the loaded root's (the same rule as Android's `<include>`).
 * - `ViewStub(layout: "name")` stays lazy: it becomes a hidden FrameLayout tagged [STUB_TAG_PREFIX] + name,
 *   to be filled later by the host.
 * - `Fragment(name: "pkg.Class")` becomes a FrameLayout container tagged [FRAGMENT_TAG_PREFIX] + class;
 *   the host attaches the fragment, the library only provides the slot.
 *
 * Never throws on bad input: a missing layout, a cycle or too much depth leaves an empty FrameLayout and adds a
 * warning, so one bad reference cannot break the screen.
 */
@com.morpho.annot.MorphoInternalApi public object IncludeResolver {
    public const val STUB_TAG_PREFIX: String = "morpho.viewstub:"
    public const val FRAGMENT_TAG_PREFIX: String = "morpho.fragment:"
    public const val MAX_DEPTH: Int = 16

    /** Most includes one expand call will load. Without it a hostile layout (10 includes of a layout holding 10 more, 16 deep) would never finish. */
    public const val MAX_INCLUDES: Int = 1000

    public class Result(
        public val root: LayoutNode,
        public val warnings: List<String>,
    )

    public fun needsExpansion(node: LayoutNode): Boolean =
        node.type == "Include" ||
            node.type == "ViewStub" ||
            isFragmentNode(node) ||
            node.children?.any { needsExpansion(it) } == true

    /** A `Fragment` node, or a `FragmentContainerView` that names its fragment (`name` or `class`); a nameless one stays a plain host view. */
    private fun isFragmentNode(node: LayoutNode): Boolean =
        node.type == "Fragment" ||
            (
                node.type == "FragmentContainerView" &&
                    !((node.attributes?.get("name") ?: node.attributes?.get("class")) as? String).isNullOrBlank()
            )

    public fun layoutName(raw: Any?): String? = (raw as? String)?.trim()?.removePrefix("@layout/")?.takeIf { it.isNotEmpty() }

    public fun expand(
        root: LayoutNode,
        loader: (String) -> LayoutNode?,
    ): Result {
        val warnings = ArrayList<String>()
        return Result(walk(root, loader, ArrayList(), warnings, IntArray(1)), warnings)
    }

    private fun placeholder(
        from: LayoutNode,
        tag: String?,
        hidden: Boolean,
    ): LayoutNode {
        val attrs = HashMap<String, Any>()
        if (tag != null) attrs["tag"] = tag
        if (hidden) attrs["visibility"] = "gone"
        from.attributes?.get("visibility")?.let { if (!hidden) attrs["visibility"] = it }
        return LayoutNode(type = "FrameLayout", id = from.id, attributes = attrs.ifEmpty { null }, layoutParams = from.layoutParams)
    }

    private fun walk(
        node: LayoutNode,
        loader: (String) -> LayoutNode?,
        stack: ArrayList<String>,
        warnings: MutableList<String>,
        budget: IntArray,
    ): LayoutNode {
        when (if (isFragmentNode(node)) "Fragment" else node.type) {
            "ViewStub" -> {
                val name = layoutName(node.attributes?.get("layout"))
                if (name == null) warnings.add("ViewStub has no layout")
                return placeholder(node, name?.let { STUB_TAG_PREFIX + it }, hidden = true)
            }
            "Fragment" -> {
                val cls = (node.attributes?.get("name") ?: node.attributes?.get("class")) as? String
                if (cls.isNullOrBlank()) warnings.add("Fragment has no name")
                return placeholder(node, cls?.takeIf { it.isNotBlank() }?.let { FRAGMENT_TAG_PREFIX + it }, hidden = false)
            }
            "Include" -> {
                val name = layoutName(node.attributes?.get("layout"))
                if (name == null) {
                    warnings.add("Include has no layout")
                    return placeholder(node, null, false)
                }
                if (name in
                    stack
                ) {
                    warnings.add("Include cycle: ${(stack + name).joinToString(" -> ")}")
                    return placeholder(node, null, false)
                }
                if (stack.size >=
                    MAX_DEPTH
                ) {
                    warnings.add("Include nesting deeper than $MAX_DEPTH at '$name'")
                    return placeholder(node, null, false)
                }
                if (++budget[0] > MAX_INCLUDES) {
                    if (budget[0] == MAX_INCLUDES + 1) warnings.add("More than $MAX_INCLUDES includes; the rest are left empty")
                    return placeholder(node, null, false)
                }
                val loaded =
                    try {
                        loader(name)
                    } catch (e: Exception) {
                        null
                    }
                if (loaded == null) {
                    warnings.add("Include '$name' could not be loaded")
                    return placeholder(node, null, false)
                }
                stack.add(name)
                try {
                    val inner = walk(loaded, loader, stack, warnings, budget)
                    val vis = node.attributes?.get("visibility")
                    return inner.copy(
                        id = node.id ?: inner.id,
                        layoutParams =
                            if (node.layoutParams.isNullOrEmpty()) {
                                inner.layoutParams
                            } else {
                                (
                                    inner.layoutParams.orEmpty() +
                                        node.layoutParams
                                )
                            },
                        attributes = if (vis != null) inner.attributes.orEmpty() + ("visibility" to vis) else inner.attributes,
                    )
                } finally {
                    stack.removeAt(stack.size - 1)
                }
            }
        }
        val kids = node.children ?: return node
        if (kids.none { needsExpansion(it) }) return node
        return node.copy(children = kids.map { walk(it, loader, stack, warnings, budget) })
    }
}
