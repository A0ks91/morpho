package com.morpho.view.adapter

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr
import com.morpho.core.render.ResourceResolver

/**
 * Builds a shape background for any view from `background`, `cornerRadius`, `strokeColor`, `strokeWidth`, `gradient`
 * and the state colors `backgroundDisabled/Pressed/Focused/Selected/Checked` (a state list, first match wins in
 * that order). Same attrs and meaning as the Compose path. Material widgets that own their shape (buttons, cards,
 * chips, text fields) keep their own handling, except for gradient and state colors.
 */
@com.morpho.annot.MorphoInternalApi public object ShapeApplier {
    private val STATE_ATTRS =
        intArrayOf(
            Attr.BACKGROUND_DISABLED,
            Attr.BACKGROUND_PRESSED,
            Attr.BACKGROUND_FOCUSED,
            Attr.BACKGROUND_SELECTED,
            Attr.BACKGROUND_CHECKED,
        )

    public fun apply(
        view: View,
        bp: ViewFrame,
    ): Boolean {
        val gradient = bp.string(Attr.GRADIENT)?.let { parseGradient(it) }
        val states = STATE_ATTRS.map { if (bp.hasAttr(it)) bp.getIntAttr(it) else null }
        val owns = !isMaterialShapeOwner(view)
        val hasShapeAttrs = owns && (bp.hasAttr(Attr.CORNER_RADIUS) || bp.hasAttr(Attr.STROKE_COLOR) || bp.hasAttr(Attr.STROKE_WIDTH))
        if (gradient == null && states.all { it == null } && !hasShapeAttrs) return false

        val fill = if (bp.hasAttr(Attr.BACKGROUND)) bp.getIntAttr(Attr.BACKGROUND) else null
        val corner = if (bp.hasAttr(Attr.CORNER_RADIUS)) bp.getIntAttr(Attr.CORNER_RADIUS).toFloat() else 0f
        val strokeW = if (bp.hasAttr(Attr.STROKE_WIDTH)) bp.getIntAttr(Attr.STROKE_WIDTH) else 0
        val strokeC = if (bp.hasAttr(Attr.STROKE_COLOR)) bp.getIntAttr(Attr.STROKE_COLOR) else null

        fun shape(
            color: Int?,
            g: Pair<IntArray, Float>?,
        ): Drawable =
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = corner
                if (g != null) {
                    orientation = orientationFor(g.second)
                    colors = g.first
                } else if (color != null) {
                    setColor(color)
                }
                if (strokeW > 0 && strokeC != null) setStroke(strokeW, strokeC)
            }
        val base = shape(fill, gradient)
        if (states.all { it == null }) {
            view.background = base
            return true
        }
        val list = StateListDrawable()
        states[0]?.let { list.addState(intArrayOf(-android.R.attr.state_enabled), shape(it, null)) }
        states[1]?.let { list.addState(intArrayOf(android.R.attr.state_pressed), shape(it, null)) }
        states[2]?.let { list.addState(intArrayOf(android.R.attr.state_focused), shape(it, null)) }
        states[3]?.let { list.addState(intArrayOf(android.R.attr.state_selected), shape(it, null)) }
        states[4]?.let { list.addState(intArrayOf(android.R.attr.state_checked), shape(it, null)) }
        list.addState(intArrayOf(), base)
        view.background = list
        return true
    }

    private fun isMaterialShapeOwner(v: View): Boolean {
        val n = v.javaClass.name
        if (n.startsWith("com.google.android.material.")) return true
        var c: Class<*>? = v.javaClass
        while (c != null) {
            if (c.name == "androidx.cardview.widget.CardView") return true
            c = c.superclass
        }
        return false
    }

    /** `linear(#c1, #c2, ..., angleDegrees)`; the angle is optional and 0 runs left to right. */
    public fun parseGradient(s: String): Pair<IntArray, Float>? {
        val t = s.trim()
        if (!t.startsWith("linear(") || !t.endsWith(")")) return null
        val parts = t.substring(7, t.length - 1).split(',').map { it.trim() }
        // The angle is the last entry when it is a number; counting parsed colors to locate it
        // misreads the angle whenever a color literal fails to parse.
        val angle = parts.lastOrNull()?.toFloatOrNull()
        val colorParts = if (angle != null) parts.dropLast(1) else parts
        val colors = colorParts.map { ResourceResolver.resolveColorLiteral(it) ?: return null }
        if (colors.size < 2) return null
        return colors.toIntArray() to (angle ?: 0f)
    }

    public fun orientationFor(angle: Float): GradientDrawable.Orientation {
        val a = ((Math.round(angle / 45f) * 45) % 360 + 360) % 360
        return when (a) {
            0 -> GradientDrawable.Orientation.LEFT_RIGHT
            45 -> GradientDrawable.Orientation.TL_BR
            90 -> GradientDrawable.Orientation.TOP_BOTTOM
            135 -> GradientDrawable.Orientation.TR_BL
            180 -> GradientDrawable.Orientation.RIGHT_LEFT
            225 -> GradientDrawable.Orientation.BR_TL
            270 -> GradientDrawable.Orientation.BOTTOM_TOP
            else -> GradientDrawable.Orientation.BL_TR
        }
    }
}
