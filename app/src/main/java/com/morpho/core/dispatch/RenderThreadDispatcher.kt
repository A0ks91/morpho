package com.morpho.core.dispatch

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.View
import com.morpho.core.render.Attr
import java.util.ArrayDeque
import java.util.IdentityHashMap

internal object RenderThreadDispatcher {
    private val choreographer: Choreographer = Choreographer.getInstance()

    enum class PerformanceMode { NORMAL, LOW_POWER }
    var currentMode = PerformanceMode.NORMAL
    private var frameCounter = 0L

    private val pendingOps = IdentityHashMap<View, RenderOp>()
    private val opPool = ArrayDeque<RenderOp>(64)
    private val activeOps = ArrayDeque<RenderOp>(64)
    private val drainBuffer = arrayOfNulls<RenderOp>(64)
    private var drainCount = 0

    private var isScheduled = false

    private fun obtainOp(view: View): RenderOp {
        val op = opPool.pollLast() ?: RenderOp()
        op.view = view
        op.dirtyMask = 0
        return op
    }

    private fun recycleOp(op: RenderOp) {
        op.view = null
        op.dirtyMask = 0
        opPool.addLast(op)
    }

    fun postTransform(view: View, propertyId: Int, value: Float) {
        synchronized(this) {
            val op = pendingOps.getOrPut(view) {
                obtainOp(view).also { activeOps.addLast(it) }
            }

            val index = getPropertyIndex(propertyId)
            if (index >= 0) {
                op.values[index] = value
                op.dirtyMask = op.dirtyMask or (1 shl index)
            }

            scheduleFrame()
        }
    }

    private fun scheduleFrame() {
        if (!isScheduled) {
            isScheduled = true
            choreographer.postFrameCallback {
                executeFrame()
            }
        }
    }

    private fun executeFrame() {
        frameCounter++
        if (currentMode == PerformanceMode.LOW_POWER && frameCounter % 2 != 0L) {
            choreographer.postFrameCallback { executeFrame() }
            return
        }

        // Drain in batches until empty: the old loop applied at most
        // drainBuffer.size ops and then pendingOps.clear() silently dropped
        // the rest, so views kept stale transform values.
        while (true) {
            synchronized(this) {
                drainCount = 0
                while (activeOps.isNotEmpty() && drainCount < drainBuffer.size) {
                    drainBuffer[drainCount++] = activeOps.removeFirst()
                }
                if (activeOps.isEmpty()) {
                    pendingOps.clear()
                    isScheduled = false
                }
            }

            if (drainCount == 0) break
            for (i in 0 until drainCount) {
                val op = drainBuffer[i] ?: continue
                applyOp(op)
                recycleOp(op)
            }
            drainCount = 0
        }
    }

    private fun applyOp(op: RenderOp) {
        val view = op.view ?: return
        val mask = op.dirtyMask
        val vals = op.values

        if (mask and (1 shl 0) != 0) view.translationX = vals[0]
        if (mask and (1 shl 1) != 0) view.translationY = vals[1]
        if (mask and (1 shl 2) != 0) view.translationZ = vals[2]
        if (mask and (1 shl 3) != 0) view.scaleX = vals[3]
        if (mask and (1 shl 4) != 0) view.scaleY = vals[4]
        if (mask and (1 shl 5) != 0) view.rotation = vals[5]
        if (mask and (1 shl 6) != 0) view.rotationX = vals[6]
        if (mask and (1 shl 7) != 0) view.rotationY = vals[7]
        if (mask and (1 shl 8) != 0) view.alpha = vals[8]
    }

    private fun getPropertyIndex(attrId: Int): Int {
        return when (attrId) {
            Attr.TRANSLATION_X -> 0
            Attr.TRANSLATION_Y -> 1
            Attr.TRANSLATION_Z -> 2
            Attr.SCALE_X -> 3
            Attr.SCALE_Y -> 4
            Attr.ROTATION -> 5
            Attr.ROTATION_X -> 6
            Attr.ROTATION_Y -> 7
            Attr.ALPHA -> 8
            else -> -1
        }
    }

    fun getPendingCount(): Int = synchronized(this) { activeOps.size }

    private class RenderOp {
        var view: View? = null
        val values = FloatArray(9)
        var dirtyMask = 0
    }
}

internal object TransformExecutor {
    fun execute(view: View, transform: ViewTransform) {
        view.translationX = transform.translationX
        view.translationY = transform.translationY
        view.translationZ = transform.translationZ
        view.scaleX = transform.scaleX
        view.scaleY = transform.scaleY
        view.rotation = transform.rotation
        view.rotationX = transform.rotationX
        view.rotationY = transform.rotationY
        view.alpha = transform.alpha
    }

    fun lerp(from: ViewTransform, to: ViewTransform, fraction: Float, out: ViewTransform) {
        out.translationX = lerpFloat(from.translationX, to.translationX, fraction)
        out.translationY = lerpFloat(from.translationY, to.translationY, fraction)
        out.translationZ = lerpFloat(from.translationZ, to.translationZ, fraction)
        out.scaleX = lerpFloat(from.scaleX, to.scaleX, fraction)
        out.scaleY = lerpFloat(from.scaleY, to.scaleY, fraction)
        out.rotation = lerpFloat(from.rotation, to.rotation, fraction)
        out.rotationX = lerpFloat(from.rotationX, to.rotationX, fraction)
        out.rotationY = lerpFloat(from.rotationY, to.rotationY, fraction)
        out.alpha = lerpFloat(from.alpha, to.alpha, fraction)
    }

    private fun lerpFloat(start: Float, end: Float, fraction: Float): Float {
        return start + (end - start) * fraction
    }
}

internal class ViewTransform(
    var translationX: Float = 0f,
    var translationY: Float = 0f,
    var translationZ: Float = 0f,
    var scaleX: Float = 1f,
    var scaleY: Float = 1f,
    var rotation: Float = 0f,
    var rotationX: Float = 0f,
    var rotationY: Float = 0f,
    var alpha: Float = 1f
) {
    fun copyFrom(other: ViewTransform) {
        translationX = other.translationX
        translationY = other.translationY
        translationZ = other.translationZ
        scaleX = other.scaleX
        scaleY = other.scaleY
        rotation = other.rotation
        rotationX = other.rotationX
        rotationY = other.rotationY
        alpha = other.alpha
    }
}

internal object AnimationRunner {
    private val runningAnimations = IdentityHashMap<View, AnimationState>()
    private val statePool = ArrayDeque<AnimationState>(32)
    private val tempTransform = ViewTransform()

    fun start(view: View, from: ViewTransform, to: ViewTransform, durationMs: Long) {
        synchronized(this) {
            val state = runningAnimations.getOrPut(view) {
                statePool.pollLast() ?: AnimationState()
            }
            state.startTime = android.os.SystemClock.elapsedRealtime()
            state.duration = durationMs
            state.from.copyFrom(from)
            state.to.copyFrom(to)
        }
    }

    fun update(view: View): Boolean {
        val state = synchronized(this) { runningAnimations[view] } ?: return false

        val elapsed = android.os.SystemClock.elapsedRealtime() - state.startTime

        if (elapsed >= state.duration) {
            TransformExecutor.execute(view, state.to)
            synchronized(this) {
                runningAnimations.remove(view)
                statePool.addLast(state)
            }
            return false
        }

        val fraction = (elapsed.toFloat() / state.duration).coerceIn(0f, 1f)
        TransformExecutor.lerp(state.from, state.to, fraction, tempTransform)
        TransformExecutor.execute(view, tempTransform)

        return true
    }

    fun cancel(view: View) {
        synchronized(this) {
            val state = runningAnimations.remove(view)
            if (state != null) statePool.addLast(state)
        }
    }

    private class AnimationState {
        var startTime: Long = 0
        var duration: Long = 0
        val from = ViewTransform()
        val to = ViewTransform()
    }
}
