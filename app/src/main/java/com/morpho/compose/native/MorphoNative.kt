package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
        is NativeSpec.Button -> Button(onClick = { spec.action?.let(onAction) }, modifier = m) { Text(spec.text) }
        is NativeSpec.Unsupported -> Unit
    }
}
