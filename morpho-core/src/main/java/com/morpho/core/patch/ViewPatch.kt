package com.morpho.core.patch

import com.morpho.core.parser.LayoutNode

/**
 * One view-level change to a parsed layout tree: set attributes on an existing view, replace it, or
 * remove it. Pure data; the JSON form lives with the update client (morpho-update), applying lives in
 * [ViewPatcher]. Both the XML and the Compose renderers consume the patched tree, so one patch covers both.
 */
public sealed interface ViewOp {
    /** Which view this op touches: `"id:<viewId>"` (or `"#<viewId>"`), a child-index path like `"0/2/1"`
     * (`"path:0/2/1"` also accepted), or `"root"` for the layout's root view. */
    public val target: String

    /**
     * Sets values on the target view, keeping keys the op does not mention. [attrs] merges into the
     * node's attributes, [layoutParams] into its layout params; a null value removes that key.
     */
    public class Set(
        public override val target: String,
        public val attrs: Map<String, Any?> = emptyMap(),
        public val layoutParams: Map<String, Any?> = emptyMap(),
    ) : ViewOp

    /**
     * Swaps the target view (and its subtree) for [view]. When [view] carries no layout params of its
     * own it inherits the replaced view's, the same convention `<include>` uses.
     */
    public class Replace(
        public override val target: String,
        public val view: LayoutNode,
    ) : ViewOp

    /** Removes the target view from its parent. Removing the root is rejected. */
    public class Remove(
        public override val target: String,
    ) : ViewOp
}

public enum class ViewOpStatus { APPLIED, TARGET_NOT_FOUND, INVALID_TARGET, INVALID_OP }

/** How one op went. Ops are independent: a rejected op changes nothing and never stops the rest. */
public class ViewOpReport(
    public val op: ViewOp,
    public val status: ViewOpStatus,
    public val detail: String = "",
)

public class ViewPatchResult(
    public val root: LayoutNode,
    public val reports: List<ViewOpReport>,
) {
    public val appliedCount: Int
        get() = reports.count { it.status == ViewOpStatus.APPLIED }
}

/** Applies [ViewOp]s to a [LayoutNode] tree. Pure and side-effect free: the input tree is never mutated. */
public object ViewPatcher {
    /** Applies [ops] in order, each op seeing the previous op's result. */
    public fun apply(
        root: LayoutNode,
        ops: List<ViewOp>,
    ): ViewPatchResult {
        var current = root
        val reports = ArrayList<ViewOpReport>(ops.size)
        for (op in ops) {
            val path = resolveTarget(current, op.target)?.takeIf { nodeAt(current, it) != null }
            if (path == null) {
                reports += ViewOpReport(op, ViewOpStatus.TARGET_NOT_FOUND, "no view matches \"${op.target}\"")
                continue
            }
            when (op) {
                is ViewOp.Set -> {
                    val (newRoot, _) = editAt(current, path, 0) { node -> mergeInto(node, op) }
                    current = newRoot ?: current
                    reports += ViewOpReport(op, ViewOpStatus.APPLIED)
                }
                is ViewOp.Replace -> {
                    val replacement = if (op.view.layoutParams == null) {
                        // Inherit the replaced view's params so the new view lands with the same sizing.
                        val old = nodeAt(current, path)
                        if (old?.layoutParams != null) op.view.copy(layoutParams = old.layoutParams) else op.view
                    } else {
                        op.view
                    }
                    val (newRoot, _) = editAt(current, path, 0) { replacement }
                    current = newRoot ?: current
                    reports += ViewOpReport(op, ViewOpStatus.APPLIED)
                }
                is ViewOp.Remove ->
                    if (path.isEmpty()) {
                        reports += ViewOpReport(op, ViewOpStatus.INVALID_OP, "the root view cannot be removed")
                    } else {
                        val (newRoot, _) = editAt(current, path, 0) { null }
                        current = newRoot ?: current
                        reports += ViewOpReport(op, ViewOpStatus.APPLIED)
                    }
            }
        }
        return ViewPatchResult(current, reports)
    }

    private fun mergeInto(
        node: LayoutNode,
        op: ViewOp.Set,
    ): LayoutNode =
        node.copy(
            attributes = merge(node.attributes, op.attrs),
            layoutParams = merge(node.layoutParams, op.layoutParams),
        )

    private fun merge(
        old: Map<String, Any>?,
        delta: Map<String, Any?>,
    ): Map<String, Any>? {
        if (delta.isEmpty()) return old
        val out = LinkedHashMap<String, Any>(old ?: emptyMap())
        for ((k, v) in delta) {
            if (v == null) out.remove(k) else out[k] = v
        }
        return out.ifEmpty { null }
    }

    private fun nodeAt(
        root: LayoutNode,
        path: List<Int>,
    ): LayoutNode? {
        var node = root
        for (i in path) {
            node = node.children?.getOrNull(i) ?: return null
        }
        return node
    }

    /** Resolves [target] to child indexes from the root (empty = the root itself), or null when unresolvable. */
    internal fun resolveTarget(
        root: LayoutNode,
        target: String,
    ): List<Int>? =
        when {
            target.isEmpty() || target == "root" -> emptyList()
            target.startsWith("id:") -> findById(root, target.substring(3), mutableListOf())
            target.startsWith("#") -> findById(root, target.substring(1), mutableListOf())
            target.startsWith("path:") -> parseIndexes(target.substring(5))
            else -> parseIndexes(target)
        }

    private fun parseIndexes(s: String): List<Int>? {
        if (s.isEmpty()) return emptyList()
        val out = ArrayList<Int>(4)
        for (part in s.split('/')) {
            out += part.toIntOrNull() ?: return null
        }
        return out
    }

    private fun findById(
        node: LayoutNode,
        id: String,
        path: MutableList<Int>,
    ): List<Int>? {
        if (node.id == id) return ArrayList(path)
        node.children?.forEachIndexed { i, child ->
            path += i
            findById(child, id, path)?.let { return it }
            path.removeAt(path.size - 1)
        }
        return null
    }

    /**
     * Rebuilds the spine down [path], applying [edit] at the end. The edit returns the replacement
     * node, or null to remove it. Caller guarantees the path resolves.
     */
    private fun editAt(
        node: LayoutNode,
        path: List<Int>,
        depth: Int,
        edit: (LayoutNode) -> LayoutNode?,
    ): Pair<LayoutNode?, Boolean> {
        if (depth == path.size) return edit(node) to true
        val children = node.children ?: return node to false
        val index = path[depth]
        if (index !in children.indices) return node to false
        val (newChild, ok) = editAt(children[index], path, depth + 1, edit)
        if (!ok) return node to false
        val newChildren = ArrayList(children)
        if (newChild == null) newChildren.removeAt(index) else newChildren[index] = newChild
        return node.copy(children = newChildren) to true
    }
}
