package com.morpho.core.util

import com.morpho.core.parser.LayoutNode

object LayoutDiffer {
    data class DiffResult(
        val added: List<String>,
        val removed: List<String>,
        val changed: List<String>,
        val unchanged: List<String>,
        val hasChanges: Boolean
    )

    fun diff(oldLayout: LayoutNode, newLayout: LayoutNode): DiffResult {
        val oldIds = collectIds(oldLayout, mutableSetOf())
        val newIds = collectIds(newLayout, mutableSetOf())

        val added = newIds - oldIds
        val removed = oldIds - newIds
        val common = oldIds intersect newIds.toSet()

        val changed = mutableListOf<String>()
        val unchanged = mutableListOf<String>()

        for (id in common) {
            val oldNode = findNodeById(oldLayout, id)
            val newNode = findNodeById(newLayout, id)
            if (nodesDiffer(oldNode, newNode)) {
                changed.add(id)
            } else {
                unchanged.add(id)
            }
        }

        return DiffResult(
            added = added.toList(),
            removed = removed.toList(),
            changed = changed,
            unchanged = unchanged,
            hasChanges = added.isNotEmpty() || removed.isNotEmpty() || changed.isNotEmpty()
        )
    }

    fun quickDiff(oldLayout: LayoutNode, newLayout: LayoutNode): Boolean {
        return !layoutEqual(oldLayout, newLayout)
    }

    private fun collectIds(node: LayoutNode, ids: MutableSet<String>): Set<String> {
        node.id?.let { ids.add(it) }
        node.children?.forEach { collectIds(it, ids) }
        return ids
    }

    private fun findNodeById(root: LayoutNode, id: String): LayoutNode? {
        if (root.id == id) return root
        root.children?.forEach { child ->
            findNodeById(child, id)?.let { return it }
        }
        return null
    }

    private fun nodesDiffer(old: LayoutNode?, new: LayoutNode?): Boolean {
        if (old == null || new == null) return old != new
        if (old.type != new.type) return true
        if (old.persistence != new.persistence) return true
        if (old.attributes?.size != new.attributes?.size) return true
        return false
    }

    private fun layoutEqual(a: LayoutNode, b: LayoutNode): Boolean {
        return a.type == b.type && 
               a.id == b.id && 
               a.persistence == b.persistence &&
               (a.children?.size ?: 0) == (b.children?.size ?: 0)
    }
}