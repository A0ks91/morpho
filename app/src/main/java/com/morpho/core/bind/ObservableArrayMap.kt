package com.morpho.core.bind

import java.util.LinkedHashMap

class ObservableArrayMap<K, V> : LinkedHashMap<K, V>() {
    private val observers = ArrayList<PropertyObserver>(2)
    private var id = 0

    fun setPropertyId(id: Int) { this.id = id }

    fun addObserver(observer: PropertyObserver) {
        if (!observers.contains(observer)) observers.add(observer)
    }

    fun removeObserver(observer: PropertyObserver) {
        observers.remove(observer)
    }

    private fun notifyChange() {
        for (i in observers.indices) observers[i].onChanged(id, id)
    }

    override fun put(key: K, value: V): V? {
        val result = super.put(key, value)
        notifyChange()
        return result
    }

    override fun putAll(from: Map<out K, V>) {
        super.putAll(from)
        notifyChange()
    }

    override fun remove(key: K): V? {
        val result = super.remove(key)
        if (result != null) notifyChange()
        return result
    }

    override fun clear() {
        if (isNotEmpty()) {
            super.clear()
            notifyChange()
        }
    }
}
