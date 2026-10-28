package com.morpho.core.render

import android.view.View
import android.util.SparseArray
import com.morpho.core.parser.ViewBlueprint

object DirectAttributeSetters {
    private var setters = arrayOfNulls<(View, Any) -> Unit>(64)
    private var setterMaxId = 0

    @JvmStatic
    fun register(attrId: Int, setter: (View, Any) -> Unit) {
        if (attrId >= setters.size) {
            setters = setters.copyOf(attrId + 64)
        }
        setters[attrId] = setter
        if (attrId > setterMaxId) setterMaxId = attrId
    }

    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    fun apply(view: View, attrId: Int, value: Any): Boolean {
        if (attrId >= setters.size) return false
        val setter = setters[attrId] ?: return false
        setter(view, value)
        return true
    }

    @JvmStatic
    fun applyAll(view: View, attrs: SparseArray<Any?>) {
        for (i in 0 until attrs.size()) {
            val key = attrs.keyAt(i)
            val value = attrs.valueAt(i) ?: continue
            apply(view, key, value)
        }
    }

    @JvmStatic
    fun applyAll(view: View, blueprint: ViewBlueprint) {
        // Use packedAttrs if available for faster access
        blueprint.packedAttrs?.let {
            for (i in 0 until it.size) {
                val key = (it.pairs[i] ushr 32).toInt()
                val value = it.pairs[i].toInt()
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
            return
        }
        // Fall back to SparseArray
        applyAll(view, blueprint.attrs)
    }

    @JvmStatic
    fun hasSetter(attrId: Int): Boolean = attrId < setters.size && setters[attrId] != null

    @JvmStatic
    fun clear() {
        setters = arrayOfNulls(64)
        setterMaxId = 0
    }
}
