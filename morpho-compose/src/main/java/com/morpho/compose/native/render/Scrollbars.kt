package com.morpho.compose.nativeui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * android:scrollbars for the scroll containers: a thumb that flashes when the scroller attaches and
 * after every scroll, then fades out after [NativeSpec.Scrollbars.fadeDelayMs] over
 * [NativeSpec.Scrollbars.fadeDurationMs], like View.awakenScrollBars. Overlay styles draw over the
 * content; the inset styles reserve edge space at the call site. Thumb geometry follows the platform
 * (proportional to viewport/content, position to scroll range) with a 24dp minimum.
 */
private val ThumbThickness = 3.dp
private val ThumbMargin = 1.dp
private val MinThumb = 24.dp
private val ThumbColor = Color(0x66000000)

/** `fastScrollEnabled`: Android's fast-scroll thumb, thicker and longer than a scrollbar thumb, at the same edge. */
private val FastThumbThickness = 8.dp
private val FastThumbMinLen = 48.dp

private fun DrawScope.drawThumb(vertical: Boolean, progress: Float, viewportFraction: Float, alpha: Float, fast: Boolean = false) {
    if (alpha <= 0f || viewportFraction >= 1f) return
    val track = if (vertical) size.height else size.width
    val extent = (if (fast) FastThumbThickness else ThumbThickness).toPx()
    val margin = ThumbMargin.toPx()
    val len = (track * viewportFraction).coerceIn((if (fast) FastThumbMinLen else MinThumb).toPx(), track)
    val along = (track - len) * progress.coerceIn(0f, 1f)
    val rtl = layoutDirection == LayoutDirection.Rtl
    val topLeft =
        if (vertical) Offset(if (rtl) margin else size.width - extent - margin, along)
        else Offset(along, size.height - extent - margin)
    val thumb = if (vertical) Size(extent, len) else Size(len, extent)
    drawRoundRect(ThumbColor, topLeft, thumb, CornerRadius(extent / 2), alpha = alpha)
}

/** Flashes 1f on attach and on every change of [tick], then fades to 0f the way the platform scrollbar does. */
@Composable
private fun rememberScrollbarAlpha(sb: NativeSpec.Scrollbars, tick: () -> Int): Animatable<Float, *> {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(sb) {
        snapshotFlow(tick).collectLatest {
            alpha.snapTo(1f)
            delay(sb.fadeDelayMs.toLong())
            alpha.animateTo(0f, tween(sb.fadeDurationMs))
        }
    }
    return alpha
}

internal fun Modifier.scrollbarV(state: ScrollState, sb: NativeSpec.Scrollbars): Modifier =
    if (!sb.verticalEnabled) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.value }
        drawWithContent {
            drawContent()
            val max = state.maxValue.toFloat()
            if (max > 0f && max < Int.MAX_VALUE.toFloat()) {
                val viewport = state.viewportSize.toFloat()
                drawThumb(true, state.value / max, viewport / (viewport + max), alpha.value)
            }
        }
    }

internal fun Modifier.scrollbarH(state: ScrollState, sb: NativeSpec.Scrollbars): Modifier =
    if (!sb.horizontalEnabled) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.value }
        drawWithContent {
            drawContent()
            val max = state.maxValue.toFloat()
            if (max > 0f && max < Int.MAX_VALUE.toFloat()) {
                val viewport = state.viewportSize.toFloat()
                drawThumb(false, state.value / max, viewport / (viewport + max), alpha.value)
            }
        }
    }

/** Lazy lists report an approximate thumb (item-granular), the same shape ListView's scrollbar has. */
internal fun Modifier.scrollbarVLazy(state: LazyListState, sb: NativeSpec.Scrollbars, fast: Boolean = false): Modifier =
    if (!sb.verticalEnabled && !fast) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.firstVisibleItemIndex * 1_000_000 + state.firstVisibleItemScrollOffset }
        drawWithContent {
            drawContent()
            val info = state.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total > visible.size && visible.isNotEmpty()) {
                val avgItem = visible.sumOf { it.size }.toFloat() / visible.size
                val inItem = if (avgItem > 0f) state.firstVisibleItemScrollOffset / avgItem else 0f
                val max = (total - visible.size).toFloat()
                drawThumb(true, (state.firstVisibleItemIndex + inItem) / max, visible.size.toFloat() / total, alpha.value, fast)
            }
        }
    }

internal fun Modifier.scrollbarHLazy(state: LazyListState, sb: NativeSpec.Scrollbars, fast: Boolean = false): Modifier =
    if (!sb.horizontalEnabled && !fast) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.firstVisibleItemIndex * 1_000_000 + state.firstVisibleItemScrollOffset }
        drawWithContent {
            drawContent()
            val info = state.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total > visible.size && visible.isNotEmpty()) {
                val avgItem = visible.sumOf { it.size }.toFloat() / visible.size
                val inItem = if (avgItem > 0f) state.firstVisibleItemScrollOffset / avgItem else 0f
                val max = (total - visible.size).toFloat()
                drawThumb(false, (state.firstVisibleItemIndex + inItem) / max, visible.size.toFloat() / total, alpha.value, fast)
            }
        }
    }

/** Grids scroll by lines of [spans] cells; the thumb is line-granular, matching GridView's approximate bar. */
internal fun Modifier.scrollbarVGrid(state: LazyGridState, spans: Int, sb: NativeSpec.Scrollbars, fast: Boolean = false): Modifier =
    if (!sb.verticalEnabled && !fast) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.firstVisibleItemIndex * 1_000_000 + state.firstVisibleItemScrollOffset }
        drawWithContent {
            drawContent()
            val info = state.layoutInfo
            val lines = (info.totalItemsCount + spans - 1) / spans
            val visible = info.visibleItemsInfo
            val visibleLines = (visible.size + spans - 1) / spans
            if (lines > visibleLines && visible.isNotEmpty()) {
                val avgLine = visible.sumOf { it.size.height }.toFloat() / visible.size
                val inLine = if (avgLine > 0f) state.firstVisibleItemScrollOffset / avgLine else 0f
                val max = (lines - visibleLines).toFloat()
                drawThumb(true, (state.firstVisibleItemIndex / spans + inLine) / max, visibleLines.toFloat() / lines, alpha.value, fast)
            }
        }
    }

internal fun Modifier.scrollbarHGrid(state: LazyGridState, spans: Int, sb: NativeSpec.Scrollbars, fast: Boolean = false): Modifier =
    if (!sb.horizontalEnabled && !fast) this
    else this.composed {
        val alpha = rememberScrollbarAlpha(sb) { state.firstVisibleItemIndex * 1_000_000 + state.firstVisibleItemScrollOffset }
        drawWithContent {
            drawContent()
            val info = state.layoutInfo
            val lines = (info.totalItemsCount + spans - 1) / spans
            val visible = info.visibleItemsInfo
            val visibleLines = (visible.size + spans - 1) / spans
            if (lines > visibleLines && visible.isNotEmpty()) {
                val avgLine = visible.sumOf { it.size.width }.toFloat() / visible.size
                val inLine = if (avgLine > 0f) state.firstVisibleItemScrollOffset / avgLine else 0f
                val max = (lines - visibleLines).toFloat()
                drawThumb(false, (state.firstVisibleItemIndex / spans + inLine) / max, visibleLines.toFloat() / lines, alpha.value, fast)
            }
        }
    }
