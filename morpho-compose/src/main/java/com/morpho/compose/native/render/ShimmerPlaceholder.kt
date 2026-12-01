package com.morpho.compose.nativeui
import android.annotation.SuppressLint

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * An opt-in loading placeholder: a base colour with a lighter band sweeping across it. Nothing draws it unless you call it, for
 * example as the `placeholder` of MorphoComposableLazy. The sweep is one animated float read only while drawing, so it does not
 * recompose its parent.
 */
// Public API: the default modifier carries the placeholder's shape (full width, 96dp tall), which is the point of the component.
@SuppressLint("ModifierParameter")
@Composable
public fun MorphoShimmerPlaceholder(
    modifier: Modifier = Modifier.fillMaxWidth().height(96.dp),
    baseColor: Color = Color(0xFFE0E0E0),
    highlightColor: Color = Color(0xFFF5F5F5),
    durationMillis: Int = 1200,
    width: Dp = 400.dp,
) {
    val transition = rememberInfiniteTransition(label = "morphoShimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "morphoShimmerShift",
    )
    // The animated value is read inside the draw block, so each frame redraws the box and does not recompose it.
    Box(
        modifier.drawBehind {
            val w = width.toPx()
            val s = shift
            drawRect(
                Brush.linearGradient(
                    colors = listOf(baseColor, highlightColor, baseColor),
                    start = Offset(s * 2f * w * 3f - w * 3f, 0f),
                    end = Offset(s * 2f * w * 3f, 0f),
                ),
            )
        },
    )
}
