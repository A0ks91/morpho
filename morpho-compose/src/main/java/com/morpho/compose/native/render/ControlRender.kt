package com.morpho.compose.nativeui

import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag

@Composable
internal fun RenderChip(
    spec: NativeSpec.Chip,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    androidx.compose.material3.AssistChip(
        onClick = { spec.action?.let(onAction) },
        label = { Text(spec.text) },
        modifier = m,
    )
}

@Composable
internal fun RenderFab(
    spec: NativeSpec.Fab,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.text.isEmpty()) {
        androidx.compose.material3.FloatingActionButton(onClick = { spec.action?.let(onAction) }, modifier = m) {
            Text("+")
        }
    } else {
        androidx.compose.material3.ExtendedFloatingActionButton(
            onClick = { spec.action?.let(onAction) },
            modifier = m,
        ) { Text(spec.text) }
    }
}

@Composable
internal fun RenderRadioButton(
    spec: NativeSpec.RadioButton,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableStateOf(spec.checked) }
    RadioRow(spec.text, selected, spec.enabled, m) {
        selected = true
        spec.action?.let { a -> onAction("$a:true") }
    }
}

@Composable
private fun RadioRow(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    m: Modifier,
    onSelect: () -> Unit,
) {
    Row(m.selectable(selected = selected, enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onSelect), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(enabled = enabled, selected = selected, onClick = null)
        if (text.isNotEmpty()) Text(text)
    }
}

/** Exactly one option is selected at a time; the group owns the selection (state hoisted out of the options). */
@Composable
internal fun RenderRadioGroup(
    spec: NativeSpec.RadioGroup,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableStateOf(spec.checked) }
    val options: @Composable () -> Unit = {
        spec.options.forEachIndexed { i, option ->
            RadioRow(option.text, i == selected, option.enabled, Modifier) {
                selected = i
                spec.action?.let { a -> onAction("$a:$i") }
            }
        }
    }
    if (spec.vertical) androidx.compose.foundation.layout.Column(m) { options() } else Row(m) { options() }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun RenderChipGroup(
    spec: NativeSpec.ChipGroup,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var checked by remember(spec) { mutableStateOf(spec.checked) }
    WrappingRow(m, gap = 8.dp) {
        spec.labels.forEachIndexed { i, label ->
            val on = i in checked
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
            val scheme = androidx.compose.material3.MaterialTheme.colorScheme
            Box(
                Modifier
                    .clip(shape)
                    .background(if (on) scheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                    .border(1.dp, if (on) androidx.compose.ui.graphics.Color.Transparent else scheme.outline, shape)
                    .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Checkbox) {
                        val next = !on
                        checked = if (spec.singleSelection) setOf(i) else if (next) checked + i else checked - i
                        spec.action?.let { a -> onAction(if (spec.singleSelection) "$a:$i" else "$a:$i:$next") }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(label, color = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant)
            }
        }
    }
}

/** Lays children out left to right and wraps to a new line when the width runs out (stable APIs only). */
@Composable
private fun WrappingRow(
    modifier: Modifier,
    gap: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit,
) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val g = gap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val maxW = constraints.maxWidth
        val rows = mutableListOf<MutableList<androidx.compose.ui.layout.Placeable>>()
        var rowW = 0
        for (p in placeables) {
            val needed = if (rows.isEmpty() || rows.last().isEmpty()) p.width else rowW + g + p.width
            if (rows.isEmpty() || needed > maxW) {
                rows += mutableListOf(p)
                rowW = p.width
            } else {
                rows.last() += p
                rowW = needed
            }
        }
        val rowHeights = rows.map { r -> r.maxOfOrNull { it.height } ?: 0 }
        val width = (rows.maxOfOrNull { r -> r.sumOf { it.width } + g * (r.size - 1) } ?: 0).coerceIn(constraints.minWidth, maxOf(constraints.minWidth, maxW))
        val height = (rowHeights.sum() + g * maxOf(0, rows.size - 1)).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            var y = 0
            rows.forEachIndexed { ri, r ->
                var x = 0
                for (p in r) {
                    p.placeRelative(x, y + (rowHeights[ri] - p.height) / 2)
                    x += p.width + g
                }
                y += rowHeights[ri] + g
            }
        }
    }
}

@Composable
internal fun RenderButton(
    spec: NativeSpec.Button,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Button(
        onClick = { spec.action?.let(onAction) },
        enabled = spec.enabled,
        modifier = m,
        colors =
            if (spec.containerArgb != null || spec.textArgb != null) {
                val d = androidx.compose.material3.ButtonDefaults.buttonColors()
                androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = spec.containerArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: d.containerColor,
                    contentColor = spec.textArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: d.contentColor,
                )
            } else {
                androidx.compose.material3.ButtonDefaults.buttonColors()
            },
    ) { Text(spec.text) }
}

@Composable
internal fun RenderTextField(
    spec: NativeSpec.TextField,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var value by remember(spec) { mutableStateOf(spec.text) }
    var revealed by remember(spec) { mutableStateOf(false) }
    val hidden = spec.password && !revealed
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = {
            value = it
            spec.action?.let { a -> onAction("$a:$it") }
        },
        label = spec.hint?.let { hint -> { Text(hint) } },
        supportingText = (spec.error ?: spec.helper)?.let { msg -> { Text(msg) } },
        isError = spec.error != null,
        prefix = spec.prefix?.let { p -> { Text(p) } },
        suffix = spec.suffix?.let { x -> { Text(x) } },
        leadingIcon = if (spec.search) {
            { FieldIcon(FieldIconKind.Search, Modifier.testTag("search-icon")) }
        } else {
            null
        },
        trailingIcon = when {
            spec.search && value.isNotEmpty() -> {
                {
                    FieldIcon(
                        FieldIconKind.Clear,
                        Modifier.testTag("search-clear").clickable {
                            value = ""
                            spec.action?.let { a -> onAction("$a:") }
                        },
                    )
                }
            }
            spec.passwordToggle -> {
                {
                    FieldIcon(
                        if (revealed) FieldIconKind.EyeOff else FieldIconKind.Eye,
                        Modifier.testTag("password-toggle").clickable { revealed = !revealed },
                    )
                }
            }
            else -> null
        },
        enabled = spec.enabled,
        singleLine = spec.singleLine,
        maxLines = if (spec.maxLines > 0) spec.maxLines else if (spec.singleLine) 1 else Int.MAX_VALUE,
        visualTransformation =
            if (hidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = m,
    )
}

private enum class FieldIconKind { Search, Clear, Eye, EyeOff }

/** Small drawn icons (no icon library needed): magnifier, clear cross, eye and struck-through eye. */
@Composable
private fun FieldIcon(
    kind: FieldIconKind,
    modifier: Modifier,
) {
    val color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    androidx.compose.foundation.Canvas(modifier.size(24.dp)) {
        val w = size.width
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = w / 12f)
        when (kind) {
            FieldIconKind.Search -> {
                drawCircle(color, radius = w * 0.28f, center = androidx.compose.ui.geometry.Offset(w * 0.42f, w * 0.42f), style = stroke)
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.62f, w * 0.62f), androidx.compose.ui.geometry.Offset(w * 0.86f, w * 0.86f), strokeWidth = w / 12f)
            }
            FieldIconKind.Clear -> {
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.25f, w * 0.25f), androidx.compose.ui.geometry.Offset(w * 0.75f, w * 0.75f), strokeWidth = w / 12f)
                drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.75f, w * 0.25f), androidx.compose.ui.geometry.Offset(w * 0.25f, w * 0.75f), strokeWidth = w / 12f)
            }
            FieldIconKind.Eye, FieldIconKind.EyeOff -> {
                val c = androidx.compose.ui.geometry.Offset(w / 2f, w / 2f)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.08f, w / 2f)
                    quadraticTo(w / 2f, w * 0.1f, w * 0.92f, w / 2f)
                    quadraticTo(w / 2f, w * 0.9f, w * 0.08f, w / 2f)
                    close()
                }
                drawPath(path, color, style = stroke)
                drawCircle(color, radius = w * 0.13f, center = c)
                if (kind == FieldIconKind.EyeOff) {
                    drawLine(color, androidx.compose.ui.geometry.Offset(w * 0.15f, w * 0.85f), androidx.compose.ui.geometry.Offset(w * 0.85f, w * 0.15f), strokeWidth = w / 12f)
                }
            }
        }
    }
}

@Composable
internal fun RenderCheckBox(
    spec: NativeSpec.CheckBox,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        // The spec value is the initial state; the user owns it after the first toggle.
        var checked by remember(spec) { mutableStateOf(spec.checked) }
        androidx.compose.material3.Checkbox(
            enabled = spec.enabled,
            checked = checked,
            onCheckedChange = {
                checked = it
                spec.action?.let { a -> onAction("$a:$it") }
            },
        )
        if (spec.text.isNotEmpty()) Text(spec.text)
    }
}

@Composable
internal fun RenderSwitch(
    spec: NativeSpec.Switch,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        var checked by remember(spec) { mutableStateOf(spec.checked) }
        androidx.compose.material3.Switch(
            enabled = spec.enabled,
            checked = checked,
            onCheckedChange = {
                checked = it
                spec.action?.let { a -> onAction("$a:$it") }
            },
        )
        if (spec.text.isNotEmpty()) Text(spec.text)
    }
}

@Composable
internal fun RenderSlider(
    spec: NativeSpec.Slider,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    run {
        var value by remember(spec) { mutableStateOf(spec.value.coerceIn(spec.valueFrom, spec.valueTo)) }
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = {
                value = it
                spec.action?.let { a -> onAction("$a:$it") }
            },
            valueRange = spec.valueFrom..spec.valueTo,
            modifier = m,
        )
    }
}

@Composable
internal fun RenderDropdown(
    spec: NativeSpec.Dropdown,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableStateOf(spec.selected) }
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(m) {
        val active = spec.enabled && spec.entries.isNotEmpty()
        val line = androidx.compose.material3.MaterialTheme.colorScheme.outline
        val tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = if (active) 1f else 0.38f)
        // Classic Spinner look: the current value, a small drop arrow and an underline (no button chrome).
        Row(
            Modifier
                .clickable(enabled = active) { open = true }
                .drawBehind {
                    drawLine(line, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
                }.padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(spec.entries.getOrNull(selected) ?: spec.prompt.orEmpty(), color = tint, modifier = Modifier.padding(end = 8.dp))
            androidx.compose.foundation.Canvas(Modifier.size(10.dp, 6.dp).testTag("spinner-arrow")) {
                val arrow = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width, 0f)
                    lineTo(size.width / 2f, size.height)
                    close()
                }
                drawPath(arrow, tint)
            }
        }
        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            spec.entries.forEachIndexed { i, entry ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(entry) },
                    onClick = {
                        selected = i
                        open = false
                        spec.action?.let { a -> onAction("$a:$i") }
                    },
                )
            }
        }
    }
}

@Composable
internal fun RenderRating(
    spec: NativeSpec.Rating,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var value by remember(spec) { mutableStateOf(spec.rating) }
    // stepSize 0.5 (or finer) lets a tap on the left half of a star give a half star, like Android's RatingBar.
    val halves = spec.step > 0f && spec.step <= 0.5f
    fun pick(v: Float) {
        value = v
        spec.action?.let { a -> onAction("$a:$value") }
    }
    Row(m) {
        for (i in 1..spec.stars) {
            val fill = (value - (i - 1)).coerceIn(0f, 1f).let { if (halves) (Math.round(it * 2) / 2f) else if (it >= 0.75f) 1f else 0f }
            val star = Modifier.size(28.dp).testTag("star-$i")
            if (spec.readOnly) {
                RatingStar(fill, star)
            } else if (halves) {
                Box(star) {
                    RatingStar(fill, Modifier.fillMaxSize())
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight().testTag("star-$i-half").clickable { pick(i - 0.5f) })
                        Box(Modifier.weight(1f).fillMaxHeight().testTag("star-$i-full").clickable { pick(i.toFloat()) })
                    }
                }
            } else {
                RatingStar(fill, star.clickable { pick(i.toFloat()) })
            }
        }
    }
}

/** A vector star (drawn, not a text glyph): outline always, filled for [fill] of its width (0, 0.5 or 1). */
@Composable
private fun RatingStar(
    fill: Float,
    modifier: Modifier,
) {
    val color = androidx.compose.material3.MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(modifier) {
        val r = size.minDimension / 2f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val path = androidx.compose.ui.graphics.Path()
        for (k in 0 until 10) {
            val radius = if (k % 2 == 0) r else r * 0.45f
            val angle = Math.PI / 5 * k - Math.PI / 2
            val x = cx + (radius * Math.cos(angle)).toFloat()
            val y = cy + (radius * Math.sin(angle)).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f))
        if (fill > 0f) {
            clipRect(right = size.width * fill) { drawPath(path, color) }
        }
    }
}

@Composable
internal fun RenderTabs(
    spec: NativeSpec.Tabs,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableStateOf(spec.selected) }
    val tabs: @Composable () -> Unit = {
        spec.tabs.forEachIndexed { i, label ->
            androidx.compose.material3.Tab(
                selected = i == selected,
                onClick = {
                    selected = i
                    spec.action?.let { a -> onAction("$a:$i") }
                },
                text = { Text(label) },
            )
        }
    }
    if (spec.scrollable) {
        androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = selected, modifier = m, edgePadding = 16.dp, tabs = tabs)
    } else {
        androidx.compose.material3.PrimaryTabRow(selectedTabIndex = selected, modifier = m, tabs = tabs)
    }
}

@Composable
internal fun RenderDivider(
    spec: NativeSpec.Divider,
    m: Modifier,
) {
    androidx.compose.material3.HorizontalDivider(
        modifier = m,
        thickness = spec.thicknessDp.dp,
        color = spec.colorArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: androidx.compose.material3.DividerDefaults.color,
    )
}
