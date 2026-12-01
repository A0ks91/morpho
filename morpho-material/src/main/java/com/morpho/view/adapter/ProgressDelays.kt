package com.morpho.view.adapter
import androidx.core.view.isVisible

import android.content.Context
import android.os.SystemClock
import android.view.View
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator

/**
 * showDelay / minHideDelay for progress indicators. Material keeps both as private final fields with no setter,
 * so Morpho does the timing itself: [show] waits [showDelay] ms (a [hide] before that means it never appears),
 * and [hide] waits until the indicator has been up for [minHideDelay] ms. Applies to show()/hide() and to plain setVisibility changes, including the visibility a layout sets.
 */
@com.morpho.annot.MorphoInternalApi public class ProgressDelayer(
    private val view: View,
    private val doShow: () -> Unit,
    private val doHide: () -> Unit,
    private val applyVisibility: (Int) -> Unit = { },
) {
    public var showDelay: Int = 0
        set(value) {
            val old = field
            field = value.coerceAtLeast(0)
            cancel()
            // A layout that is visible from the start waits showDelay before it first appears, like Material's own attach path.
            if (field > 0 && old == 0 && !shown && view.isVisible) {
                applyVisibility(View.INVISIBLE)
                visShowPending = true
                handler.postDelayed(visShow, field.toLong())
            }
        }
    public var minHideDelay: Int = 0
        set(value) {
            field = value.coerceAtLeast(0)
            cancel()
        }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var shownAt = 0L
    private var shown = false
    private var bypass = false
    private var visShowPending = false
    private var visHidePending = false
    private var pendingHide = View.INVISIBLE
    private val showTask =
        Runnable {
            shownAt = SystemClock.uptimeMillis()
            shown = true
            run(doShow)
        }
    private val hideTask =
        Runnable {
            shown = false
            run(doHide)
        }
    private val visShow =
        Runnable {
            visShowPending = false
            shownAt = SystemClock.uptimeMillis()
            shown = true
            applyVisibility(View.VISIBLE)
        }
    private val visHide =
        Runnable {
            visHidePending = false
            shown = false
            applyVisibility(pendingHide)
        }

    // show() and hide() call Material, which calls setVisibility itself; those inner calls must not be delayed again.
    private fun run(block: () -> Unit) {
        val was = bypass
        bypass = true
        try {
            block()
        } finally {
            bypass = was
        }
    }

    /** Detach or screen close during a wait: drop the timers but land the view in the state it was heading to, so a re-attach never finds it stuck invisible. */
    public fun detach() {
        val wasShowing = visShowPending
        val hiding = visHidePending
        cancel()
        if (wasShowing) {
            shown = true
            shownAt = SystemClock.uptimeMillis()
            applyVisibility(View.VISIBLE)
        } else if (hiding) {
            shown = false
            applyVisibility(pendingHide)
        }
    }

    public fun cancel() {
        handler.removeCallbacks(showTask)
        handler.removeCallbacks(hideTask)
        handler.removeCallbacks(visShow)
        visShowPending = false
        handler.removeCallbacks(visHide)
        visHidePending = false
    }

    /** Plain visibility changes (setVisibility, layout attrs) get the same delays as show() and hide(). */
    public fun setVisibility(target: Int) {
        if (bypass) {
            applyVisibility(target)
            return
        }
        if (showDelay == 0 && minHideDelay == 0) {
            handler.removeCallbacks(visShow)
            visShowPending = false
            handler.removeCallbacks(visHide)
            // Not marked shown here: a visibility set before the delay attrs are read must still be delayed, whatever the attr order.
            if (target != View.VISIBLE) shown = false
            applyVisibility(target)
            return
        }
        if (target == View.VISIBLE) {
            handler.removeCallbacks(visHide)
            if (shown) {
                applyVisibility(View.VISIBLE)
            } else if (!visShowPending) {
                visShowPending = true
                handler.postDelayed(visShow, showDelay.toLong())
            }
        } else {
            handler.removeCallbacks(visShow)
            visShowPending = false
            val wait = if (shown) minHideDelay - (SystemClock.uptimeMillis() - shownAt) else 0L
            if (wait > 0) {
                pendingHide = target
                visHidePending = true
                handler.removeCallbacks(visHide)
                handler.postDelayed(visHide, wait)
            } else {
                shown = false
                applyVisibility(target)
            }
        }
    }

    public fun show() {
        handler.removeCallbacks(hideTask)
        if (showDelay > 0) {
            handler.removeCallbacks(showTask)
            handler.postDelayed(showTask, showDelay.toLong())
        } else {
            showTask.run()
        }
    }

    public fun hide() {
        handler.removeCallbacks(showTask)
        val wait = if (shown) minHideDelay - (SystemClock.uptimeMillis() - shownAt) else 0L
        if (wait > 0) {
            handler.removeCallbacks(hideTask)
            handler.postDelayed(hideTask, wait)
        } else {
            hideTask.run()
        }
    }
}

@com.morpho.annot.MorphoInternalApi public class DelayedCircularProgress(
    context: Context,
) : CircularProgressIndicator(context) {
    public val delayer: ProgressDelayer = ProgressDelayer(this, { super.show() }, { super.hide() }, { super.setVisibility(it) })

    override fun show(): Unit = delayer.show()

    override fun hide(): Unit = delayer.hide()

    override fun setVisibility(visibility: Int): Unit = delayer.setVisibility(visibility)

    override fun onDetachedFromWindow() {
        delayer.detach()
        super.onDetachedFromWindow()
    }
}

@com.morpho.annot.MorphoInternalApi public class DelayedLinearProgress(
    context: Context,
) : LinearProgressIndicator(context) {
    public val delayer: ProgressDelayer = ProgressDelayer(this, { super.show() }, { super.hide() }, { super.setVisibility(it) })

    override fun show(): Unit = delayer.show()

    override fun hide(): Unit = delayer.hide()

    override fun setVisibility(visibility: Int): Unit = delayer.setVisibility(visibility)

    override fun onDetachedFromWindow() {
        delayer.detach()
        super.onDetachedFromWindow()
    }
}
