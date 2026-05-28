package com.morpho.core.bind

import java.util.ArrayList

class ObservableArrayList<T> : ArrayList<T>() {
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

    override fun add(element: T): Boolean {
        val result = super.add(element)
        if (result) notifyChange()
        return result
    }

    override fun add(index: Int, element: T) {
        super.add(index, element)
        notifyChange()
    }

    override fun addAll(elements: Collection<T>): Boolean {
        val result = super.addAll(elements)
        if (result) notifyChange()
        return result
    }

    override fun addAll(index: Int, elements: Collection<T>): Boolean {
        val result = super.addAll(index, elements)
        if (result) notifyChange()
        return result
    }

    override fun removeAt(index: Int): T {
        val result = super.removeAt(index)
        notifyChange()
        return result
    }

    override fun remove(element: T): Boolean {
        val result = super.remove(element)
        if (result) notifyChange()
        return result
    }

    override fun clear() {
        if (isNotEmpty()) {
            super.clear()
            notifyChange()
        }
    }

    override fun set(index: Int, element: T): T {
        val result = super.set(index, element)
        notifyChange()
        return result
    }
}
