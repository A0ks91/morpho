package com.morpho.compose.nativeui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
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
    androidx.compose.foundation.layout.FlowRow(m, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        spec.labels.forEachIndexed { i, label ->
            androidx.compose.material3.FilterChip(
                selected = i in checked,
                onClick = {
                    val on = i !in checked
                    checked = if (spec.singleSelection) setOf(i) else if (on) checked + i else checked - i
                    spec.action?.let { a -> onAction(if (spec.singleSelection) "$a:$i" else "$a:$i:$on") }
                },
                label = { Text(label) },
            )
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
    ) { Text(spec.text) }
}

@Composable
internal fun RenderTextField(
    spec: NativeSpec.TextField,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    var value by remember(spec) { mutableStateOf(spec.text) }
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
        enabled = spec.enabled,
        singleLine = spec.singleLine,
        maxLines = if (spec.maxLines > 0) spec.maxLines else if (spec.singleLine) 1 else Int.MAX_VALUE,
        visualTransformation =
            if (spec.password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = m,
    )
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
        androidx.compose.material3.OutlinedButton(onClick = { open = true }, enabled = spec.enabled && spec.entries.isNotEmpty()) {
            Text(spec.entries.getOrNull(selected) ?: spec.prompt.orEmpty())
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
    Row(m) {
        for (i in 1..spec.stars) {
            Text(
                text = if (value >= i - 0.25f) "\u2605" else "\u2606",
                modifier =
                    Modifier.testTag("star-$i").let { base ->
                        if (spec.readOnly) {
                            base
                        } else {
                            base.clickable {
                                value = i.toFloat()
                                spec.action?.let { a -> onAction("$a:$value") }
                            }
                        }
                    },
                fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp),
            )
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
    androidx.compose.material3.PrimaryTabRow(selectedTabIndex = selected, modifier = m) {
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
