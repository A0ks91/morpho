package com.morpho.ui.debug

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.ViewGroup

object LayoutDebugOverlay {
    private var isEnabled = false
    private val boundsPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.MAGENTA
    }
    private val idPaint = Paint().apply {
        textSize = 24f
        color = Color.CYAN
        isAntiAlias = true
    }

    fun enable() { isEnabled = true }
    fun disable() { isEnabled = false }
    fun isEnabled() = isEnabled

    fun draw(view: View, canvas: Canvas) {
        if (!isEnabled) return
        
        val location = IntArray(2)
        view.getLocationInWindow(location)
        
        val rect = RectF(
            location[0].toFloat(),
            location[1].toFloat(),
            location[0] + view.width.toFloat(),
            location[1] + view.height.toFloat()
        )
        canvas.drawRect(rect, boundsPaint)
        
        view.id.takeIf { it != View.NO_ID }?.let { id ->
            val idName = view.context.resources.getResourceEntryName(id)
            canvas.drawText(idName, rect.left, rect.top - 4, idPaint)
        }
        
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                draw(view.getChildAt(i), canvas)
            }
        }
    }

    fun install(view: View) {
        if (view !is DebugOverlayView) {
            (view as? ViewGroup)?.addView(DebugOverlayView(view.context), 0)
        }
    }

    private class DebugOverlayView(context: Context) : View(context) {
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            LayoutDebugOverlay.draw(parent as View, canvas)
        }
    }
}

object DebugBounds {
    fun outline(view: View, color: Int = Color.MAGENTA) {
        view.foreground = object : android.graphics.drawable.ShapeDrawable() {
            override fun draw(canvas: Canvas) {
                val paint = paint
                paint.color = color
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = 2f
                canvas.drawRect(0f, 0f, view.width.toFloat(), view.height.toFloat(), paint)
            }
        }
    }
}