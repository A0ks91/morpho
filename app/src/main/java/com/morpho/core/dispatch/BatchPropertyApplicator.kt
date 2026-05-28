package com.morpho.core.dispatch

import android.view.Choreographer
import android.view.View
import com.morpho.core.render.Attr
import java.util.ArrayDeque

data class PropertyUpdate(
    var view: View? = null,
    var attrKey: Int = 0,
    var value: Any? = null
)

object BatchPropertyApplicator {
    private val pendingUpdates = ArrayDeque<PropertyUpdate>(64)
    private val updatePool = mutableListOf<PropertyUpdate>()
    private var isScheduled = false
    private val callback = Choreographer.FrameCallback { flush() }

    private var suppressLayout = false

    private fun acquireUpdate(): PropertyUpdate {
        return if (updatePool.isNotEmpty()) {
            updatePool.removeLast()
        } else {
            PropertyUpdate(null, 0, null)
        }
    }

    private fun releaseUpdate(update: PropertyUpdate) {
        if (updatePool.size < 64) {
            updatePool.add(update)
        }
    }

    private fun parseVisibility(value: Any?): Int = when (value) {
        is Int -> value
        is String -> when {
            value.equals("gone", ignoreCase = true) -> View.GONE
            value.equals("invisible", ignoreCase = true) -> View.INVISIBLE
            else -> View.VISIBLE
        }
        else -> View.VISIBLE
    }

    fun scheduleUpdate(view: View, attrKey: Int, value: Any?) {
        synchronized(pendingUpdates) {
            acquireUpdate().let { update ->
                update.view = view
                update.attrKey = attrKey
                update.value = value
                pendingUpdates.addLast(update)
            }
            if (!isScheduled) {
                isScheduled = true
                Choreographer.getInstance().postFrameCallback(callback)
            }
        }
    }

    fun flush() {
        val updates = ArrayDeque<PropertyUpdate>()
        synchronized(pendingUpdates) {
            if (!isScheduled) return
            isScheduled = false
            while (pendingUpdates.isNotEmpty()) {
                updates.addLast(pendingUpdates.removeLast())
            }
        }

        suppressLayout = true
        val layoutAffected = java.util.HashSet<View>()

        while (updates.isNotEmpty()) {
            val update = updates.removeLast()
            val view = update.view ?: continue
            when (update.attrKey) {
                Attr.VISIBILITY -> {
                    view.visibility = parseVisibility(update.value)
                    layoutAffected.add(view)
                }
                Attr.ALPHA -> view.alpha = (update.value as? Number)?.toFloat() ?: 1.0f
                Attr.BACKGROUND -> {
                    val v = update.value
                    if (v is Int) view.setBackgroundColor(v)
                    else if (v is String && v.startsWith("#")) {
                        view.setBackgroundColor(android.graphics.Color.parseColor(v))
                    }
                }
                Attr.TEXT -> {
                    if (view is android.widget.TextView) {
                        view.text = update.value.toString()
                    }
                }
            }
            releaseUpdate(update)
        }

        suppressLayout = false
        for (v in layoutAffected) {
            v.requestLayout()
        }
    }

    fun cancel() {
        synchronized(pendingUpdates) {
            pendingUpdates.clear()
            isScheduled = false
            updatePool.clear()
        }
    }

    fun getPendingCount(): Int = pendingUpdates.size
}
