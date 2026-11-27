package com.morpho.view.adapter

import android.content.Context
import android.os.SystemClock
import android.view.View
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * showDelay / minHideDelay for progress indicators. Material keeps both as private final fields with no setter,
 * so Morpho does the timing itself: [show] waits [showDelay] ms (a [hide] before that means it never appears),
 * and [hide] waits until the indicator has been up for [minHideDelay] ms. Applies to explicit show()/hide() calls.
 */
internal class ProgressDelayer(view: View, private val doShow: () -> Unit, private val doHide: () -> Unit) {
    var showDelay: Int = 0
        set(value) { field = value.coerceAtLeast(0); cancel() }
    var minHideDelay: Int = 0
        set(value) { field = value.coerceAtLeast(0); cancel() }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var shownAt = 0L
    private var shown = false
    private val showTask = Runnable { shownAt = SystemClock.uptimeMillis(); shown = true; doShow() }
    private val hideTask = Runnable { shown = false; doHide() }

    fun cancel() {
        handler.removeCallbacks(showTask)
        handler.removeCallbacks(hideTask)
    }

    fun show() {
        handler.removeCallbacks(hideTask)
        if (showDelay > 0) {
            handler.removeCallbacks(showTask)
            handler.postDelayed(showTask, showDelay.toLong())
        } else showTask.run()
    }

    fun hide() {
        handler.removeCallbacks(showTask)
        val wait = if (shown) minHideDelay - (SystemClock.uptimeMillis() - shownAt) else 0L
        if (wait > 0) {
            handler.removeCallbacks(hideTask)
            handler.postDelayed(hideTask, wait)
        } else hideTask.run()
    }
}

internal class DelayedCircularProgress(context: Context) : CircularProgressIndicator(context) {
    val delayer = ProgressDelayer(this, { super.show() }, { super.hide() })
    override fun show() = delayer.show()
    override fun hide() = delayer.hide()
    override fun onDetachedFromWindow() { delayer.cancel(); super.onDetachedFromWindow() }
}

internal class DelayedLinearProgress(context: Context) : LinearProgressIndicator(context) {
    val delayer = ProgressDelayer(this, { super.show() }, { super.hide() })
    override fun show() = delayer.show()
    override fun hide() = delayer.hide()
    override fun onDetachedFromWindow() { delayer.cancel(); super.onDetachedFromWindow() }
}
