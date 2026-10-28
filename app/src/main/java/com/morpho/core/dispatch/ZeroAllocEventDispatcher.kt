package com.morpho.core.dispatch

import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View

object ZeroAllocEventDispatcher {
    private val handler = Handler(Looper.getMainLooper())
    private const val EVENT_BASE = 1000

    fun dispatch(view: View, event: FastEvent): Boolean {
        return when (event.type) {
            FastEventType.CLICK -> view.performClick()
            FastEventType.LONG_CLICK -> view.performLongClick()
            FastEventType.FOCUS_CHANGE -> {
                view.onFocusChangeListener?.onFocusChange(view, event.hasFocus)
                true
            }
        }
    }

    fun postEvent(view: View, event: FastEvent, delay: Long = 0) {
        val msg = handler.obtainMessage(EVENT_BASE + event.type.ordinal)
        msg.obj = EventData(view, event)
        if (delay > 0) {
            handler.sendMessageDelayed(msg, delay)
        } else {
            handler.sendMessage(msg)
        }
    }

    fun cancelEvents() {
        handler.removeCallbacksAndMessages(null)
    }
}

data class FastEvent(
    val type: FastEventType,
    val hasFocus: Boolean = false
)

enum class FastEventType {
    CLICK, LONG_CLICK, FOCUS_CHANGE
}

data class EventData(
    val view: View,
    val event: FastEvent
)

object EventPool {
    private const val MAX_POOL_SIZE = 50
    private val tlPool = ThreadLocal.withInitial { mutableListOf<FastEvent>() }

    fun acquire(type: FastEventType): FastEvent {
        val pool = tlPool.get()!!
        return if (pool.isNotEmpty()) pool.removeLast() else FastEvent(type)
    }

    fun release(event: FastEvent) {
        val pool = tlPool.get()!!
        if (pool.size < MAX_POOL_SIZE) pool.add(event)
    }

    fun clear() {
        tlPool.get()!!.clear()
    }
}

class EventRouter(private val viewGroup: android.view.ViewGroup) {
    private val listeners = mutableMapOf<FastEventType, MutableList<ViewCallback>>()

    fun register(type: FastEventType, view: View, callback: () -> Unit) {
        val list = listeners.getOrPut(type) { mutableListOf() }
        list.add(ViewCallback(view, callback))
    }

    fun unregister(view: View) {
        listeners.values.forEach { list ->
            list.removeIf { it.view == view }
        }
    }

    fun route(type: FastEventType, view: View): Boolean {
        val list = listeners[type] ?: return false
        val callback = list.find { it.view == view } ?: return false
        callback.execute()
        return true
    }

    fun clear() {
        listeners.clear()
    }

    private class ViewCallback(val view: View, val callback: () -> Unit) {
        fun execute() = callback()
    }
}

object FastEventBus {
    private val subscriptions = mutableMapOf<String, MutableList<Subscriber>>()

    fun subscribe(topic: String, callback: (Any?) -> Unit) {
        val list = subscriptions.getOrPut(topic) { mutableListOf() }
        list.add(Subscriber(callback))
    }

    fun publish(topic: String, data: Any? = null) {
        val list = subscriptions[topic] ?: return
        list.forEach { it.invoke(data) }
    }

    fun unsubscribe(topic: String) {
        subscriptions.remove(topic)
    }

    fun clear() {
        subscriptions.clear()
    }

    private class Subscriber(private val callback: (Any?) -> Unit) {
        fun invoke(data: Any?) {
            try {
                callback(data)
            } catch (e: Exception) {
                Log.w("ZeroAllocEventDispatcher", "Callback threw exception", e)
            }
        }
    }
}
