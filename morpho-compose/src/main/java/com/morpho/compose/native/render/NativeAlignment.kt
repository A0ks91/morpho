package com.morpho.compose.nativeui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

private val partsCache = java.util.concurrent.ConcurrentHashMap<String, Set<String>>(64)

/** Gravity strings repeat on every recomposition, so the split is cached instead of rebuilt each time. */
private fun parts(g: String): Set<String> {
    partsCache[g]?.let { return it }
    val parsed = g.split('|').map { it.trim() }.toSet()
    if (partsCache.size > 512) partsCache.clear()
    partsCache[g] = parsed
    return parsed
}

@com.morpho.annot.MorphoInternalApi public fun hAlign(g: String): androidx.compose.ui.Alignment.Horizontal =
    parts(g).let {
        when {
            "center_horizontal" in it || "center" in it -> androidx.compose.ui.Alignment.CenterHorizontally
            "end" in it -> androidx.compose.ui.Alignment.End
            "right" in it -> androidx.compose.ui.AbsoluteAlignment.Right
            "left" in it -> androidx.compose.ui.AbsoluteAlignment.Left
            else -> androidx.compose.ui.Alignment.Start
        }
    }

@com.morpho.annot.MorphoInternalApi public fun vAlign(g: String): androidx.compose.ui.Alignment.Vertical =
    parts(g).let {
        when {
            "center_vertical" in it || "center" in it -> androidx.compose.ui.Alignment.CenterVertically
            "bottom" in it -> androidx.compose.ui.Alignment.Bottom
            else -> androidx.compose.ui.Alignment.Top
        }
    }

@com.morpho.annot.MorphoInternalApi public fun vArrangement(g: String): androidx.compose.foundation.layout.Arrangement.Vertical =
    parts(g).let {
        when {
            "center_vertical" in it || "center" in it -> androidx.compose.foundation.layout.Arrangement.Center
            "bottom" in it -> androidx.compose.foundation.layout.Arrangement.Bottom
            else -> androidx.compose.foundation.layout.Arrangement.Top
        }
    }

@com.morpho.annot.MorphoInternalApi public fun hArrangement(g: String): androidx.compose.foundation.layout.Arrangement.Horizontal =
    parts(g).let {
        when {
            "center_horizontal" in it || "center" in it -> androidx.compose.foundation.layout.Arrangement.Center
            "end" in it -> androidx.compose.foundation.layout.Arrangement.End
            "right" in it -> androidx.compose.foundation.layout.Arrangement.Absolute.Right
            "left" in it -> androidx.compose.foundation.layout.Arrangement.Absolute.Left
            else -> androidx.compose.foundation.layout.Arrangement.Start
        }
    }

@com.morpho.annot.MorphoInternalApi public fun boxAlign(g: String): androidx.compose.ui.Alignment =
    parts(g).let {
        // h: 0 start, 1 center, 2 end (logical); 3 absolute left, 4 absolute right
        val h =
            when {
                "center_horizontal" in it || "center" in it -> 1
                "end" in it -> 2
                "right" in it -> 4
                "left" in it -> 3
                else -> 0
            }
        val v =
            when {
                "center_vertical" in it || "center" in it -> 1
                "bottom" in it -> 2
                else -> 0
            }
        androidx.compose.ui.Alignment.Companion.let { a ->
            val abs = androidx.compose.ui.AbsoluteAlignment
            when (h) {
                3 ->
                    when (v) {
                        0 -> abs.TopLeft
                        1 -> abs.CenterLeft
                        else -> abs.BottomLeft
                    }
                4 ->
                    when (v) {
                        0 -> abs.TopRight
                        1 -> abs.CenterRight
                        else -> abs.BottomRight
                    }
                else ->
                    when (v * 3 + h) {
                        0 -> a.TopStart
                        1 -> a.TopCenter
                        2 -> a.TopEnd
                        3 -> a.CenterStart
                        4 -> a.Center
                        5 -> a.CenterEnd
                        6 -> a.BottomStart
                        7 -> a.BottomCenter
                        else -> a.BottomEnd
                    }
            }
        }
    }

/** Logical start/end follow the layout direction; left/right are absolute. */
@com.morpho.annot.MorphoInternalApi public fun textAlignFor(g: String): androidx.compose.ui.text.style.TextAlign? =
    parts(g).let {
        when {
            "center_horizontal" in it || "center" in it -> androidx.compose.ui.text.style.TextAlign.Center
            "end" in it -> androidx.compose.ui.text.style.TextAlign.End
            "right" in it -> androidx.compose.ui.text.style.TextAlign.Right
            "left" in it -> androidx.compose.ui.text.style.TextAlign.Left
            "start" in it -> androidx.compose.ui.text.style.TextAlign.Start
            else -> null
        }
    }
