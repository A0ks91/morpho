package com.morpho.core.inflate
import androidx.core.util.size

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.interaction.AccessibilityInjector
import com.morpho.core.interaction.InteractionController
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter

/**
 * Incremental reload: brings an already inflated view tree to a new [ViewBlueprint]
 * by touching only what changed, using [BlueprintDiffer].
 *
 * A node keeps its view when its type is the same and its attribute keys are the same.
 * Then only changed values are re-applied. If the type or the set of attribute keys
 * differs, that node (and its subtree) is rebuilt by [ViewInflator], because removing an
 * attribute cannot be undone safely on an arbitrary view. Unchanged subtrees are skipped
 * entirely (blueprint equality by reference or by diff).
 *
 * The tree is expected to have been produced by [ViewInflator] (it stores the applied
 * blueprint on each view). If a view carries no applied blueprint, or its child count does
 * not match, the caller gets `null` and rebuilds normally.
 */
@com.morpho.annot.MorphoInternalApi public class ViewPatcher(
    private val context: Context,
) {
    private val inflator = ViewInflator(context)
    private val interactionController = InteractionController()

    /** Counters of the last [patch] call, for tests and diagnostics. */
    public class Stats {
        public var reused: Int = 0
        public var rebuilt: Int = 0
        public var skipped: Int = 0
    }

    /**
     * Patches [root] to [new]. Returns the view to show (the same instance when it was
     * patched in place), or `null` when the tree cannot be patched and must be rebuilt.
     */
    public fun patch(
        root: View,
        new: ViewBlueprint,
        stats: Stats = Stats(),
    ): View? {
        val old = MorphoTags.getAppliedBlueprint(root) ?: return null
        return patchNode(root, old, new, stats, parent = root.parent as? ViewGroup)
    }

    private fun patchNode(
        view: View,
        old: ViewBlueprint,
        new: ViewBlueprint,
        stats: Stats,
        parent: ViewGroup?,
    ): View? {
        if (old === new) {
            stats.skipped++
            return view
        }
        if (old.type != new.type || old.id != new.id || !sameAttributeKeys(old, new)) {
            stats.rebuilt++
            return null
        }
        val group = view as? ViewGroup
        if (group != null && group.childCount != old.children.size) return null

        val diff = BlueprintDiffer.diff(old, new)
        if (diff.attrsChanged) {
            @Suppress("UNCHECKED_CAST")
            val adapter = ViewFactoryRegistry.getAdapter(new.type) as? ViewAdapter<View> ?: return null
            adapter.applyAttributes(view, new)
            ViewInflator.applyStateFlags(view, new)
            if (parent != null) {
                view.layoutParams = inflator.createLayoutParams(parent, new.layoutParams)
            }
        }
        interactionController.bind(view, new)
        AccessibilityInjector.inject(view, new)
        stats.reused++

        if (group != null) patchChildren(group, old, new, stats)
        MorphoTags.setAppliedBlueprint(view, new)
        return view
    }

    private fun patchChildren(
        group: ViewGroup,
        old: ViewBlueprint,
        new: ViewBlueprint,
        stats: Stats,
    ) {
        val actions = BlueprintDiffer.diffChildren(old.children, new.children).actions
        // Children before the baseline are the view's own internals, never Morpho's.
        val baseline = MorphoTags.getChildBaseline(group) ?: 0
        val oldCount = old.children.size
        for (i in new.children.indices) {
            val newChild = new.children[i]
            if (i < oldCount) {
                val childView = group.getChildAt(baseline + i)
                val patched =
                    if (actions[i] == BlueprintDiffer.ACTION_UPDATE) {
                        patchNode(childView, old.children[i], newChild, stats, group)
                    } else {
                        null
                    }
                if (patched == null) {
                    // Rebuild only this child, in place.
                    group.removeViewAt(baseline + i)
                    release(childView)
                    group.addView(inflator.inflate(newChild), baseline + i, inflator.createLayoutParams(group, newChild.layoutParams))
                }
            } else {
                stats.rebuilt++
                group.addView(inflator.inflate(newChild), inflator.createLayoutParams(group, newChild.layoutParams))
            }
        }
        for (i in oldCount - 1 downTo new.children.size) {
            val gone = group.getChildAt(baseline + i)
            group.removeViewAt(baseline + i)
            release(gone)
        }
    }

    private fun release(view: View) {
        if (view is ViewGroup) {
            val baseline = MorphoTags.getChildBaseline(view) ?: view.childCount
            for (i in view.childCount - 1 downTo baseline) release(view.getChildAt(i))
            MorphoTags.removeMorphoChildren(view)
        }
        com.morpho.core.dispatch.EventDispatcher
            .evictView(view)
        val type = MorphoTags.getViewType(view)
        if (type != null) ViewPool.release(type, view)
    }

    private fun sameAttributeKeys(
        a: ViewBlueprint,
        b: ViewBlueprint,
    ): Boolean {
        // Set equality over the union of all attribute stores, without the
        // boxed HashSet pair the old keys() built per node per patch: both
        // key multisets go into one thread-local IntArray, get sorted in
        // place, and are compared with duplicates skipped. Safe against
        // recursion: the comparison finishes before patchChildren recurses.
        val buf =
            com.morpho.core.pool.ThreadLocalBuffers
                .intArray(a.keyCapacity() + b.keyCapacity())
        val na = a.collectKeys(buf, 0)
        val nb = b.collectKeys(buf, na)
        insertionSort(buf, 0, na)
        insertionSort(buf, na, na + nb)
        var i = 0
        var j = na
        val endB = na + nb
        while (true) {
            while (i + 1 < na && buf[i] == buf[i + 1]) i++
            while (j + 1 < endB && buf[j] == buf[j + 1]) j++
            val hasA = i < na
            val hasB = j < endB
            if (!hasA || !hasB) return hasA == hasB
            if (buf[i] != buf[j]) return false
            i++
            j++
        }
    }

    private fun insertionSort(
        a: IntArray,
        from: Int,
        to: Int,
    ) {
        for (i in from + 1 until to) {
            val k = a[i]
            var j = i - 1
            while (j >= from && a[j] > k) {
                a[j + 1] = a[j]
                j--
            }
            a[j + 1] = k
        }
    }
}
