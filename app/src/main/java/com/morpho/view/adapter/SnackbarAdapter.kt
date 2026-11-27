package com.morpho.view.adapter

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** A static snackbar-style bar: dark rounded background, a message (`text`) and an optional `actionText`. */
internal class MorphoSnackbar(context: Context) : FrameLayout(context) {
    val message = TextView(context).apply { setTextColor(Color.WHITE); textSize = 14f }
    val action = TextView(context).apply { setTextColor(Color.parseColor("#BB86FC")); textSize = 14f; visibility = GONE; setPadding(32, 0, 0, 0) }
    init {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 24, 32, 24)
            addView(message, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            addView(action, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        super.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        background = GradientDrawable().apply { setColor(Color.parseColor("#323232")); cornerRadius = 12f }
    }
}

internal class SnackbarAdapter : ViewAdapter<MorphoSnackbar> {
    override fun createView(context: Context) = MorphoSnackbar(context)
    override fun applyAttributes(view: MorphoSnackbar, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        view.message.text = blueprint.string(Attr.TEXT) ?: ""
        val a = blueprint.string(Attr.ACTION_TEXT)
        view.action.text = a ?: ""
        view.action.visibility = if (a.isNullOrEmpty()) android.view.View.GONE else android.view.View.VISIBLE
    }
}
