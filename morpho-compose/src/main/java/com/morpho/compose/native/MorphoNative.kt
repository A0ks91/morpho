package com.morpho.compose.nativeui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MoshiStreamingParser


/**
 * Draws a Morpho layout with real Compose elements instead of hosting Android
 * Views. Supports LinearLayout, FrameLayout, ConstraintLayout and CardView (as Box), ScrollView, TextView (bold, italic, maxLines), Button, EditText, CheckBox, RadioButton, Switch, SeekBar/Slider, ProgressBar, ImageView, Space and plain View, plus common width, height, weight, margin, background, alpha and visibility. Unknown types draw nothing. Use [MorphoComposable] for
 * full View coverage.
 *
 * @param onAction called with the action name of a Button's onClick binding.
 */
/** Items for list views, keyed by the list node's id. Provide it with CompositionLocalProvider around MorphoNative. */
public val LocalMorphoLists: androidx.compose.runtime.ProvidableCompositionLocal<Map<String, List<Map<String, Any?>>>> =
    androidx.compose.runtime.compositionLocalOf { emptyMap() }

internal fun weightOf(spec: NativeSpec): Float? = (spec as? NativeSpec.Styled)?.style?.weight?.takeIf { it > 0f }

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
        is NativeSpec.Column -> RenderColumn(spec, m, onAction)
        is NativeSpec.Row -> RenderRow(spec, m, onAction)
        is NativeSpec.Styled -> RenderStyled(spec, modifier, onAction)
        is NativeSpec.ConstraintBox -> RenderConstraintBox(spec, m, modifier, onAction)
        is NativeSpec.ItemList -> RenderItemList(spec, m, modifier, onAction)
        is NativeSpec.WebView -> RenderWebView(spec, m, modifier)
        is NativeSpec.Chip -> RenderChip(spec, m, modifier, onAction)
        is NativeSpec.Fab -> RenderFab(spec, m, modifier, onAction)
        is NativeSpec.HScroll -> RenderHScroll(spec, m, onAction)
        is NativeSpec.Progress -> RenderProgress(spec, m, modifier)
        is NativeSpec.AppBar -> RenderAppBar(spec, m, onAction)
        is NativeSpec.RadioButton -> RenderRadioButton(spec, m, onAction)
        is NativeSpec.Box -> RenderBox(spec, m, onAction)
        is NativeSpec.Scroll -> RenderScroll(spec, m, onAction)
        is NativeSpec.Text -> RenderText(spec, m, modifier)
        is NativeSpec.Button -> RenderButton(spec, m, modifier, onAction)
        is NativeSpec.TextField -> RenderTextField(spec, m, modifier, onAction)
        is NativeSpec.CheckBox -> RenderCheckBox(spec, m, onAction)
        is NativeSpec.Switch -> RenderSwitch(spec, m, onAction)
        is NativeSpec.Slider -> RenderSlider(spec, m, modifier, onAction)
        is NativeSpec.Spacer -> RenderSpacer(spec, modifier)
        is NativeSpec.Image -> RenderImage(spec, m, modifier)
        is NativeSpec.Unsupported -> Unit
    }
}
