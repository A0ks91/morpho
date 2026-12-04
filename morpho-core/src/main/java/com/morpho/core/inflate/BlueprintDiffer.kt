package com.morpho.core.inflate
import androidx.core.util.size

import com.morpho.core.parser.ViewBlueprint

/**
 * Compares two [ViewBlueprint] instances to determine what changed between them,
 * enabling incremental (diff-based) view updates instead of full teardown and rebuild.
 *
 * This is used by [ViewInflator] when reusing a recycled view from [com.morpho.core.pool.ViewPool].
 * Instead of removing all children and recreating them from scratch, the differ identifies:
 * - Which attributes changed (so only those are applied)
 * - Which children are new, which are unchanged, and which were removed
 *
 * ## Performance
 * Attribute comparison short-circuits on the first difference found. Child comparison
 * uses position-based matching for the common case (same structure, different values)
 * and falls back to O(n*m) type+id matching only when needed.
 *
 * ChildDiff results use a flat [IntArray] for actions to avoid per-child object allocation.
 *
 * @see ViewInflator
 * @see ViewBlueprint
 */
@com.morpho.annot.MorphoInternalApi public object BlueprintDiffer {
    /** Action constant: create a new view for this child. */
    public const val ACTION_CREATE: Int = 0

    /** Action constant: update the existing view in-place. */
    public const val ACTION_UPDATE: Int = 1

    /**
     * Result of comparing two [ViewBlueprint] instances.
     *
     * @property typeChanged True if the view types differ (requires full rebuild).
     * @property attrsChanged True if any attribute values differ between old and new.
     * @property childCountChanged True if the number of children differs.
     * @property oldChildren The previous blueprint's children list (for positional matching).
     * @property newChildren The new blueprint's children list.
     */
    public class DiffResult(
        public val typeChanged: Boolean,
        public val attrsChanged: Boolean,
        public val childCountChanged: Boolean,
        public val oldChildren: List<ViewBlueprint>,
        public val newChildren: List<ViewBlueprint>,
    )

    /**
     * Lightweight result from [diffChildren] that avoids per-child object allocation.
     *
     * @property children The new children list (same reference as [DiffResult.newChildren]).
     * @property actions Flat [IntArray] of action codes ([ACTION_CREATE] or [ACTION_UPDATE]),
     *   one per new child. Parallel to [children].
     */
    public class ChildDiffResult(
        public val children: List<ViewBlueprint>,
        public val actions: IntArray,
    )

    /**
     * Compares [oldBlueprint] against [newBlueprint] to determine what needs updating.
     *
     * Returns a [DiffResult] indicating whether the view type changed (requiring full rebuild),
     * whether any attributes changed, whether the child count changed, and the old/new child
     * lists for incremental child reconciliation.
     *
     * @param oldBlueprint The previously applied blueprint (stored on the view via tag).
     * @param newBlueprint The new blueprint to apply.
     * @return A [DiffResult] describing the differences.
     */
    public fun diff(
        oldBlueprint: ViewBlueprint,
        newBlueprint: ViewBlueprint,
    ): DiffResult {
        val typeChanged = oldBlueprint.type != newBlueprint.type
        val attrsChanged = if (typeChanged) true else hasAttrsChanged(oldBlueprint, newBlueprint)
        val childCountChanged = oldBlueprint.children.size != newBlueprint.children.size
        return DiffResult(
            typeChanged = typeChanged,
            attrsChanged = attrsChanged,
            childCountChanged = childCountChanged,
            oldChildren = oldBlueprint.children,
            newChildren = newBlueprint.children,
        )
    }

    /**
     * Checks whether any attribute value differs between [old] and [new] blueprints.
     *
     * Uses [ViewBlueprint.hasSameAttrs], then compares the flags and layout params the differ cares about.
     *
     * @return `true` if any attribute value differs, `false` if all attributes are identical.
     */
    private fun hasAttrsChanged(
        old: ViewBlueprint,
        new: ViewBlueprint,
    ): Boolean {
        // One definition of attribute equality, shared with ViewBlueprint.equals.
        if (!old.hasSameAttrs(new)) return true

        // Compare flags (visibility, focusable, clickable)
        if (old.flags != new.flags) return true

        // Compare layout params
        if (old.layoutParams != new.layoutParams) return true

        return false
    }

    /**
     * Matches old children to new children and returns a flat [ChildDiffResult]
     * with an [IntArray] of action codes — no per-child object allocation.
     *
     * Fast path: same count → positional matching (O(n)).
     * Slow path: different counts → type+id matching (O(n*m)).
     *
     * @param oldChildren The old blueprint's children list.
     * @param newChildren The new blueprint's children list.
     * @return [ChildDiffResult] with actions encoded as [IntArray] for zero-allocation iteration.
     */
    public fun diffChildren(
        oldChildren: List<ViewBlueprint>,
        newChildren: List<ViewBlueprint>,
    ): ChildDiffResult {
        if (oldChildren.isEmpty()) {
            val actions = IntArray(newChildren.size)
            return ChildDiffResult(newChildren, actions)
        }
        if (newChildren.isEmpty()) {
            return ChildDiffResult(newChildren, IntArray(0))
        }

        // Fast path: same count — positional matching with IntArray
        if (oldChildren.size == newChildren.size) {
            val actions = IntArray(newChildren.size)
            for (i in newChildren.indices) {
                actions[i] = if (oldChildren[i].type == newChildren[i].type) ACTION_UPDATE else ACTION_CREATE
            }
            return ChildDiffResult(newChildren, actions)
        }

        // Slow path: different counts — match by type+id
        val seen = BooleanArray(oldChildren.size)
        val actions = IntArray(newChildren.size)
        for (idx in newChildren.indices) {
            val newChild = newChildren[idx]
            var matchIndex = -1
            for (j in oldChildren.indices) {
                if (!seen[j] && oldChildren[j].type == newChild.type && oldChildren[j].id == newChild.id) {
                    matchIndex = j
                    break
                }
            }
            if (matchIndex >= 0) {
                seen[matchIndex] = true
                actions[idx] = ACTION_UPDATE
            } else {
                actions[idx] = ACTION_CREATE
            }
        }

        return ChildDiffResult(newChildren, actions)
    }
}
