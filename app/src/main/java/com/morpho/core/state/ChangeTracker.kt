package com.morpho.core.state

import android.util.SparseArray
import java.util.ArrayDeque

object ChangeTracker {
    fun hasChanged(oldValue: Any?, newValue: Any?): Boolean {
        return if (oldValue == null && newValue == null) false
        else if (oldValue == null || newValue == null) true
        else oldValue != newValue
    }

    fun <T : Comparable<T>> compare(oldValue: T, newValue: T): Boolean {
        return oldValue != newValue
    }
}

class PropertyDeltaPool private constructor() {
    private val pool = java.util.ArrayDeque<PropertyDelta<*, *>>(64)

    @Suppress("UNCHECKED_CAST")
    fun <K, V> acquire(key: K, oldValue: V, newValue: V): PropertyDelta<K, V> {
        val delta = pool.pollFirst() as? PropertyDelta<K, V>
        return if (delta != null) {
            delta.key = key
            delta.oldValue = oldValue
            delta.newValue = newValue
            delta
        } else {
            PropertyDelta(key, oldValue, newValue)
        }
    }

    fun release(delta: PropertyDelta<*, *>) {
        if (pool.size < 64) {
            pool.addLast(delta)
        }
    }

    companion object {
        val instance = PropertyDeltaPool()
    }
}
class ChangeTrackerInstance {
    private val changedAttrs = SparseArray<Any?>()
    private val originalAttrs = SparseArray<Any?>()
    private val deltas = ArrayDeque<PropertyDelta<Int, Any?>>(16)
    private val deltaPool = PropertyDeltaPool.instance

    fun record(attrKey: Int, value: Any?) {
        changedAttrs.put(attrKey, value)
    }

    fun snapshot(attrKey: Int, currentValue: Any?) {
        originalAttrs.put(attrKey, currentValue)
    }

    fun hasChanged(attrKey: Int): Boolean {
        val index = changedAttrs.indexOfKey(attrKey)
        if (index < 0) return false
        val newValue = changedAttrs.valueAt(index)
        val oldValue = originalAttrs.get(attrKey)
        return newValue != oldValue
    }

    fun getChanges(): SparseArray<Any?> = changedAttrs

    fun clear() {
        changedAttrs.clear()
        originalAttrs.clear()
        while (deltas.isNotEmpty()) {
            deltaPool.release(deltas.removeFirst())
        }
    }

    fun commit() {
        for (i in 0 until changedAttrs.size()) {
            originalAttrs.put(changedAttrs.keyAt(i), changedAttrs.valueAt(i))
        }
        changedAttrs.clear()
        while (deltas.isNotEmpty()) {
            deltaPool.release(deltas.removeFirst())
        }
    }

    fun discard() {
        changedAttrs.clear()
        while (deltas.isNotEmpty()) {
            deltaPool.release(deltas.removeFirst())
        }
    }

    fun recordDelta(key: Int, oldValue: Any?, newValue: Any?) {
        if (ChangeTracker.hasChanged(oldValue, newValue)) {
            deltas.addLast(deltaPool.acquire(key, oldValue, newValue))
        }
    }

    fun hasDeltas(): Boolean = deltas.isNotEmpty()

    fun getDelta(key: Int): PropertyDelta<Int, Any?>? {
        deltas.forEach { if (it.key == key) return it }
        return null
    }

    fun getAllDeltas(): List<PropertyDelta<Int, Any?>> = deltas.toList()

    fun apply(view: android.view.View) {
        deltas.forEach { delta ->
            when (delta.key) {
                1 -> view.visibility = delta.newValue as Int
                2 -> view.alpha = delta.newValue as Float
            }
        }
    }

    fun size(): Int = deltas.size

    fun clearDeltas() {
        while (deltas.isNotEmpty()) {
            deltaPool.release(deltas.removeFirst())
        }
    }
}

data class PropertyDelta<K, V>(
    var key: K,
    var oldValue: V,
    var newValue: V
)