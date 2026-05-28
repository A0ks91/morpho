package com.morpho.core.dispatch

import android.content.Context
import android.view.View
import com.morpho.core.events.ActionRegistry
import com.morpho.core.parser.ActionBinding

import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

object EventDispatcher {
    private val lastExecutionMap = ConcurrentHashMap<ViewKey, Long>()
    private const val DEBOUNCE_MS = 300L

    private data class ViewKey(val viewRef: WeakReference<View>, val action: String) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ViewKey) return false
            return viewRef.get() == other.viewRef.get() && action == other.action
        }

        override fun hashCode(): Int {
            val v = viewRef.get()
            return (v.hashCode() * 31 + action.hashCode())
        }
    }

    fun dispatch(context: Context, view: View, eventType: String, binding: ActionBinding) {
        val now = System.currentTimeMillis()
        val key = ViewKey(WeakReference(view), binding.action)
        val lastTime = lastExecutionMap[key] ?: 0L

        if (now - lastTime < DEBOUNCE_MS) return
        lastExecutionMap[key] = now

        val handler = ActionRegistry.getHandler(binding.action)
        handler?.handle(context, view, binding)
    }

    fun evictView(view: View) {
        val iter = lastExecutionMap.entries.iterator()
        while (iter.hasNext()) {
            val (key, _) = iter.next()
            if (key.viewRef.get() == null || key.viewRef.get() === view) {
                iter.remove()
            }
        }
    }
}
