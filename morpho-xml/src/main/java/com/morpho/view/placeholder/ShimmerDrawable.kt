package com.morpho.view.placeholder

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.view.animation.LinearInterpolator

/**
 * An opt-in loading placeholder: a base colour with a lighter band sweeping across it. Nothing uses it unless it is set as a view's
 * background (or foreground). It only animates while it is visible and started, and it allocates one gradient, reused across frames.
 */
public class ShimmerDrawable(
    private val baseColor: Int = 0xFFE0E0E0.toInt(),
    private val highlightColor: Int = 0xFFF5F5F5.toInt(),
    private val durationMs: Long = 1200L,
) : Drawable(),
    Animatable {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var gradient: LinearGradient? = null
    private var gradientWidth = 0
    private var progress = 0f
    private val animator: ValueAnimator =
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidateSelf()
            }
        }

    override fun draw(canvas: Canvas) {
        val w = bounds.width()
        if (w <= 0) return
        if (gradient == null || gradientWidth != w) {
            gradient =
                LinearGradient(
                    0f,
                    0f,
                    w.toFloat(),
                    0f,
                    intArrayOf(baseColor, highlightColor, baseColor),
                    floatArrayOf(0.25f, 0.5f, 0.75f),
                    Shader.TileMode.CLAMP,
                )
            gradientWidth = w
        }
        paint.shader = gradient
        val save = canvas.save()
        canvas.clipRect(bounds)
        canvas.translate(bounds.left + (progress * 2f - 1f) * w, bounds.top.toFloat())
        canvas.drawRect(-w.toFloat(), 0f, 2f * w, bounds.height().toFloat(), paint)
        canvas.restoreToCount(save)
    }

    override fun start() {
        if (!animator.isStarted) animator.start()
    }

    override fun stop() {
        animator.cancel()
    }

    override fun isRunning(): Boolean = animator.isRunning

    override fun setVisible(
        visible: Boolean,
        restart: Boolean,
    ): Boolean {
        val changed = super.setVisible(visible, restart)
        if (!visible) stop()
        return changed
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Required by Drawable", ReplaceWith("PixelFormat.TRANSLUCENT"))
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
