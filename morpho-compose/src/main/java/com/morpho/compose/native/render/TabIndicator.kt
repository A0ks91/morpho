package com.morpho.compose.nativeui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TabPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * The tab indicator with Morpho's own animation: `tabIndicatorAnimationDuration` and
 * `tabIndicatorAnimationMode` have no setting on the Material3 rows, so when either is
 * set the row uses the positions-based slot and this drives both edges itself.
 * Elastic follows Material's ElasticIndicatorWidthInterpolator: the leading edge
 * decelerates in first, the trailing edge accelerates out late, so the bar stretches.
 */
@Composable
internal fun AnimatedTabIndicator(
    positions: List<TabPosition>,
    selected: Int,
    height: Dp,
    color: Color,
    durationMs: Int,
    mode: String,
    fullWidth: Boolean,
    gravity: String,
) {
    if (positions.isEmpty() || selected !in positions.indices) return
    val target = positions[selected]
    val targetLeft = if (fullWidth) target.left else target.left + (target.width - target.contentWidth) / 2
    val targetRight = targetLeft + (if (fullWidth) target.width else target.contentWidth)
    val left = remember { Animatable(targetLeft.value) }
    val right = remember { Animatable(targetRight.value) }
    LaunchedEffect(targetLeft.value, targetRight.value) {
        val movingRight = targetRight.value >= right.value
        // leading edge decelerates in, trailing edge accelerates out (leftEasing to rightEasing)
        val easing =
            when (mode) {
                "elastic" -> if (movingRight) EaseIn to EaseOut else EaseOut to EaseIn
                "linear" -> LinearEasing to LinearEasing
                else -> FastOutSlowInEasing to FastOutSlowInEasing
            }
        launch { left.animateTo(targetLeft.value, tween(durationMs, easing = easing.first)) }
        launch { right.animateTo(targetRight.value, tween(durationMs, easing = easing.second)) }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(if (gravity == "top") Alignment.TopStart else Alignment.BottomStart)
                .offset { IntOffset(left.value.dp.roundToPx(), 0) }
                .width((right.value - left.value).coerceAtLeast(0f).dp)
                .then(if (gravity == "stretch") Modifier.fillMaxHeight() else Modifier.height(height))
                .background(color),
        )
    }
}

/**
 * One tab drawn by hand for `tabUnboundedRipple`: Material3's Tab hardcodes
 * `ripple(bounded = true)` on its clickable, so the attr can only be honored
 * outside it. Colors, min height and padding match the Material3 Tab defaults.
 */
@Composable
internal fun MorphoTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    selectedContentColor: Color,
    unselectedContentColor: Color,
    rippleColor: Color?,
    content: @Composable () -> Unit,
) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(bounded = false, color = rippleColor ?: Color.Unspecified),
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (selected) selectedContentColor else unselectedContentColor,
        ) {
            content()
        }
    }
}
