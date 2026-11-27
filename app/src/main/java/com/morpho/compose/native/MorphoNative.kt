package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.ui.draw.alpha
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
 * Views. Supports LinearLayout, FrameLayout, ConstraintLayout and CardView (as Box), ScrollView, TextView (bold, italic, maxLines), Button, EditText, CheckBox, RadioButton, Switch, SeekBar/Slider, ProgressBar, ImageView, Space and plain View, plus common width, height, weight, margin, background, alpha and visibility. Unknown types draw nothing. Use [MorphoComposable] for
 * full View coverage.
 *
 * @param onAction called with the action name of a Button's onClick binding.
 */
private fun weightOf(spec: NativeSpec): Float? = (spec as? NativeSpec.Styled)?.style?.weight?.takeIf { it > 0f }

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
        is NativeSpec.Column -> Column(m) {
            spec.children.forEach { c -> MorphoNative(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
        }
        is NativeSpec.Row -> Row(m) {
            spec.children.forEach { c -> MorphoNative(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
        }
        is NativeSpec.Styled -> {
            val st = spec.style
            var sm = modifier
            if (st.marginDp > 0f) sm = sm.padding(st.marginDp.dp)
            if (st.fillWidth) sm = sm.fillMaxWidth() else if (st.widthDp > 0f) sm = sm.width(st.widthDp.dp)
            if (st.fillHeight) sm = sm.fillMaxHeight() else if (st.heightDp > 0f) sm = sm.height(st.heightDp.dp)
            if (st.backgroundArgb != null) sm = sm.background(Color(st.backgroundArgb))
            if (st.alpha != 1f || st.visibility == NativeSpec.Visibility.INVISIBLE) {
                sm = sm.alpha(if (st.visibility == NativeSpec.Visibility.INVISIBLE) 0f else st.alpha)
            }
            MorphoNative(spec.child, sm, onAction)
        }
        is NativeSpec.Progress ->
            if (spec.indeterminate) androidx.compose.material3.CircularProgressIndicator(modifier = m)
            else androidx.compose.material3.LinearProgressIndicator(progress = { spec.fraction }, modifier = m)
        is NativeSpec.RadioButton -> Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            var selected by remember(spec) { mutableStateOf(spec.checked) }
            androidx.compose.material3.RadioButton(
                selected = selected,
                onClick = { selected = true; spec.action?.let { a -> onAction("$a:true") } }
            )
            if (spec.text.isNotEmpty()) Text(spec.text)
        }
        is NativeSpec.Box -> Box(m) { spec.children.forEach { MorphoNative(it, Modifier, onAction) } }
        is NativeSpec.Scroll -> Box(m.verticalScroll(rememberScrollState())) { MorphoNative(spec.child, Modifier, onAction) }
        is NativeSpec.Text -> Text(
            text = spec.text,
            modifier = m,
            color = spec.colorArgb?.let { Color(it) } ?: Color.Unspecified,
            fontSize = spec.sizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontWeight = if (spec.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
            fontStyle = if (spec.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
            maxLines = if (spec.maxLines > 0) spec.maxLines else Int.MAX_VALUE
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
