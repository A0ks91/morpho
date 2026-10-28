package com.morpho.core.state

import android.util.Log
import android.view.View
import android.view.ViewGroup
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

object StateDiffEngine {
    private const val FAST_COMPARE_THRESHOLD = 10

    @Volatile
    private var useIncremental = false

    private val dirtyViews = DirtySet()
    private var updateCount = 0

    class DirtySet {
        private var table = IntArray(32) { -1 }
        private var count = 0

        fun markDirty(view: View) {
            val hash = view.hashCode()
            if (add(hash)) {
                ensureCapacity()
            }
        }

        fun unmarkDirty(view: View) {
            val hash = view.hashCode()
            remove(hash)
        }

        private fun add(hash: Int): Boolean {
            var idx = (hash and 0x7FFFFFFF) % table.size
            while (table[idx] != -1 && table[idx] != -2) {
                if (table[idx] == hash) return false
                idx = (idx + 1) % table.size
            }
            table[idx] = hash
            count++
            return true
        }

        private fun remove(hash: Int) {
            var idx = (hash and 0x7FFFFFFF) % table.size
            while (table[idx] != -1 && table[idx] != -2) {
                if (table[idx] == hash) {
                    table[idx] = -2
                    count--
                    rehashCluster(idx)
                    return
                }
                idx = (idx + 1) % table.size
            }
        }

        private fun rehashCluster(removedIdx: Int) {
            // Rehash all entries in the cluster after removal to maintain
            // open-addressing invariant. This ensures subsequent lookups
            // for entries that hash before the removed slot can still find them.
            var shift = (removedIdx + 1) % table.size
            while (table[shift] != -1 && table[shift] != -2) {
                val hash = table[shift]
                table[shift] = -2
                count--
                add(hash)
                shift = (shift + 1) % table.size
            }
        }

        private fun contains(hash: Int): Boolean {
            var idx = (hash and 0x7FFFFFFF) % table.size
            while (table[idx] != -1 && table[idx] != -2) {
                if (table[idx] == hash) return true
                idx = (idx + 1) % table.size
            }
            return false
        }

        fun isDirty(view: View): Boolean {
            return contains(view.hashCode())
        }

        fun isDirtyOrChild(view: View): Boolean {
            if (contains(view.hashCode())) return true
            return hasDirtyChild(view)
        }

        private fun hasDirtyChild(view: View): Boolean {
            if (view !is ViewGroup) return false
            for (i in 0 until view.childCount) {
                val child = view.getChildAt(i)
                if (contains(child.hashCode()) || hasDirtyChild(child)) {
                    return true
                }
            }
            return false
        }

        private fun ensureCapacity() {
            if (count > table.size * 0.7) {
                val oldTable = table
                table = IntArray(oldTable.size * 2) { -1 }
                count = 0
                for (h in oldTable) {
                    if (h != -1 && h != -2) add(h)
                }
            }
        }

        fun clear() {
            table.fill(-1)
            count = 0
        }

        fun size() = count
    }

    fun markDirty(view: View) {
        dirtyViews.markDirty(view)
    }

    fun markDirty(vararg views: View) {
        views.forEach { markDirty(it) }
    }

    fun unmarkDirty(view: View) {
        dirtyViews.unmarkDirty(view)
    }

    fun clearDirty() {
        dirtyViews.clear()
    }

    fun isDirty(view: View): Boolean {
        return dirtyViews.isDirty(view)
    }

    fun applyDiff(oldRoot: View, newBlueprint: ViewBlueprint) {
        applyDiffInternal(oldRoot, newBlueprint, checkRoot = true)
    }

    fun applyDiffWithDirtyTracking(root: View, blueprint: ViewBlueprint) {
        applyDiffInternal(root, blueprint, checkRoot = false)
    }

    fun setIncrementalMode(incremental: Boolean) {
        useIncremental = incremental
    }

    fun isIncrementalMode(): Boolean = useIncremental

    private fun applyDiffInternal(view: View, blueprint: ViewBlueprint, checkRoot: Boolean) {
        updateCount = 0

        if (useIncremental) {
            applyIncremental(view, blueprint)
            return
        }

        if (checkRoot || dirtyViews.isDirtyOrChild(view)) {
            applyDiffRecursive(view, blueprint)
        }

        if (updateCount >= FAST_COMPARE_THRESHOLD && !useIncremental) {
            useIncremental = true
        }

        if (updateCount > 0) {
            batchApply()
        }

        dirtyViews.clear()
    }

    private fun applyIncremental(view: View, blueprint: ViewBlueprint) {
        try {
            val result = IncrementalPatchEngine.applyIncremental(view, blueprint, null)
            updateCount = result.applied
        } catch (e: Exception) {
            Log.w("StateDiffEngine", "Incremental patch failed, falling back to full diff", e)
            applyDiffRecursive(view, blueprint)
        }
    }

    private fun applyDiffRecursive(view: View, blueprint: ViewBlueprint) {
        if (shouldSkip(blueprint, view)) return

        applyAttributes(view, blueprint)

        if (view is ViewGroup && blueprint.children.isNotEmpty()) {
            val childCount = view.childCount
            for (i in blueprint.children.indices) {
                if (i < childCount) {
                    applyDiffRecursive(view.getChildAt(i), blueprint.children[i])
                }
            }
        }
    }

    private fun shouldSkip(blueprint: ViewBlueprint, view: View): Boolean {
        if (!dirtyViews.isDirty(view) && !dirtyViews.isDirtyOrChild(view)) {
            return true
        }

        val viewChecksum = view.tag as? Int ?: 0
        return viewChecksum == blueprint.hashCode()
    }

    private fun applyAttributes(view: View, blueprint: ViewBlueprint) {
        // Use packedAttrs if available for O(1) iteration
        blueprint.packedAttrs?.let { packed ->
            for (i in 0 until packed.size) {
                val key = (packed.pairs[i] ushr 32).toInt()
                val value = packed.pairs[i].toInt()
                if (applySingle(view, key, value)) updateCount++
            }
            return
        }

        // Fall back to typedAttrs
        blueprint.typedAttrs?.let { typed ->
            for (i in typed.intKeys.indices) {
                if (applySingle(view, typed.intKeys[i], typed.intValues[i])) updateCount++
            }
            for (i in typed.floatKeys.indices) {
                if (applySingle(view, typed.floatKeys[i], typed.floatValues[i])) updateCount++
            }
            for (i in typed.boolKeys.indices) {
                if (applySingle(view, typed.boolKeys[i], if (typed.boolValues[i]) 1 else 0)) updateCount++
            }
            return
        }

        // Fall back to SparseArray
        val size = blueprint.attrs.size()
        for (i in 0 until size) {
            val key = blueprint.attrs.keyAt(i)
            val newValue = blueprint.attrs.valueAt(i)
            if (applySingle(view, key, newValue)) updateCount++
        }
    }

    private fun applySingle(view: View, key: Int, value: Any?): Boolean {
        val newValue = value
        return when (key) {
            Attr.TEXT -> if (view is android.widget.TextView) {
                val str = if (newValue is String) newValue else newValue?.toString() ?: ""
                if (view.text != str) {
                    view.text = str
                    true
                } else false
            } else false
            Attr.VISIBILITY -> {
                val v = parseVisibility(newValue)
                if (view.visibility != v) { view.visibility = v; true } else false
            }
            Attr.BACKGROUND -> if (newValue is Int) {
                view.setBackgroundColor(newValue); true
            } else false
            else -> false
        }
    }

    private fun parseVisibility(value: Any?): Int = when (value) {
        is Int -> value
        is String -> when {
            value.equals("gone", ignoreCase = true) -> View.GONE
            value.equals("invisible", ignoreCase = true) -> View.INVISIBLE
            else -> View.VISIBLE
        }
        else -> View.VISIBLE
    }

    private fun batchApply() {
    }

    fun computeChecksum(view: View): Int {
        var hash = view.id
        if (view is android.widget.TextView) {
            hash = hash xor view.text.hashCode()
        }
        hash = hash xor view.visibility
        return hash
    }

    fun hasChanged(oldView: View, blueprint: ViewBlueprint): Boolean {
        return !shouldSkip(blueprint, oldView)
    }
}

fun View.markDirty() {
    StateDiffEngine.markDirty(this)
}

fun View.isStateDirty(): Boolean {
    return StateDiffEngine.isDirty(this)
}
