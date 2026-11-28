package com.morpho.core.bind

import java.util.concurrent.atomic.AtomicInteger

public interface PropertyObserver {
    public fun onChanged(
        sender: Int,
        propertyId: Int,
    )
}

public interface ObservableValue {
    public val id: Int

    public fun getInt(): Int

    public fun getFloat(): Float

    public fun getString(): String

    public fun addObserver(observer: PropertyObserver)

    public fun removeObserver(observer: PropertyObserver)
}

public class IntProperty(
    override val id: Int,
    initialValue: Int = 0,
) : ObservableValue {
    private var value = initialValue
    private var observers: Array<PropertyObserver>? = null
    private var observerCount = 0

    override fun getInt(): Int = value

    override fun getFloat(): Float = value.toFloat()

    override fun getString(): String = value.toString()

    public fun set(newValue: Int) {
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
        for (i in 0 until observerCount) {
            if (arr[i] === observer) return
        }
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
                // Scrub the tail slot so the removed observer can be collected.
                // (It used to copy arr[0] over it, which kept a stale reference
                // and left the removed observer in place when it was the only one.)
                @Suppress("UNCHECKED_CAST")
                (arr as Array<PropertyObserver?>)[--observerCount] = null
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

public class FloatProperty(
    override val id: Int,
    initialValue: Float = 0f,
) : ObservableValue {
    private var bits = java.lang.Float.floatToRawIntBits(initialValue)
    private var observers: Array<PropertyObserver>? = null
    private var observerCount = 0

    override fun getInt(): Int = getFloat().toInt()

    override fun getFloat(): Float = java.lang.Float.intBitsToFloat(bits)

    override fun getString(): String = getFloat().toString()

    public fun set(newValue: Float) {
        val newBits = java.lang.Float.floatToRawIntBits(newValue)
        if (newBits != bits) {
            bits = newBits
            notifyChange()
        }
    }

    override fun addObserver(observer: PropertyObserver) {
        val arr =
            observers ?: run {
                observers = arrayOf(observer)
                observerCount = 1
                return
            }
        for (i in 0 until observerCount) {
            if (arr[i] === observer) return
        }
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
                @Suppress("UNCHECKED_CAST")
                (arr as Array<PropertyObserver?>)[--observerCount] =
                    null
                return
            }
        }
    }

    private fun notifyChange() {
        val arr = observers ?: return
        for (i in 0 until observerCount) arr[i].onChanged(id, id)
    }
}

private val ID_GEN = AtomicInteger(1)

public fun nextPropertyId(): Int = ID_GEN.incrementAndGet()
