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
    // Primitive tables, so an int, float or boolean attribute never boxes on its way to the setter.
    @Volatile private var intSetters = arrayOfNulls<(View, Int) -> Unit>(64)
    @Volatile private var floatSetters = arrayOfNulls<(View, Float) -> Unit>(64)
    @Volatile private var boolSetters = arrayOfNulls<(View, Boolean) -> Unit>(64)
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
    public fun registerInt(
        attrId: Int,
        setter: (View, Int) -> Unit,
    ) {
        if (attrId < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "attrId must be >= 0")
        synchronized(lock) {
            val next = intSetters.copyOf(maxOf(intSetters.size, attrId + 64))
            next[attrId] = setter
            intSetters = next
        }
    }

    @JvmStatic
    public fun registerFloat(
        attrId: Int,
        setter: (View, Float) -> Unit,
    ) {
        if (attrId < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "attrId must be >= 0")
        synchronized(lock) {
            val next = floatSetters.copyOf(maxOf(floatSetters.size, attrId + 64))
            next[attrId] = setter
            floatSetters = next
        }
    }

    @JvmStatic
    public fun registerBool(
        attrId: Int,
        setter: (View, Boolean) -> Unit,
    ) {
        if (attrId < 0) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.ARGUMENT, "attrId must be >= 0")
        synchronized(lock) {
            val next = boolSetters.copyOf(maxOf(boolSetters.size, attrId + 64))
            next[attrId] = setter
            boolSetters = next
        }
    }

    /** Applies through the primitive table; false when this attribute has no int setter, so the caller tries [apply]. */
    @JvmStatic
    public fun applyInt(
        view: View,
        attrId: Int,
        value: Int,
    ): Boolean {
        val table = intSetters
        if (attrId < 0 || attrId >= table.size) return false
        val setter = table[attrId] ?: return false
        setter(view, value)
        return true
    }

    @JvmStatic
    public fun applyFloat(
        view: View,
        attrId: Int,
        value: Float,
    ): Boolean {
        val table = floatSetters
        if (attrId < 0 || attrId >= table.size) return false
        val setter = table[attrId] ?: return false
        setter(view, value)
        return true
    }

    @JvmStatic
    public fun applyBool(
        view: View,
        attrId: Int,
        value: Boolean,
    ): Boolean {
        val table = boolSetters
        if (attrId < 0 || attrId >= table.size) return false
        val setter = table[attrId] ?: return false
        setter(view, value)
        return true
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
                if (!applyInt(view, key, value)) apply(view, key, value)
            }
            return
        }
        blueprint.typedAttrs?.let {
            // Apply typed attributes efficiently: primitive tables first, the boxed table only as a fallback.
            for (i in it.intKeys.indices) {
                val key = it.intKeys[i]
                val value = it.intValues[i]
                if (!applyInt(view, key, value)) apply(view, key, value)
            }
            for (i in it.floatKeys.indices) {
                val key = it.floatKeys[i]
                val value = it.floatValues[i]
                if (!applyFloat(view, key, value)) apply(view, key, value)
            }
            for (i in it.boolKeys.indices) {
                val key = it.boolKeys[i]
                val value = it.boolValues[i]
                if (!applyBool(view, key, value)) apply(view, key, value)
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
        synchronized(lock) {
            setters = arrayOfNulls(64)
            intSetters = arrayOfNulls(64)
            floatSetters = arrayOfNulls(64)
            boolSetters = arrayOfNulls(64)
        }
    }
}
