package com.morpho.compose.nativeui
import androidx.compose.runtime.mutableFloatStateOf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** Drag distance, in pixels, that counts as a deliberate swipe on a sheet handle. */
private const val DRAG_THRESHOLD = 12f

@Composable
internal fun RenderSheet(
    spec: NativeSpec.Sheet,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var state by remember(spec) { mutableStateOf(spec.state) }
    fun set(next: String) {
        if (next == state) return
        state = next
        spec.action?.let { a -> onAction("$a:$next") }
    }
    val content: @Composable () -> Unit = {
        spec.children.forEach { c -> RenderSpec(c, Modifier, onAction) }
    }
    when {
        spec.modal && spec.edge == NativeSpec.SheetEdge.BOTTOM -> ModalBottom(state, spec.hideable ?: true, ::set, content)
        spec.modal -> ModalSide(state, ::set, content)
        spec.edge == NativeSpec.SheetEdge.BOTTOM -> StandardBottom(spec, state, ::set, modifier, content)
        else -> StandardSide(spec, state, ::set, modifier, content)
    }
}

/** The grab handle: dragging along [orientation] expands or collapses, a tap toggles. */
@Composable
private fun Handle(
    orientation: Orientation,
    enabled: Boolean,
    state: String,
    set: (String) -> Unit,
    modifier: Modifier = Modifier,
    canHide: Boolean = false,
    hideFriction: Float = 1f,
) {
    var total by remember { mutableFloatStateOf(0f) }
    // A hide-directed drag (positive delta) moves the sheet only by the friction fraction.
    val drag =
        rememberDraggableState { delta -> total += if (delta > 0f) delta * hideFriction else delta }
    Box(
        modifier
            .testTag("sheet-handle")
            .draggable(
                state = drag,
                orientation = orientation,
                enabled = enabled,
                onDragStarted = { total = 0f },
                onDragStopped = {
                    // Bottom sheet: up expands, down collapses. Side sheet (on the end edge): left expands, right collapses.
                    when {
                        total <= -DRAG_THRESHOLD -> set("expanded")
                        total >= DRAG_THRESHOLD -> set(if (state == "collapsed" && canHide) "hidden" else "collapsed")
                    }
                },
            ).clickable { set(if (state == "expanded") "collapsed" else "expanded") }
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        val bar = if (orientation == Orientation.Vertical) Modifier.size(32.dp, 4.dp) else Modifier.size(4.dp, 32.dp)
        Box(bar.clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.outline))
    }
}

@Composable
private fun StandardBottom(
    spec: NativeSpec.Sheet,
    state: String,
    set: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (state == "hidden") return
    androidx.compose.material3.Surface(modifier.testTag("sheet"), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tonalElevation = 1.dp) {
        Column {
            Handle(Orientation.Vertical, spec.draggable, state, set, Modifier.align(Alignment.CenterHorizontally), canHide = spec.hideable ?: false)
            if (state == "expanded") {
                Column(Modifier.fillMaxWidth()) { content() }
            } else {
                Column(Modifier.fillMaxWidth().height(spec.peekDp.dp).clipToBounds()) { content() }
            }
        }
    }
}

@Composable
private fun StandardSide(
    spec: NativeSpec.Sheet,
    state: String,
    set: (String) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (state == "hidden") return
    androidx.compose.material3.Surface(modifier.testTag("sheet"), shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp), tonalElevation = 1.dp) {
        Row {
            Handle(Orientation.Horizontal, spec.draggable, state, set, Modifier.align(Alignment.CenterVertically), canHide = true, hideFriction = spec.hideFriction)
            if (state == "expanded") {
                Column(Modifier.weight(1f, fill = false)) { content() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModalBottom(
    state: String,
    hideable: Boolean,
    set: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    if (state == "hidden") return
    // The Material modal sheet draws the scrim, handles drag-down and tap-outside, and reports a dismiss.
    // hideable=false refuses the Hidden state, matching BottomSheetDialog.setHideable(false).
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { set("hidden") },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target -> hideable || target != androidx.compose.material3.SheetValue.Hidden },
        ),
    ) {
        Column(Modifier.fillMaxWidth().testTag("sheet")) { content() }
    }
}

@Composable
private fun ModalSide(
    state: String,
    set: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    if (state == "hidden") return
    // A dialog gives the dimmed scrim and tap-outside dismissal; the panel sits on the end edge.
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { set("hidden") },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxSize().clickable { set("hidden") }, contentAlignment = Alignment.CenterEnd) {
            androidx.compose.material3.Surface(
                Modifier.fillMaxHeight().width(320.dp).testTag("sheet").clickable(enabled = false) {},
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
            ) {
                Column { content() }
            }
        }
    }
}
