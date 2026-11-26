package com.morpho.core.dispatch

import android.view.Choreographer
import android.view.View
import com.morpho.core.render.Attr
import java.util.ArrayDeque

internal data class PropertyUpdate(
    var view: View? = null,
    var attrKey: Int = 0,
    var value: Any? = null
)

internal object BatchPropertyApplicator {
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
                updates.addLast(pendingUpdates.removeFirst())
            }
        }

        suppressLayout = true
        val layoutAffected = java.util.HashSet<View>()

        try {
            while (updates.isNotEmpty()) {
                val update = updates.removeFirst()
                try {
                    val view = update.view
                    if (view != null) when (update.attrKey) {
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
                } catch (e: Exception) {
                    // One bad update must not kill the batch or wedge
                    // suppressLayout forever (review: flush had no guard).
                    android.util.Log.w("BatchPropertyApplicator", "update failed", e)
                } finally {
                    releaseUpdate(update)
                }
            }
        } finally {
            suppressLayout = false
        }
        for (v in layoutAffected) {
            v.requestLayout()
        }

        // Updates scheduled while we flushed still need a frame.
        synchronized(pendingUpdates) {
            if (pendingUpdates.isNotEmpty() && !isScheduled) {
                isScheduled = true
                Choreographer.getInstance().postFrameCallback(callback)
            }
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
