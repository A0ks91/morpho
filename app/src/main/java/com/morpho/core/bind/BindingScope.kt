package com.morpho.core.bind

import com.morpho.core.render.Attr

class BindingScope : Bindable {
    private val values = IntArray(128)
    private val hasValue = LongArray(2)

    override fun get(propId: Int): Any? {
        if (propId < 0 || propId >= 128) return null
        val bit = 1L shl propId
        if ((hasValue[propId ushr 6] and bit) == 0L) return null
        return values[propId]
    }

    override fun set(propId: Int, value: Any?) {
        if (propId < 0 || propId >= 128) return
        val bit = 1L shl propId
        hasValue[propId ushr 6] = hasValue[propId ushr 6] or bit
        values[propId] = value.hashCode()
    }

    fun setInt(propId: Int, value: Int) {
        val bit = 1L shl propId
        hasValue[propId ushr 6] = hasValue[propId ushr 6] or bit
        values[propId] = value
    }

    fun setVariable(name: String, value: Any?) {
        val id = Attr.fromString(name)
        if (value is Int) setInt(id, value)
        else set(id, value)
    }

    fun clear() {
        hasValue[0] = 0L; hasValue[1] = 0L
    }
}
