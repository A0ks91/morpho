package com.morpho.compose.nativeui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * android:layoutAnimation on a view group: the group's children animate in the first time the layout is shown,
 * each delayed by its rank in the controller order (rank x delay x the child animation's duration).
 * The controller and the child animation are read from the host app's anim resources with the public
 * XmlResourceParser (no reflection). Reference attributes are read with getAttributeResourceValue because
 * binary parsers do not always stringify them through getAttributeValue.
 * Every element inside a set keeps its own duration, startOffset and interpolator; before an element starts
 * its from state applies (fillBefore), after it ends its to state holds (fillAfter), like the platform defaults
 * for enter animations. Supported elements: translate, alpha, scale, rotate; % and %p deltas resolve against
 * the child and parent size.
 */
internal data class AnimDim(
    val value: Float,
    val percent: Boolean = false,
    /** Fraction of the parent size when true (wins over percent). */
    val percentParent: Boolean = false,
)

/** One element of an animation set, with its own timing. A property left null is not touched by this track. */
internal data class AnimTrack(
    val durationMs: Int = 300,
    val startOffsetMs: Int = 0,
    val easing: androidx.compose.animation.core.Easing = androidx.compose.animation.core.LinearEasing,
    val fromX: AnimDim? = null,
    val toX: AnimDim? = null,
    val fromY: AnimDim? = null,
    val toY: AnimDim? = null,
    val fromAlpha: Float? = null,
    val toAlpha: Float? = null,
    val fromScale: Float? = null,
    val toScale: Float? = null,
    val fromRotate: Float? = null,
    val toRotate: Float? = null,
)

internal data class LayoutAnim(
    val tracks: List<AnimTrack> = listOf(AnimTrack()),
    val delayFraction: Float = 0.5f,
    val order: String = "normal",
) {
    /** Total length of the child animation: the latest track end. */
    val totalMs: Int get() = tracks.maxOf { it.startOffsetMs + it.durationMs }
}

private fun parseDim(raw: String?): AnimDim? {
    val s = raw?.trim() ?: return null
    return when {
        s.endsWith("%p") -> s.removeSuffix("%p").toFloatOrNull()?.let { AnimDim(it / 100f, percentParent = true) }
        s.endsWith("%") -> s.removeSuffix("%").toFloatOrNull()?.let { AnimDim(it / 100f, percent = true) }
        else -> s.toFloatOrNull()?.let { AnimDim(it) }
    }
}

private fun easingOf(name: String?): androidx.compose.animation.core.Easing {
    val n = name?.substringAfterLast('/')?.lowercase().orEmpty()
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
    var delayFraction = 0.5f
    var order = "normal"
    var tracks = mutableListOf<AnimTrack>()

    fun ns(name: String) = "http://schemas.android.com/apk/res/android" to name

    fun readChild(parser: android.content.res.XmlResourceParser) {
        // Set-level attributes become defaults for elements that do not declare their own.
        var defDuration = 300
        var defStartOffset = 0
        var defEasing = androidx.compose.animation.core.LinearEasing
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                fun attr(name: String): String? = parser.getAttributeValue(ns(name).first, name)
                fun intAttr(name: String) = attr(name)?.toIntOrNull()
                fun easingAttr(): androidx.compose.animation.core.Easing? =
                    parser.getAttributeResourceValue(ns("interpolator").first, "interpolator", 0)
                        .takeIf { it != 0 }
                        ?.let { easingOf(runCatching { ctx.resources.getResourceEntryName(it) }.getOrNull()) }
                when (parser.name) {
                    "set" -> {
                        intAttr("duration")?.let { defDuration = it }
                        intAttr("startOffset")?.let { defStartOffset = it }
                        easingAttr()?.let { defEasing = it }
                    }
                    "translate" ->
                        tracks += AnimTrack(
                            durationMs = intAttr("duration") ?: defDuration,
                            startOffsetMs = intAttr("startOffset") ?: defStartOffset,
                            easing = easingAttr() ?: defEasing,
                            fromX = parseDim(attr("fromXDelta")),
                            toX = parseDim(attr("toXDelta")),
                            fromY = parseDim(attr("fromYDelta")),
                            toY = parseDim(attr("toYDelta")),
                        )
                    "alpha" ->
                        tracks += AnimTrack(
                            durationMs = intAttr("duration") ?: defDuration,
                            startOffsetMs = intAttr("startOffset") ?: defStartOffset,
                            easing = easingAttr() ?: defEasing,
                            fromAlpha = attr("fromAlpha")?.toFloatOrNull(),
                            toAlpha = attr("toAlpha")?.toFloatOrNull(),
                        )
                    "scale" ->
                        tracks += AnimTrack(
                            durationMs = intAttr("duration") ?: defDuration,
                            startOffsetMs = intAttr("startOffset") ?: defStartOffset,
                            easing = easingAttr() ?: defEasing,
                            fromScale = attr("fromXScale")?.toFloatOrNull(),
                            toScale = attr("toXScale")?.toFloatOrNull(),
                        )
                    "rotate" ->
                        tracks += AnimTrack(
                            durationMs = intAttr("duration") ?: defDuration,
                            startOffsetMs = intAttr("startOffset") ?: defStartOffset,
                            easing = easingAttr() ?: defEasing,
                            fromRotate = attr("fromDegrees")?.toFloatOrNull(),
                            toRotate = attr("toDegrees")?.toFloatOrNull(),
                        )
                }
            }
            event = parser.next()
        }
    }

    fun readController(parser: android.content.res.XmlResourceParser) {
        var event = parser.eventType
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "layoutAnimation") {
                parser.getAttributeValue(ns("delay").first, "delay")?.toFloatOrNull()?.let { delayFraction = it }
                parser.getAttributeValue(ns("animationOrder").first, "animationOrder")?.trim()?.lowercase()?.let { order = it }
                val cid = parser.getAttributeResourceValue(ns("animation").first, "animation", 0)
                if (cid != 0) ctx.resources.getAnimation(cid).use { readChild(it) }
            }
            event = parser.next()
        }
    }

    return try {
        ctx.resources.getAnimation(id).use { readController(it) }
        if (tracks.isEmpty()) tracks = mutableListOf(AnimTrack())
        LayoutAnim(tracks = tracks, delayFraction = delayFraction, order = order)
    } catch (e: Exception) {
        android.util.Log.w("Morpho", "Layout animation resource $id could not be read; the layout shows without it", e)
        null
    }
}

@Composable
internal fun rememberLayoutAnim(ref: String): LayoutAnim? {
    if (ref.isEmpty()) return null
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return androidx.compose.runtime.remember(ref) { loadLayoutAnim(ctx, ref) }
}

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
    val elapsed = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(anim) {
        elapsed.animateTo(
            anim.totalMs.toFloat(),
            androidx.compose.animation.core.tween(
                durationMillis = anim.totalMs,
                delayMillis = (rank * anim.delayFraction * anim.totalMs).toInt(),
                easing = androidx.compose.animation.core.LinearEasing,
            ),
        )
    }
    fun px(d: AnimDim, childPx: Float, parentPx: Float) = when {
        d.percentParent -> d.value * parentPx
        d.percent -> d.value * childPx
        else -> d.value
    }
    androidx.compose.foundation.layout.Box(
        modifier.graphicsLayer {
            val e = elapsed.value
            var alpha = 1f
            var scale = 1f
            var rotate = 0f
            // Later tracks win on a shared property, like later Transformations on a view.
            for (t in anim.tracks) {
                val p = ((e - t.startOffsetMs) / t.durationMs).coerceIn(0f, 1f)
                val eased = t.easing.transform(p)
                if (t.fromX != null || t.toX != null) {
                    val a = t.fromX?.let { px(it, size.width, parentSize.width.toFloat()) } ?: 0f
                    val b = t.toX?.let { px(it, size.width, parentSize.width.toFloat()) } ?: 0f
                    translationX = a + (b - a) * eased
                }
                if (t.fromY != null || t.toY != null) {
                    val a = t.fromY?.let { px(it, size.height, parentSize.height.toFloat()) } ?: 0f
                    val b = t.toY?.let { px(it, size.height, parentSize.height.toFloat()) } ?: 0f
                    translationY = a + (b - a) * eased
                }
                if (t.fromAlpha != null || t.toAlpha != null) alpha = (t.fromAlpha ?: 1f) + ((t.toAlpha ?: 1f) - (t.fromAlpha ?: 1f)) * eased
                if (t.fromScale != null || t.toScale != null) scale = (t.fromScale ?: 1f) + ((t.toScale ?: 1f) - (t.fromScale ?: 1f)) * eased
                if (t.fromRotate != null || t.toRotate != null) rotate = (t.fromRotate ?: 0f) + ((t.toRotate ?: 0f) - (t.fromRotate ?: 0f)) * eased
            }
            this.alpha = alpha
            scaleX = scale
            scaleY = scale
            rotationZ = rotate
        },
    ) {
        content()
    }
}
