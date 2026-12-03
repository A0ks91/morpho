package com.morpho.core.render
import androidx.core.util.size

import android.util.SparseArray
import android.view.View
import com.morpho.core.parser.ViewBlueprint

/**
 * Direct attribute setters registered by KSP-generated code in consuming
 * modules, so it is public API. Not intended for hand-written app code.
 */
public object DirectAttributeSetters {
    // Copy-on-write: readers (render path) take one volatile read and never lock.
    @Volatile private var setters = arrayOfNulls<(View, Any) -> Unit>(64)
    private val lock = Any()

    @JvmStatic
    public fun register(
        attrId: Int,
        setter: (View, Any) -> Unit,
    ) {
        if (attrId < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "attrId must be >= 0")
        synchronized(lock) {
            val next = setters.copyOf(maxOf(setters.size, attrId + 64))
            next[attrId] = setter
            setters = next
        }
    }

    @JvmStatic
    public fun apply(
        view: View,
        attrId: Int,
        value: Any,
    ): Boolean {
        val table = setters
        if (attrId < 0 || attrId >= table.size) return false
        val setter = table[attrId] ?: return false
        setter(view, value)
        return true
    }

    @JvmStatic
    public fun applyAll(
        view: View,
        attrs: SparseArray<Any?>,
    ) {
        for (i in 0 until attrs.size) {
            val key = attrs.keyAt(i)
            val value = attrs.valueAt(i) ?: continue
            apply(view, key, value)
        }
    }

    @JvmStatic
    public fun applyAll(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        // Use packedAttrs if available for faster access
        blueprint.packedAttrs?.let {
            for (i in 0 until it.size) {
                val key = it.keyAt(i)
                val value = it.rawValueAt(i)
                apply(view, key, value)
            }
            return
        }
        blueprint.typedAttrs?.let {
            // Apply typed attributes efficiently
            for (i in it.intKeys.indices) {
                apply(view, it.intKeys[i], it.intValues[i])
            }
            for (i in it.floatKeys.indices) {
                apply(view, it.floatKeys[i], it.floatValues[i])
            }
            for (i in it.boolKeys.indices) {
                apply(view, it.boolKeys[i], it.boolValues[i])
            }
            for (i in it.stringKeys.indices) {
                it.stringValues[i]?.let { v -> apply(view, it.stringKeys[i], v) }
            }
            return
        }
        // Fall back to SparseArray
        applyAll(view, blueprint.attrs)
    }

    @JvmStatic
    public fun hasSetter(attrId: Int): Boolean = setters.let { attrId >= 0 && attrId < it.size && it[attrId] != null }

    @JvmStatic
    public fun clear() {
        synchronized(lock) { setters = arrayOfNulls(64) }
    }
}
