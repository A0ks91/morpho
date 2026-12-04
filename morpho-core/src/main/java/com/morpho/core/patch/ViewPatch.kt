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
     * Swaps the target view (and its subtree) for [view]. The replacement keeps what it does not
     * say: attributes the old view had survive on the new one (the op's own values win), an [view]
     * without an id keeps the old view's id, and when [view] carries no layout params of its own it
     * inherits the replaced view's, the same convention `<include>` uses. Children never carry over:
     * the old subtree is gone. Whether a carried attribute is valid on the new view type is decided
     * where attributes are applied: each renderer reads only the attributes its view type supports,
     * so an unsupported one is never applied.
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
        val ids = IdIndex()
        for (op in ops) {
            val path = resolveTarget(current, op.target, ids)?.takeIf { nodeAt(current, it) != null }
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
                    val old = nodeAt(current, path)
                    var replacement = op.view
                    // Carry-over: the replacement keeps what it does not say - the old view's
                    // attributes (its own values win), its id when it brings none, and the old
                    // layout params when it has none (the <include> convention), so the new view
                    // lands with the same identity and sizing.
                    if (old?.attributes != null) {
                        val merged = LinkedHashMap<String, Any>(old.attributes!!)
                        replacement.attributes?.let { merged.putAll(it) }
                        replacement = replacement.copy(attributes = merged.ifEmpty { null })
                    }
                    if (replacement.id == null && old?.id != null) {
                        replacement = replacement.copy(id = old.id)
                    }
                    if (replacement.layoutParams == null && old?.layoutParams != null) {
                        replacement = replacement.copy(layoutParams = old.layoutParams)
                    }
                    val (newRoot, _) = editAt(current, path, 0) { replacement }
                    current = newRoot ?: current
                    ids.onReplace(path, replacement)
                    reports += ViewOpReport(op, ViewOpStatus.APPLIED)
                }
                is ViewOp.Remove ->
                    if (path.isEmpty()) {
                        reports += ViewOpReport(op, ViewOpStatus.INVALID_OP, "the root view cannot be removed")
                    } else {
                        val (newRoot, _) = editAt(current, path, 0) { null }
                        current = newRoot ?: current
                        ids.onRemove(path)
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
        ids: IdIndex = IdIndex(),
    ): List<Int>? =
        when {
            target.isEmpty() || target == "root" -> emptyList()
            target.startsWith("id:") -> ids.lookup(root, target.substring(3))
            target.startsWith("#") -> ids.lookup(root, target.substring(1))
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

    /**
     * An id -> path map over the working tree, built lazily on the first id target (one tree walk)
     * and kept exact as structural ops land, so each later id lookup is a map read instead of a
     * fresh walk. A lookup returns the first match in depth-first order, exactly what the old
     * per-op walk found. A `set` op never changes structure, so it needs no update. When a
     * duplicate id is involved anywhere, incremental maintenance cannot tell which occurrence was
     * first, so the index drops itself and rebuilds from the current tree on the next lookup.
     */
    internal class IdIndex {
        private var first: HashMap<String, List<Int>>? = null
        private var dupes = 0

        /** The path of [id]'s first occurrence in depth-first order, or null. */
        fun lookup(
            root: LayoutNode,
            id: String,
        ): List<Int>? {
            val m = first ?: HashMap<String, List<Int>>().also { build(root, it); first = it }
            return m[id]
        }

        private fun build(
            root: LayoutNode,
            into: HashMap<String, List<Int>>,
        ) {
            dupes = 0
            val path = ArrayList<Int>()
            fun walk(node: LayoutNode) {
                node.id?.let { id -> if (into.putIfAbsent(id, ArrayList(path)) != null) dupes++ }
                node.children?.forEachIndexed { i, child ->
                    path += i
                    walk(child)
                    path.removeAt(path.size - 1)
                }
            }
            walk(root)
        }

        private fun invalidate() {
            first = null
        }

        /** The subtree at [path] was removed: drop its ids and shift its later siblings' indexes. */
        fun onRemove(path: List<Int>) {
            val m = first ?: return
            if (dupes > 0) return invalidate()
            val parent = path.dropLast(1)
            val removed = path.last()
            val it = m.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next()
                val p = entry.value
                when {
                    startsWith(p, path) -> it.remove()
                    p.size > parent.size && startsWith(p, parent) && p[parent.size] > removed ->
                        entry.setValue(p.mapIndexed { i, v -> if (i == parent.size) v - 1 else v })
                }
            }
        }

        /** The subtree at [path] was swapped for [replacement]: drop its ids, index the new ones. */
        fun onReplace(
            path: List<Int>,
            replacement: LayoutNode,
        ) {
            val m = first ?: return
            if (dupes > 0) return invalidate()
            val it = m.entries.iterator()
            while (it.hasNext()) {
                if (startsWith(it.next().value, path)) it.remove()
            }
            val added = ArrayList<Pair<String, List<Int>>>()
            val rel = ArrayList<Int>()
            var collision = false
            fun walk(node: LayoutNode) {
                node.id?.let { id ->
                    if (m.containsKey(id) || added.any { it.first == id }) collision = true
                    added += id to (path + rel)
                }
                node.children?.forEachIndexed { i, child ->
                    rel += i
                    walk(child)
                    rel.removeAt(rel.size - 1)
                }
            }
            walk(replacement)
            // A new id that collides with a surviving one changes which occurrence is first in
            // depth-first order; rather than reason about it, rebuild on the next lookup.
            if (collision) return invalidate()
            for ((id, p) in added) m[id] = p
        }

        private fun startsWith(
            p: List<Int>,
            prefix: List<Int>,
        ): Boolean = p.size >= prefix.size && p.subList(0, prefix.size) == prefix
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
