package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MoshiStreamingParser

/**
 * Draws a Morpho layout with real Compose elements instead of hosting Android
 * Views. Supports a growing subset (LinearLayout, FrameLayout, ScrollView,
 * TextView, Button); unknown types draw nothing. Use [MorphoComposable] for
 * full View coverage.
 *
 * @param onAction called with the action name of a Button's onClick binding.
 */
@Composable
public fun MorphoNative(
    json: String,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit = {}
) {
    val spec = remember(json) { NativeMapper.map(MoshiStreamingParser().parse(json.byteInputStream()) /* expects {"root":{...}} */) }
    MorphoNative(spec, modifier, onAction)
}

@Composable
public fun MorphoNative(node: LayoutNode, modifier: Modifier = Modifier, onAction: (String) -> Unit = {}) {
    val spec = remember(node) { NativeMapper.map(node) }
    MorphoNative(spec, modifier, onAction)
}

@Composable
public fun MorphoNative(spec: NativeSpec, modifier: Modifier = Modifier, onAction: (String) -> Unit = {}) {
    val m = modifier.padding(spec.paddingDp.dp)
    when (spec) {
        is NativeSpec.Column -> Column(m) { spec.children.forEach { MorphoNative(it, Modifier, onAction) } }
        is NativeSpec.Row -> Row(m) { spec.children.forEach { MorphoNative(it, Modifier, onAction) } }
        is NativeSpec.Box -> Box(m) { spec.children.forEach { MorphoNative(it, Modifier, onAction) } }
        is NativeSpec.Scroll -> Box(m.verticalScroll(rememberScrollState())) { MorphoNative(spec.child, Modifier, onAction) }
        is NativeSpec.Text -> Text(
            text = spec.text,
            modifier = m,
            color = spec.colorArgb?.let { Color(it) } ?: Color.Unspecified,
            fontSize = spec.sizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified
        )
        is NativeSpec.Button -> Button(
            onClick = { spec.action?.let(onAction) },
            enabled = spec.enabled,
            modifier = m
        ) { Text(spec.text) }
        is NativeSpec.TextField -> {
            var value by remember(spec) { mutableStateOf(spec.text) }
            androidx.compose.material3.OutlinedTextField(
                value = value,
                onValueChange = { value = it; spec.action?.let { a -> onAction("$a:$it") } },
                label = if (spec.hint == null) null else ({ Text(spec.hint!!) }),
                modifier = m
            )
        }
        is NativeSpec.CheckBox -> Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            // The spec value is the initial state; the user owns it after the first toggle.
            var checked by remember(spec) { mutableStateOf(spec.checked) }
            androidx.compose.material3.Checkbox(
                checked = checked,
                onCheckedChange = { checked = it; spec.action?.let { a -> onAction("$a:$it") } }
            )
            if (spec.text.isNotEmpty()) Text(spec.text)
        }
        is NativeSpec.Switch -> Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            var checked by remember(spec) { mutableStateOf(spec.checked) }
            androidx.compose.material3.Switch(
                checked = checked,
                onCheckedChange = { checked = it; spec.action?.let { a -> onAction("$a:$it") } }
            )
            if (spec.text.isNotEmpty()) Text(spec.text)
        }
        is NativeSpec.Slider -> run {
            var value by remember(spec) { mutableStateOf(spec.value.coerceIn(spec.valueFrom, spec.valueTo)) }
            androidx.compose.material3.Slider(
                value = value,
                onValueChange = { value = it; spec.action?.let { a -> onAction("$a:$it") } },
                valueRange = spec.valueFrom..spec.valueTo,
                modifier = m
            )
        }
        is NativeSpec.Spacer -> androidx.compose.foundation.layout.Spacer(
            modifier.size(spec.widthDp.dp, spec.heightDp.dp)
        )
        is NativeSpec.Image -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            // getIdentifier is a Resources lookup; do it once per spec, not per recomposition.
            val resId = remember(spec.drawableName) {
                ctx.resources.getIdentifier(spec.drawableName, "drawable", ctx.packageName)
            }
            if (resId != 0) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(resId),
                    contentDescription = spec.contentDescription,
                    modifier = if (spec.widthDp > 0f || spec.heightDp > 0f) m.size(spec.widthDp.dp, spec.heightDp.dp) else m
                )
            }
        }
        is NativeSpec.Unsupported -> Unit
    }
}
