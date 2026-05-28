package com.morpho.core.animation

import android.view.View

object ViewAnimations {
    private const val DEFAULT_DURATION = 300L
    
    fun fadeIn(view: View, duration: Long = DEFAULT_DURATION) {
        view.alpha = 0f
        view.visibility = View.VISIBLE
        view.animate().alpha(1f).setDuration(duration).start()
    }

    fun fadeOut(view: View, duration: Long = DEFAULT_DURATION, gone: Boolean = true) {
        view.animate().alpha(0f).setDuration(duration).withEndAction {
            if (gone) view.visibility = View.GONE
        }.start()
    }

    fun slideIn(view: View, fromRight: Boolean = true, duration: Long = DEFAULT_DURATION) {
        val startX = if (fromRight) view.width.toFloat() else -view.width.toFloat()
        view.translationX = startX
        view.visibility = View.VISIBLE
        view.animate().translationX(0f).setDuration(duration).start()
    }

    fun slideOut(view: View, toRight: Boolean = true, duration: Long = DEFAULT_DURATION) {
        val endX = if (toRight) view.width.toFloat() else -view.width.toFloat()
        view.animate().translationX(endX).setDuration(duration).withEndAction {
            view.visibility = View.GONE
        }.start()
    }

    fun scaleIn(view: View, duration: Long = DEFAULT_DURATION) {
        view.scaleX = 0f
        view.scaleY = 0f
        view.visibility = View.VISIBLE
        view.animate().scaleX(1f).scaleY(1f).setDuration(duration).start()
    }
}