package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
internal fun RenderChip(
    spec: NativeSpec.Chip,
    m: Modifier,
    modifier: Modifier,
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
    modifier: Modifier,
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
    Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        var selected by remember(spec) { mutableStateOf(spec.checked) }
        androidx.compose.material3.RadioButton(
            selected = selected,
            onClick = {
                selected = true
                spec.action?.let { a -> onAction("$a:true") }
            },
        )
        if (spec.text.isNotEmpty()) Text(spec.text)
    }
}

@Composable
internal fun RenderButton(
    spec: NativeSpec.Button,
    m: Modifier,
    modifier: Modifier,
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
    modifier: Modifier,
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
    modifier: Modifier,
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
