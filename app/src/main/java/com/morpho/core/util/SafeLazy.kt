package com.morpho.core.util

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantLock

class SafeLazy<T>(private val initializer: () -> T) {
    @Volatile private var _value: Any? = UNINITIALIZED
    private val lock = ReentrantLock()

    companion object {
        private val UNINITIALIZED = Any()
    }

    val value: T
        get() {
            @Suppress("UNCHECKED_CAST")
            if (_value === UNINITIALIZED) {
                synchronized(lock) {
                    if (_value === UNINITIALIZED) {
                        _value = initializer()
                    }
                }
            }
            return _value as T
        }

    fun isInitialized(): Boolean = _value !== UNINITIALIZED
}

class ThreadLocalLazy<T>(private val initializer: () -> T) {
    private val storage = object : ThreadLocal<T>() {
        override fun initialValue(): T = initializer()
    }

    val value: T get() = storage.get()
    fun reset() { storage.remove() }
}

class DoubleCheckLazy<T>(private val initializer: () -> T) {
    @Volatile private var _value: T? = null

    val value: T
        get() {
            if (_value == null) {
                synchronized(this) {
                    if (_value == null) {
                        _value = initializer()
                    }
                }
            }
            return _value!!
        }

    fun isInitialized(): Boolean = _value != null
}

class ConcurrentLazy<T>(private val initializer: () -> T) {
    private val storage = ConcurrentHashMap<String, T>()

    operator fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>): T {
        return storage.getOrPut(property.name) { initializer() }
    }
}