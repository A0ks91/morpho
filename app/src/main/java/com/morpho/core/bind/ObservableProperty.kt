package com.morpho.core.bind

import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicInteger

internal interface PropertyObserver {
    fun onChanged(sender: Int, propertyId: Int)
}

internal interface ObservableValue {
    val id: Int
    fun getInt(): Int
    fun getFloat(): Float
    fun getString(): String
    fun addObserver(observer: PropertyObserver)
    fun removeObserver(observer: PropertyObserver)
}

internal class IntProperty(
    override val id: Int,
    initialValue: Int = 0
) : ObservableValue {
    private var value = initialValue
    private var observers: Array<PropertyObserver>? = null
    private var observerCount = 0

    override fun getInt(): Int = value
    override fun getFloat(): Float = value.toFloat()
    override fun getString(): String = value.toString()

    fun set(newValue: Int) {
        if (newValue != value) {
            value = newValue
            notifyChange()
        }
    }

    override fun addObserver(observer: PropertyObserver) {
        val arr = observers
        if (arr == null) {
            observers = arrayOf(observer)
            observerCount = 1
            return
        }
        for (i in 0 until observerCount) { if (arr[i] === observer) return }
        if (observerCount >= arr.size) {
            val newArr = arrayOfNulls<PropertyObserver>(arr.size * 2)
            arr.copyInto(newArr, 0, 0, observerCount)
            newArr[observerCount] = observer
            @Suppress("UNCHECKED_CAST")
            observers = newArr as Array<PropertyObserver>
        } else {
            arr[observerCount] = observer
        }
        observerCount++
    }

    override fun removeObserver(observer: PropertyObserver) {
        val arr = observers ?: return
        for (i in 0 until observerCount) {
            if (arr[i] === observer) {
                val shift = observerCount - i - 1
                if (shift > 0) arr.copyInto(arr, i, i + 1, observerCount)
                arr[--observerCount] = arr[0] // scrub ref
                return
            }
        }
    }

    private fun notifyChange() {
        val arr = observers ?: return
        for (i in 0 until observerCount) {
            arr[i].onChanged(id, id)
        }
    }
}

internal class FloatProperty(
    override val id: Int,
    initialValue: Float = 0f
) : ObservableValue {
    private var bits = java.lang.Float.floatToRawIntBits(initialValue)
    private var observers: Array<PropertyObserver>? = null
    private var observerCount = 0

    override fun getInt(): Int = bits
    override fun getFloat(): Float = java.lang.Float.intBitsToFloat(bits)
    override fun getString(): String = getFloat().toString()

    fun set(newValue: Float) {
        val newBits = java.lang.Float.floatToRawIntBits(newValue)
        if (newBits != bits) {
            bits = newBits
            notifyChange()
        }
    }

    override fun addObserver(observer: PropertyObserver) {
        val arr = observers ?: run { observers = arrayOf(observer); observerCount = 1; return }
        for (i in 0 until observerCount) { if (arr[i] === observer) return }
        if (observerCount >= arr.size) {
            val newArr = arrayOfNulls<PropertyObserver>(arr.size * 2)
            arr.copyInto(newArr, 0, 0, observerCount)
            newArr[observerCount] = observer
            @Suppress("UNCHECKED_CAST")
            observers = newArr as Array<PropertyObserver>
        } else arr[observerCount] = observer
        observerCount++
    }

    override fun removeObserver(observer: PropertyObserver) {
        val arr = observers ?: return
        for (i in 0 until observerCount) { if (arr[i] === observer) {
            val shift = observerCount - i - 1
            if (shift > 0) arr.copyInto(arr, i, i + 1, observerCount)
            arr[--observerCount] = arr[0]; return
        }}
    }

    private fun notifyChange() {
        val arr = observers ?: return
        for (i in 0 until observerCount) arr[i].onChanged(id, id)
    }
}

private val ID_GEN = AtomicInteger(1)
internal fun nextPropertyId(): Int = ID_GEN.incrementAndGet()
