package com.morpho.view.adapter

import android.content.res.ColorStateList
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.ResourceResolver

/**
 * Builds a [ColorStateList] from a layout value.
 *
 * Accepted values: a color Int/Long, a color literal string ("#RRGGBB"), or a map from state name
 * to color, for example `{"checked": "#6200EE", "disabled": "#9E9E9E", "default": "#000000"}`.
 * Map entries are tried in order, so put the most specific states first; `default` always goes last.
 * State names: pressed, checked, selected, focused, enabled, disabled, activated.
 */
@com.morpho.annot.MorphoInternalApi public object ColorStateLists {
    private val STATES =
        mapOf(
            "pressed" to intArrayOf(android.R.attr.state_pressed),
            "checked" to intArrayOf(android.R.attr.state_checked),
            "selected" to intArrayOf(android.R.attr.state_selected),
            "focused" to intArrayOf(android.R.attr.state_focused),
            "enabled" to intArrayOf(android.R.attr.state_enabled),
            "disabled" to intArrayOf(-android.R.attr.state_enabled),
            "activated" to intArrayOf(android.R.attr.state_activated),
        )

    public fun from(value: Any?): ColorStateList? {
        val single = color(value)
        if (single != null) return ColorStateList.valueOf(single)
        val map = value as? Map<*, *> ?: return null
        val states = ArrayList<IntArray>()
        val colors = ArrayList<Int>()
        var fallback: Int? = null
        for ((k, v) in map) {
            val c = color(v) ?: continue
            val name = k.toString().lowercase()
            if (name == "default") {
                fallback = c
                continue
            }
            val spec = STATES[name] ?: continue
            states += spec
            colors += c
        }
        if (fallback != null) {
            states += intArrayOf()
            colors += fallback
        }
        if (states.isEmpty()) return null
        return ColorStateList(states.toTypedArray(), colors.toIntArray())
    }

    private fun color(v: Any?): Int? =
        when (v) {
            is Int -> v
            is Long -> v.toInt()
            is String -> ResourceResolver.resolveColorLiteral(v)
            else -> null
        }
}

/** Color state list stored under [id] in any of the attribute stores, or null. */
@com.morpho.annot.MorphoInternalApi public fun ViewFrame.colorStateList(id: Int): ColorStateList? {
    if (!hasAttr(id)) return null
    getAttr(id)?.let { ColorStateLists.from(it)?.let { csl -> return csl } }
    string(id)?.let { s -> ColorStateLists.from(s)?.let { return it } }
    return ColorStateLists.from(getIntAttr(id))
}
