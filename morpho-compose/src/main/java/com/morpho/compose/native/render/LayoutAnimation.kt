package com.morpho.compose.nativeui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * android:layoutAnimation on a view group: the group's children animate in the first time the layout is shown,
 * each child delayed by a fraction of the child animation's duration (LayoutAnimationController).
 *
 * The controller and its child animation are read straight from the host app's anim resources through the public
 * XmlResourceParser (no reflection). Supported child animation nodes: translate, alpha, scale, rotate and set.
 * Inside a set every property shares one progress over the longest declared duration; per-child durations inside
 * a set are not reproduced.
 */
internal data class AnimDim(
    val value: Float,
    /** Fraction of the child's own size when true. */
    val percent: Boolean = false,
    /** Fraction of the parent size when true (wins over percent). */
    val percentParent: Boolean = false,
)

internal data class LayoutAnim(
    val durationMs: Int = 300,
    val delayFraction: Float = 0.5f,
    val order: String = "normal",
    val startOffsetMs: Int = 0,
    val fromX: AnimDim = AnimDim(0f),
    val toX: AnimDim = AnimDim(0f),
    val fromY: AnimDim = AnimDim(0f),
    val toY: AnimDim = AnimDim(0f),
    val fromAlpha: Float = 1f,
    val toAlpha: Float = 1f,
    val fromScale: Float = 1f,
    val toScale: Float = 1f,
    val fromRotate: Float = 0f,
    val toRotate: Float = 0f,
    val easing: androidx.compose.animation.core.Easing = androidx.compose.animation.core.LinearEasing,
)

private fun parseDim(raw: String?): AnimDim? {
    val s = raw?.trim() ?: return null
    return when {
        s.endsWith("%p") -> s.removeSuffix("%p").toFloatOrNull()?.let { AnimDim(it / 100f, percentParent = true) }
        s.endsWith("%") -> s.removeSuffix("%").toFloatOrNull()?.let { AnimDim(it / 100f, percent = true) }
        else -> s.toFloatOrNull()?.let { AnimDim(it) }
    }
}

private fun easingOf(ref: String?): androidx.compose.animation.core.Easing {
    val n = ref?.substringAfterLast('/')?.lowercase().orEmpty()
    return when {
        "accelerate_decelerate" in n -> androidx.compose.animation.core.FastOutSlowInEasing
        "decelerate" in n -> androidx.compose.animation.core.LinearOutSlowInEasing
        "accelerate" in n -> androidx.compose.animation.core.FastOutLinearInEasing
        "overshoot" in n -> androidx.compose.animation.core.Easing { t -> val u = t - 1f; u * u * ((2f + 1f) * u + 2f) + 1f }
        "anticipate" in n -> androidx.compose.animation.core.Easing { t -> t * t * ((2f + 1f) * t - 2f) }
        "bounce" in n -> androidx.compose.animation.core.Easing { t ->
            val b = { x: Float -> if (x < 1f / 2.75f) 7.5625f * x * x else if (x < 2f / 2.75f) { val y = x - 1.5f / 2.75f; 7.5625f * y * y + 0.75f } else if (x < 2.5f / 2.75f) { val y = x - 2.25f / 2.75f; 7.5625f * y * y + 0.9375f } else { val y = x - 2.625f / 2.75f; 7.5625f * y * y + 0.984375f } }
            b(t)
        }
        else -> androidx.compose.animation.core.LinearEasing
    }
}

/** Reads a `<layoutAnimation>` controller (and its referenced child animation) from anim resources. */
internal fun loadLayoutAnim(ctx: android.content.Context, ref: String): LayoutAnim? {
    val id = com.morpho.core.render.MorphoResources.idOf(ctx, ref, "anim")
    if (id == 0) return null
    var out = LayoutAnim()
    fun read(parser: android.content.res.XmlResourceParser, isController: Boolean) {
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                fun attr(name: String): String? = parser.getAttributeValue("http://schemas.android.com/apk/res/android", name)
                when (parser.name) {
                    "layoutAnimation" -> {
                        out = out.copy(
                            delayFraction = attr("delay")?.toFloatOrNull() ?: out.delayFraction,
                            order = attr("animationOrder")?.trim()?.lowercase() ?: out.order,
                        )
                        // Reference attributes do not always stringify through getAttributeValue, so read the id directly.
                        val cid = parser.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "animation", 0)
                        if (cid != 0) ctx.resources.getAnimation(cid).use { read(it, false) }
                    }
                    "set", "translate", "alpha", "scale", "rotate" -> {
                        if (!isController) {
                            out = out.copy(
                                durationMs = maxOf(out.durationMs.takeIf { it != 300 } ?: 0, attr("duration")?.toIntOrNull() ?: 0).takeIf { it > 0 } ?: out.durationMs,
                                startOffsetMs = attr("startOffset")?.toIntOrNull() ?: out.startOffsetMs,
                                easing = parser.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "interpolator", 0).takeIf { it != 0 }?.let { easingOf(ctx.resources.getResourceEntryName(it)) } ?: out.easing,
                                fromX = parseDim(attr("fromXDelta")) ?: out.fromX,
                                toX = parseDim(attr("toXDelta")) ?: out.toX,
                                fromY = parseDim(attr("fromYDelta")) ?: out.fromY,
                                toY = parseDim(attr("toYDelta")) ?: out.toY,
                                fromAlpha = attr("fromAlpha")?.toFloatOrNull() ?: out.fromAlpha,
                                toAlpha = attr("toAlpha")?.toFloatOrNull() ?: out.toAlpha,
                                fromScale = attr("fromXScale")?.toFloatOrNull() ?: out.fromScale,
                                toScale = attr("toXScale")?.toFloatOrNull() ?: out.toScale,
                                fromRotate = attr("fromDegrees")?.toFloatOrNull() ?: out.fromRotate,
                                toRotate = attr("toDegrees")?.toFloatOrNull() ?: out.toRotate,
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
    }
    return try {
        ctx.resources.getAnimation(id).use { read(it, true) }
        out
    } catch (e: Exception) {
        null
    }
}

@Composable
internal fun rememberLayoutAnim(ref: String): LayoutAnim? {
    if (ref.isEmpty()) return null
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(ref) { loadLayoutAnim(ctx, ref) }
}

/** Plays [anim] once on first composition, delayed by this child's rank in the controller order. */
@Composable
internal fun LayoutAnimatedChild(
    index: Int,
    count: Int,
    anim: LayoutAnim,
    parentSize: androidx.compose.ui.unit.IntSize,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val rank = androidx.compose.runtime.remember(anim, count) {
        val order = (0 until count).toMutableList()
        when (anim.order) {
            "reverse" -> order.reverse()
            "random" -> order.shuffle()
        }
        order.indexOf(index).coerceAtLeast(0)
    }
    val progress = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(anim) {
        progress.animateTo(
            1f,
            androidx.compose.animation.core.tween(
                durationMillis = anim.durationMs,
                delayMillis = anim.startOffsetMs + (rank * anim.delayFraction * anim.durationMs).toInt(),
                easing = anim.easing,
            ),
        )
    }
    fun lerpDim(from: AnimDim, to: AnimDim, t: Float, childPx: Float, parentPx: Float): Float {
        fun px(d: AnimDim) = when {
            d.percentParent -> d.value * parentPx
            d.percent -> d.value * childPx
            else -> d.value
        }
        return px(from) + (px(to) - px(from)) * t
    }
    androidx.compose.foundation.layout.Box(
        modifier.graphicsLayer {
            val t = progress.value
            alpha = anim.fromAlpha + (anim.toAlpha - anim.fromAlpha) * t
            translationX = lerpDim(anim.fromX, anim.toX, t, size.width, parentSize.width.toFloat())
            translationY = lerpDim(anim.fromY, anim.toY, t, size.height, parentSize.height.toFloat())
            val s = anim.fromScale + (anim.toScale - anim.fromScale) * t
            scaleX = s
            scaleY = s
            rotationZ = anim.fromRotate + (anim.toRotate - anim.fromRotate) * t
        },
    ) {
        content()
    }
}
