package com.morpho.compose.nativeui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.morpho.core.parser.LayoutNode

/** Items for list views, keyed by the list node's id. Provide it with CompositionLocalProvider around MorphoNative. */
public val LocalMorphoLists: androidx.compose.runtime.ProvidableCompositionLocal<Map<String, List<Map<String, Any?>>>> =
    androidx.compose.runtime.compositionLocalOf { emptyMap() }

/**
 * Host bridge for a list's `choiceMode` checked state: after every change it gets the list id and the checked row
 * indices (the host-side equivalent of the platform AbsListView's getCheckedItemPositions, a pull API on the view).
 * Provide it with CompositionLocalProvider around MorphoNative.
 */
public val LocalMorphoChoiceChecks: androidx.compose.runtime.ProvidableCompositionLocal<((String, Set<Int>) -> Unit)?> =
    androidx.compose.runtime.staticCompositionLocalOf { null }

/**
 * Suggestion providers for AutoCompleteTextView and MultiAutoCompleteTextView nodes, keyed by the node's id. Each provider gets the
 * text being completed and returns the suggestions to show, so it can be a fixed list, a filter over state, or a lookup that reads a
 * live source (it runs in composition, so state it reads re-filters the popup). A node with no provider uses its `simpleItems` or
 * `entries` list. The completionThreshold still decides when the popup opens.
 */
public val LocalMorphoSuggestions: androidx.compose.runtime.ProvidableCompositionLocal<Map<String, (String) -> List<String>>> =
    androidx.compose.runtime.compositionLocalOf { emptyMap() }

/** View id to focus requester, so `nextFocus*` can point at another view. */
internal val LocalFocusIds: androidx.compose.runtime.ProvidableCompositionLocal<MutableMap<String, androidx.compose.ui.focus.FocusRequester>?> =
    androidx.compose.runtime.compositionLocalOf { null }

/** The shared-transition scope [MorphoNative] provides for `transitionName` shared elements; null outside MorphoNative. */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
internal val LocalMorphoSharedTransition: androidx.compose.runtime.ProvidableCompositionLocal<androidx.compose.animation.SharedTransitionScope?> =
    androidx.compose.runtime.compositionLocalOf { null }

internal fun weightOf(spec: NativeSpec): Float? = (spec as? NativeSpec.Styled)?.style?.weight?.takeIf { it > 0f }

/** Whether this container spec carries `android:animateLayoutChanges=true`. */
internal fun NativeSpec.animatesLayoutChanges(): Boolean =
    when (this) {
        is NativeSpec.Column -> animateLayoutChanges
        is NativeSpec.Row -> animateLayoutChanges
        is NativeSpec.Box -> animateLayoutChanges
        is NativeSpec.Flex -> animateLayoutChanges
        is NativeSpec.Grid -> animateLayoutChanges
        is NativeSpec.Table -> animateLayoutChanges
        is NativeSpec.Absolute -> animateLayoutChanges
        is NativeSpec.ConstraintBox -> animateLayoutChanges
        else -> false
    }

/**
 * Draws a Morpho layout with real Compose elements instead of hosting Android
 * Views. Supports LinearLayout, FrameLayout, ConstraintLayout and CardView (as Box), ScrollView, TextView (bold, italic, maxLines), Button, EditText, CheckBox, RadioButton, Switch, SeekBar/Slider, ProgressBar, ImageView, Space and plain View, plus common width, height, weight, margin, background, alpha and visibility. Unknown types draw nothing. Use [MorphoComposable] for
 * full View coverage.
 *
 * @param onAction called with the action name of a Button's onClick binding (state hoisting: the caller owns the handler).
 * @param lists list items keyed by list node id; defaults to [LocalMorphoLists]. Pass it to hoist the data explicitly.
 * @param layoutName the layout's update identity: when a view patch is registered under this name in
 * [com.morpho.core.inflate.ViewPatches] (by the hot-update client), its ops apply right after parsing.
 */
@Composable
public fun MorphoNative(
    json: String,
    modifier: Modifier = Modifier,
    lists: Map<String, List<Map<String, Any?>>> = LocalMorphoLists.current,
    onAction: (String) -> Unit = {},
    layoutName: String? = null,
) {
    val parser = LocalNativeLayoutParser.current
    val mapper = LocalNativeSpecMapper.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val generation = com.morpho.core.inflate.ViewPatches.generation
    val spec =
        remember(json, parser, mapper, ctx, layoutName, generation) {
            // expects {"root":{...}}; a registered view patch transforms the tree before mapping.
            mapper.map(NativeResources.resolve(ctx, com.morpho.core.inflate.ViewPatches.apply(layoutName, parser.parse(json))))
        }
    MorphoNative(spec, modifier, lists, onAction)
}

@Composable
public fun MorphoNative(
    node: LayoutNode,
    modifier: Modifier = Modifier,
    lists: Map<String, List<Map<String, Any?>>> = LocalMorphoLists.current,
    onAction: (String) -> Unit = {},
) {
    val mapper = LocalNativeSpecMapper.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val spec = remember(node, mapper, ctx) { mapper.map(NativeResources.resolve(ctx, node)) }
    MorphoNative(spec, modifier, lists, onAction)
}

@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
public fun MorphoNative(
    spec: NativeSpec,
    modifier: Modifier = Modifier,
    lists: Map<String, List<Map<String, Any?>>> = LocalMorphoLists.current,
    onAction: (String) -> Unit = {},
) {
    val focusIds = remember { mutableMapOf<String, androidx.compose.ui.focus.FocusRequester>() }
    // The shared-transition scope for `transitionName`: it stays across document swaps, so a name that exists in the
    // old and the new layout animates between its bounds instead of jumping.
    androidx.compose.animation.SharedTransitionLayout {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalMorphoLists provides lists,
            LocalFocusIds provides focusIds,
            LocalMorphoSharedTransition provides this,
        ) {
            RenderSpec(spec, modifier, onAction)
        }
    }
}

@Composable
internal fun RenderSpec(
    spec: NativeSpec,
    modifier: Modifier,
    onAction: (String) -> Unit,
) {
    val m = modifier.padding(spec.paddingDp.dp)
    // `android:animateLayoutChanges`: the container animates its own size when children change (Android's LayoutTransition.CHANGING).
    val am = if (spec.animatesLayoutChanges()) m.animateContentSize() else m
    when (spec) {
        is NativeSpec.Column -> RenderColumn(spec, am, onAction)
        is NativeSpec.Row -> RenderRow(spec, am, onAction)
        is NativeSpec.Flex -> RenderFlex(spec, am, onAction)
        is NativeSpec.Styled -> RenderStyled(spec, modifier, onAction)
        is NativeSpec.ConstraintBox -> RenderConstraintBox(spec, am, onAction)
        is NativeSpec.ItemList -> RenderItemList(spec, if (spec.clipToPadding) m else modifier, onAction)
        is NativeSpec.WebView -> RenderWebView(spec, m)
        is NativeSpec.Chip -> RenderChip(spec, m, onAction)
        is NativeSpec.Fab -> RenderFab(spec, m, onAction)
        is NativeSpec.HScroll -> RenderHScroll(spec, if (spec.clipToPadding) m else modifier, onAction)
        is NativeSpec.Pager -> RenderPager(spec, m, onAction)
        is NativeSpec.Progress -> RenderProgress(spec, m)
        is NativeSpec.AppBar -> RenderAppBar(spec, m, onAction)
        is NativeSpec.RadioButton -> RenderRadioButton(spec, m, onAction)
        is NativeSpec.Box -> RenderBox(spec, am, onAction)
        is NativeSpec.Refresh -> RenderRefresh(spec, m, onAction)
        is NativeSpec.Drawer -> RenderDrawer(spec, m, onAction)
        is NativeSpec.ToggleGroup -> RenderToggleGroup(spec, m, onAction)
        is NativeSpec.CollapsingToolbar -> RenderCollapsingToolbar(spec, m, onAction)
        is NativeSpec.Table -> RenderTable(spec, am, onAction)
        is NativeSpec.Grid -> RenderGrid(spec, am, onAction)
        is NativeSpec.Absolute -> RenderAbsolute(spec, am, onAction)
        is NativeSpec.Inflated -> RenderInflated(spec, m)
        is NativeSpec.Flipper -> RenderFlipper(spec, m, onAction)
        is NativeSpec.Scroll -> RenderScroll(spec, if (spec.clipToPadding) m else modifier, onAction)
        is NativeSpec.Text -> RenderText(spec, m)
        is NativeSpec.Button -> RenderButton(spec, m, onAction)
        is NativeSpec.TextField -> RenderTextField(spec, m, onAction)
        is NativeSpec.CheckBox -> RenderCheckBox(spec, m, onAction)
        is NativeSpec.Switch -> RenderSwitch(spec, m, onAction)
        is NativeSpec.RadioGroup -> RenderRadioGroup(spec, m, onAction)
        is NativeSpec.ChipGroup -> RenderChipGroup(spec, m, onAction)
        is NativeSpec.Tabs -> RenderTabs(spec, m, onAction)
        is NativeSpec.Divider -> RenderDivider(spec, m)
        is NativeSpec.Dropdown -> RenderDropdown(spec, m, onAction)
        is NativeSpec.Rating -> RenderRating(spec, m, onAction)
        is NativeSpec.Slider -> RenderSlider(spec, m, onAction)
        is NativeSpec.RangeSlider -> RenderRangeSlider(spec, m, onAction)
        is NativeSpec.Picker -> RenderPicker(spec, m, onAction)
        is NativeSpec.Sheet -> RenderSheet(spec, m, onAction)
        is NativeSpec.Media -> RenderMedia(spec, m)
        is NativeSpec.Snack -> RenderSnack(spec, m, onAction)
        is NativeSpec.Rail -> RenderRail(spec, m, onAction)
        is NativeSpec.Spacer -> RenderSpacer(spec, modifier)
        is NativeSpec.Image -> RenderImage(spec, m)
        is NativeSpec.Custom -> RenderCustom(spec, modifier, onAction)
        is NativeSpec.Unsupported -> Unit
    }
}

@Composable
private fun RenderCustom(
    spec: NativeSpec.Custom,
    modifier: Modifier,
    onAction: (String) -> Unit,
) {
    // Looked up at draw time, so an unloaded module's type draws nothing instead of a stale renderer.
    val renderer = ComposeTypes.get(spec.type) ?: return
    // One lambda per child, kept until the children or the handler change: a fresh list per recomposition rebuilt
    // the module's whole subtree.
    val act = androidx.compose.runtime.rememberUpdatedState(onAction)
    val kids = remember(spec.children) { spec.children.map { child -> @Composable { RenderSpec(child, Modifier, act.value) } } }
    renderer.Render(spec.attrs, modifier, kids, onAction)
}
