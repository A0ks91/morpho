package com.morpho.compose.nativeui
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import android.annotation.SuppressLint
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.core.net.toUri
import androidx.core.view.get

import androidx.compose.ui.graphics.isSpecified
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.NavigationBarItem
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

/** A chip inside a ChipGroup: its position, whether the group has it checked, and what a tap does. */
internal class ChipGroupState(val index: Int, val on: Boolean, val radio: Boolean, val onClick: () -> Unit)

@Composable
internal fun RenderChip(
    spec: NativeSpec.Chip,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
    group: ChipGroupState? = null,
) {
    val t = rememberTints(spec.tints)
    val border =
        t["stroke"]?.let { c -> androidx.compose.foundation.BorderStroke((spec.tints["strokeWidth"]?.toFloatOrNull() ?: 1f).dp, c) }
            ?: spec.tints["strokeWidth"]?.toFloatOrNull()?.let { w -> androidx.compose.foundation.BorderStroke(w.dp, androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant) }
    val size = (if (spec.chipIconSizeDp > 0f) spec.chipIconSizeDp else 18f)
    val closeSize = (if (spec.closeIconSizeDp > 0f) spec.closeIconSizeDp else 18f)
    val trailing: (@Composable () -> Unit)? =
        if (spec.closeIcon.isEmpty()) {
            null
        } else {
            {
                RenderImage(
                    NativeSpec.Image(drawableName = spec.closeIcon, widthDp = closeSize, heightDp = closeSize, tintArgb = NativeMapper.color(spec.tints["closeIcon"]), tintRef = NativeMapper.ref(spec.tints["closeIcon"]), tintMode = spec.tintModes["closeIcon"]),
                    Modifier.clickable { spec.closeAction?.let(onAction) }.testTag("chip-close").padding(start = (spec.iconPaddingDp["closeStart"] ?: 0f).dp, end = (spec.iconPaddingDp["closeEnd"] ?: 0f).dp),
                )
            }
        }
    @Composable
    fun leading(name: String, tintKey: String) {
        if (name.isNotEmpty()) {
            val checked = tintKey == "checkedIcon"
            val sz = if (checked && spec.checkedIconSizeDp > 0f) spec.checkedIconSizeDp else size
            val pad = if (checked) (spec.iconPaddingDp["checkedMargin"] ?: 0f) else 0f
            RenderImage(
                NativeSpec.Image(drawableName = name, widthDp = sz, heightDp = sz, tintArgb = NativeMapper.color(spec.tints[tintKey]), tintRef = NativeMapper.ref(spec.tints[tintKey]), tintMode = spec.tintModes[tintKey]),
                Modifier.testTag(if (checked) "chip-checked-icon" else "chip-icon").padding(start = ((spec.iconPaddingDp["iconStart"] ?: 0f) + pad).dp, end = ((spec.iconPaddingDp["iconEnd"] ?: 0f) + pad).dp),
            )
        }
    }
    val chipShape: androidx.compose.ui.graphics.Shape? = if (spec.cornerDp >= 0f) androidx.compose.foundation.shape.RoundedCornerShape(spec.cornerDp.dp) else null
    val sized = if (spec.minHeightDp >= 0f) modifier.heightIn(min = spec.minHeightDp.dp) else modifier
    val labelBox: @Composable () -> Unit = {
        Box(Modifier.padding(start = ((if (spec.startPaddingDp > 0f) spec.startPaddingDp else 0f) + spec.textStartPaddingDp).dp, end = ((if (spec.endPaddingDp > 0f) spec.endPaddingDp else 0f) + spec.textEndPaddingDp).dp)) { Text(spec.text) }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        *(if (spec.touchTargetDp >= 0f) arrayOf(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides spec.touchTargetDp.dp) else emptyArray()),
    ) {
    if (spec.checkable || group != null) {
        var own by remember(spec) { mutableStateOf(spec.checked) }
        val on = group?.on ?: own
        val scheme = androidx.compose.material3.MaterialTheme.colorScheme
        androidx.compose.material3.FilterChip(
            leadingIcon =
                if (spec.chipIcon.isEmpty() && spec.checkedIcon.isEmpty() && group == null) {
                    null
                } else if (spec.chipIcon.isEmpty() && spec.checkedIcon.isEmpty()) {
                    if (on) {
                        { androidx.compose.foundation.Canvas(Modifier.size(18.dp).testTag("chip-check-${group!!.index}")) { drawIconPath(IconPaths.CHECK, scheme.onSecondaryContainer) } }
                    } else {
                        null
                    }
                } else {
                    { if (on && spec.checkedIcon.isNotEmpty()) leading(spec.checkedIcon, "checkedIcon") else leading(spec.chipIcon, "icon") }
                },
            trailingIcon = trailing,
            selected = on,
            onClick = {
                if (group != null) {
                    group.onClick()
                } else {
                    own = !own
                    spec.action?.let { a -> onAction("$a:$own") }
                }
            },
            label = labelBox,
            modifier = if (group?.radio == true) sized.then(Modifier.semantics { role = androidx.compose.ui.semantics.Role.RadioButton }) else sized,
            shape = chipShape ?: androidx.compose.material3.FilterChipDefaults.shape,
            colors =
                androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    containerColor = t["container"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    selectedContainerColor = t["container"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    labelColor = t["text"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    selectedLabelColor = t["text"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                ),
            border = border ?: androidx.compose.material3.FilterChipDefaults.filterChipBorder(true, on),
        )
    } else {
        androidx.compose.material3.AssistChip(
            leadingIcon = if (spec.chipIcon.isEmpty()) null else ({ leading(spec.chipIcon, "icon") }),
            trailingIcon = trailing,
            onClick = { spec.action?.let(onAction) },
            label = labelBox,
            modifier = sized,
            shape = chipShape ?: androidx.compose.material3.AssistChipDefaults.shape,
            colors =
                androidx.compose.material3.AssistChipDefaults.assistChipColors(
                    containerColor = t["container"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    labelColor = t["text"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                ),
            border = border ?: androidx.compose.material3.AssistChipDefaults.assistChipBorder(true),
        )
    }
    }
}

@Composable
internal fun RenderFab(
    spec: NativeSpec.Fab,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val iconRes =
        remember(spec.iconName) {
            if (spec.iconName.isEmpty()) {
                0
            } else {
                val ref = if (spec.iconName.startsWith("@")) spec.iconName else "@drawable/${spec.iconName}"
                com.morpho.core.render.MorphoResources
                    .idOf(ctx, ref, "drawable")
                    .takeIf { it != 0 } ?: com.morpho.core.render.MorphoResources.idOf(ctx, ref, "mipmap")
            }
        }
    val icon: @Composable () -> Unit = {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res
                .painterResource(iconRes),
            contentDescription = null,
        )
    }
    // ensureMinTouchTargetSize=false: Material skips the 48dp touch target (a mini FAB then keeps its own 40dp size).
    androidx.compose.runtime.CompositionLocalProvider(
        *(if (spec.ensureMinTouchTarget) emptyArray() else arrayOf(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 0.dp)),
    ) {
    if (spec.text.isEmpty()) {
        val body: @Composable () -> Unit = { if (iconRes != 0) icon() else Text("+") }
        val click = { spec.action?.let(onAction); Unit }
        val bordered =
            if (spec.borderWidthDp > 0f) {
                modifier.border(
                    spec.borderWidthDp.dp,
                    androidx.compose.material3.MaterialTheme.colorScheme.outline,
                    androidx.compose.material3.FloatingActionButtonDefaults.shape,
                )
            } else {
                modifier
            }
        if (spec.customSizeDp > 0f) {
            androidx.compose.material3.FloatingActionButton(onClick = click, modifier = bordered.size(spec.customSizeDp.dp), content = body)
        } else if (spec.sizeKind == "mini") {
            androidx.compose.material3.SmallFloatingActionButton(onClick = click, modifier = bordered, content = body)
        } else if (spec.sizeKind == "large") {
            androidx.compose.material3.LargeFloatingActionButton(onClick = click, modifier = bordered, content = body)
        } else {
            androidx.compose.material3.FloatingActionButton(onClick = click, modifier = bordered, content = body)
        }
    } else {
        androidx.compose.material3.ExtendedFloatingActionButton(
            onClick = { spec.action?.let(onAction) },
            modifier =
                if (spec.borderWidthDp > 0f) {
                    modifier.border(
                        spec.borderWidthDp.dp,
                        androidx.compose.material3.MaterialTheme.colorScheme.outline,
                        androidx.compose.material3.FloatingActionButtonDefaults.shape,
                    )
                } else {
                    modifier
                },
            icon = if (iconRes != 0) icon else ({}),
            text = { Text(spec.text) },
        )
    }
    }
}

@Composable
internal fun RenderRadioButton(
    spec: NativeSpec.RadioButton,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableStateOf(spec.checked) }
    RadioRow(spec.text, selected, spec.enabled, modifier, spec.useMaterialThemeColors, spec.tints) {
        selected = true
        spec.action?.let { a -> onAction("$a:true") }
    }
}

@Composable
private fun RadioRow(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    themeColors: Boolean = false,
    tints: Map<String, String> = emptyMap(),
    onSelect: () -> Unit,
) {
    Row(modifier.selectable(selected = selected, enabled = enabled, role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onSelect), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.RadioButton(
            enabled = enabled,
            selected = selected,
            onClick = null,
            colors =
                if (themeColors) {
                    // MaterialRadioButton useMaterialThemeColors: the Material theme tint list (checked = colorControlActivated,
                    // unchecked = colorOnSurface at ALPHA_MEDIUM over the surface, disabled = ALPHA_DISABLED), resolved from the
                    // app's own theme; the compose scheme is the fallback.
                    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
                    val theme = rememberTints(tints)
                    val surface = theme["themeSurface"] ?: scheme.surface
                    val onSurface = theme["themeOnSurface"] ?: scheme.onSurface
                    val disabled = ColorRefs.composite(surface, onSurface.copy(alpha = 0.38f), "src_over")
                    androidx.compose.material3.RadioButtonDefaults.colors(
                        selectedColor = theme["themeChecked"] ?: scheme.primary,
                        unselectedColor = ColorRefs.composite(surface, onSurface.copy(alpha = 0.54f), "src_over"),
                        disabledSelectedColor = disabled,
                        disabledUnselectedColor = disabled,
                    )
                } else {
                    androidx.compose.material3.RadioButtonDefaults.colors()
                },
        )
        if (text.isNotEmpty()) Text(text)
    }
}

/** Exactly one option is selected at a time; the group owns the selection (state hoisted out of the options). */
@Composable
internal fun RenderRadioGroup(
    spec: NativeSpec.RadioGroup,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableIntStateOf(spec.checked) }
    val options: @Composable () -> Unit = {
        spec.options.forEachIndexed { i, option ->
            RadioRow(option.text, i == selected, option.enabled, Modifier, option.useMaterialThemeColors, option.tints) {
                selected = i
                spec.action?.let { a -> onAction("$a:$i") }
            }
        }
    }
    if (spec.vertical) androidx.compose.foundation.layout.Column(modifier) { options() } else Row(modifier) { options() }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun RenderChipGroup(
    spec: NativeSpec.ChipGroup,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var checked by remember(spec) { mutableStateOf(spec.checked) }
    val gx = (if (spec.spacingXDp >= 0f) spec.spacingXDp else 8f).dp
    val gyy = (if (spec.spacingYDp >= 0f) spec.spacingYDp else 8f).dp
    val chipsContent: @Composable () -> Unit = {
        spec.chips.forEachIndexed { i, chip ->
            val on = i in checked
            RenderChip(
                chip.copy(checkable = true),
                Modifier,
                onAction,
                ChipGroupState(i, on, spec.singleSelection) {
                    val next = !on
                    if (!next && spec.selectionRequired && checked.size <= 1) return@ChipGroupState
                    checked = if (spec.singleSelection) (if (next) setOf(i) else emptySet()) else if (next) checked + i else checked - i
                    spec.action?.let { a -> onAction(if (spec.singleSelection) "$a:${if (next) i else -1}" else "$a:$i:$next") }
                },
            )
        }
    }
    if (spec.singleLine) {
        Row(modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(gx)) { chipsContent() }
    } else {
        WrappingRow(modifier, gap = gx, gapY = gyy) { chipsContent() }
    }
}

/** Lays children out left to right and wraps to a new line when the width runs out (stable APIs only). */
@Composable
private fun WrappingRow(
    modifier: Modifier,
    gap: androidx.compose.ui.unit.Dp,
    gapY: androidx.compose.ui.unit.Dp = gap,
    content: @Composable () -> Unit,
) {
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val g = gap.roundToPx()
        val gy = gapY.roundToPx()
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
        val height = (rowHeights.sum() + gy * maxOf(0, rows.size - 1)).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            var y = 0
            rows.forEachIndexed { ri, r ->
                var x = 0
                for (p in r) {
                    p.placeRelative(x, y + (rowHeights[ri] - p.height) / 2)
                    x += p.width + g
                }
                y += rowHeights[ri] + gy
            }
        }
    }
}

@Composable
internal fun RenderButton(
    spec: NativeSpec.Button,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val hasInset = spec.insetLeftDp >= 0f || spec.insetTopDp >= 0f || spec.insetRightDp >= 0f || spec.insetBottomDp >= 0f
    if (hasInset) {
        // Like an Android MaterialButton, the insets shrink what is drawn, not the view: the whole box, inset ring included, takes the tap.
        // detectTapGestures (not clickable) so the ring adds no second semantics node: the Button inside stays the only accessibility target.
        Box(
            modifier.pointerInput(spec.enabled, spec.action) {
                if (spec.enabled) detectTapGestures { spec.action?.let(onAction) }
            },
        ) { RenderButtonCore(spec, Modifier, true, onAction) }
    } else {
        RenderButtonCore(spec, modifier, false, onAction)
    }
}

@Composable
private fun RenderButtonCore(
    spec: NativeSpec.Button,
    modifier: Modifier,
    hasInset: Boolean,
    onAction: (String) -> Unit,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val container = remember(spec.containerArgb, spec.containerRef, config) { spec.containerArgb ?: spec.containerRef?.let { ColorRefs.resolve(ctx, it) } }
    val content = remember(spec.textArgb, spec.textRef, config) { spec.textArgb ?: spec.textRef?.let { ColorRefs.resolve(ctx, it) } }
    Button(
        onClick = { spec.action?.let(onAction) },
        enabled = spec.enabled,
        modifier = if (hasInset) Modifier.padding(start = maxOf(spec.insetLeftDp, 0f).dp, top = maxOf(spec.insetTopDp, 0f).dp, end = maxOf(spec.insetRightDp, 0f).dp, bottom = maxOf(spec.insetBottomDp, 0f).dp) else modifier,
        colors =
            if (container != null || content != null) {
                val d = androidx.compose.material3.ButtonDefaults.buttonColors()
                androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = container?.let { androidx.compose.ui.graphics.Color(it) } ?: d.containerColor,
                    contentColor = content?.let { androidx.compose.ui.graphics.Color(it) } ?: d.contentColor,
                )
            } else {
                androidx.compose.material3.ButtonDefaults.buttonColors()
            },
    ) {
        // opticalCenterEnabled: the toggle group computed this shift from the button's corner asymmetry
        // (vendor OPTICAL_CENTER_RATIO); it moves the content, not the button.
        val shift = spec.opticalCenterShiftDp
        if (shift != 0f) {
            Box(Modifier.offset(x = shift.dp)) { ButtonContent(spec) }
        } else {
            ButtonContent(spec)
        }
    }
}

@Composable
private fun ButtonContent(spec: NativeSpec.Button) {
    if (spec.secondaryIcon.isNotEmpty()) {
        ButtonContentWithSecondary(spec)
        return
    }
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        if (spec.icon.isEmpty()) {
            Text(spec.text)
        } else {
            val size = if (spec.iconSizeDp > 0f) spec.iconSizeDp else 18f
            val gap = (if (spec.iconPaddingDp > 0f) spec.iconPaddingDp else 8f).dp
            val tint = spec.iconTint
            val iconSpec = NativeSpec.Image(drawableName = spec.icon, widthDp = size, heightDp = size, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = spec.iconTintMode.ifEmpty { null })
            when (spec.iconGravity.lowercase()) {
                "end", "textend" -> {
                    Text(spec.text)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(gap))
                    RenderImage(iconSpec, Modifier)
                }
                "top", "texttop" ->
                    androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        RenderImage(iconSpec, Modifier)
                        androidx.compose.foundation.layout.Spacer(Modifier.height(gap))
                        Text(spec.text)
                    }
                else -> {
                    RenderImage(iconSpec, Modifier)
                    androidx.compose.foundation.layout.Spacer(Modifier.width(gap))
                    Text(spec.text)
                }
            }
        }
    }
}

/**
 * Material 1.14 secondaryIcon: the button holds two icons. Each icon sits by its own gravity (start side, end side or above the text);
 * the primary icon keeps iconGravity (default start), the secondary one secondaryIconGravity (default end), both sized by iconSize
 * (18dp when unset here) with iconPadding as the gap to the text.
 */
@Composable
private fun ButtonContentWithSecondary(spec: NativeSpec.Button) {
    val size = if (spec.iconSizeDp > 0f) spec.iconSizeDp else 18f
    val gap = (if (spec.iconPaddingDp > 0f) spec.iconPaddingDp else 8f).dp
    fun img(name: String, tint: String?, mode: String) = NativeSpec.Image(drawableName = name, widthDp = size, heightDp = size, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = mode.ifEmpty { null })
    fun side(g: String) = when (g.lowercase()) { "end", "textend" -> 1; "top", "texttop" -> 2; else -> 0 }
    val icons = buildList {
        if (spec.icon.isNotEmpty()) add(side(spec.iconGravity) to img(spec.icon, spec.iconTint, spec.iconTintMode))
        add(side(spec.secondaryIconGravity) to img(spec.secondaryIcon, spec.secondaryIconTint, spec.secondaryIconTintMode))
    }
    val top = icons.filter { it.first == 2 }
    val inner: @Composable () -> Unit = {
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            icons.filter { it.first == 0 }.forEach { (_, i) -> RenderImage(i, Modifier); androidx.compose.foundation.layout.Spacer(Modifier.width(gap)) }
            Text(spec.text)
            icons.filter { it.first == 1 }.forEach { (_, i) -> androidx.compose.foundation.layout.Spacer(Modifier.width(gap)); RenderImage(i, Modifier) }
        }
    }
    if (top.isEmpty()) {
        inner()
    } else {
        androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            top.forEach { (_, i) -> RenderImage(i, Modifier); androidx.compose.foundation.layout.Spacer(Modifier.height(gap)) }
            inner()
        }
    }
}

@Composable
internal fun RenderTextField(
    spec: NativeSpec.TextField,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val provider = if (spec.autoComplete && spec.suggestionsId.isNotEmpty()) LocalMorphoSuggestions.current[spec.suggestionsId] else null
    if (spec.suggestions.isEmpty() && provider == null) {
        RenderTextFieldBody(spec, modifier, onAction, null)
        return
    }
    // AutoCompleteTextView: a plain field plus a popup of the suggestions that start the typed word, shown once
    // completionThreshold characters are typed. Android's default filter matches the start of the text or of any word.
    val state = remember(spec) { mutableStateOf(spec.text) }
    var picked by remember(spec) { mutableStateOf<String?>(null) }
    val popupTints = rememberTints(spec.tints)
    val typed = state.value
    val token = if (spec.multiToken) typed.substringAfterLast(',').trimStart() else typed
    val matches =
        if (token.length < spec.completionThreshold) {
            emptyList()
        } else {
            val q = token.lowercase()
            if (provider != null) provider(token) else spec.suggestions.filter { item -> item.lowercase().let { it.startsWith(q) || it.split(' ').any { w -> w.startsWith(q) } } }
        }
    androidx.compose.foundation.layout.Box(modifier) {
        RenderTextFieldBody(spec, Modifier, onAction, state)
        androidx.compose.material3.DropdownMenu(
            expanded = matches.isNotEmpty() && picked != typed,
            onDismissRequest = { picked = typed },
            properties = androidx.compose.ui.window.PopupProperties(focusable = false),
            offset = PopupMath.dropdownOffset(spec.dropDownHorizontalOffsetDp, spec.dropDownVerticalOffsetDp),
            modifier = Modifier.testTag("autocomplete-popup"),
        ) {
            matches.forEachIndexed { i, item ->
                // MaterialAutoCompleteTextView simpleItemSelectedColor: the item matching the current text is the selected one.
                val selectedColor = if (item == token.trim()) popupTints["simpleItemSelected"] else null
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(item) },
                    modifier = Modifier.testTag("autocomplete-item-$i").semantics { selected = item == token.trim() }.let { m -> if (selectedColor != null) m.background(selectedColor) else m },
                    onClick = {
                        val next = if (spec.multiToken) typed.substringBeforeLast(',', "").let { head -> (if (head.isEmpty() && !typed.contains(',')) "" else "$head, ") + item + ", " } else item
                        state.value = next
                        picked = next
                        spec.action?.let { a -> onAction("$a:$next") }
                    },
                )
            }
            // AutoCompleteTextView's completionHint sits at the bottom of the popup and is not clickable.
            if (spec.completionHint.isNotEmpty()) {
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(spec.completionHint, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant) },
                    enabled = false,
                    modifier = Modifier.testTag("autocomplete-completion-hint"),
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun RenderTextFieldBody(
    spec: NativeSpec.TextField,
    modifier: Modifier,
    onAction: (String) -> Unit,
    external: androidx.compose.runtime.MutableState<String>?,
) {
    val ownState = remember(spec) { mutableStateOf(spec.text) }
    val valueState: androidx.compose.runtime.MutableState<String> = external ?: ownState
    var value by valueState
    var revealed by remember(spec) { mutableStateOf(false) }
    // SearchView iconified: only the search icon shows until it is tapped, then the field opens (and stays open).
    var expandedSearch by remember(spec) { mutableStateOf(!(spec.search && spec.iconified == true)) }
    if (!expandedSearch && valueState.value.isEmpty()) {
        FieldIcon(FieldIconKind.Search, modifier.testTag("search-icon").clickable { expandedSearch = true })
        return
    }
    val hidden = spec.password && !revealed
    // SearchView's autoShowKeyboard: the field takes focus when it first shows, so the keyboard opens.
    // The keyboard showing itself is device-side, untestable here.
    val autoFocus = spec.search && spec.autoShowKeyboard && spec.enabled && !spec.readOnly
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) { searchFocus.requestFocus() }
    // SearchView useWindowInsetsController: Material shows the keyboard through the window insets controller by
    // default and through InputMethodManager when the flag is false (Material 1.13.0, ViewUtils.showKeyboard 71-80).
    // Compose's focus request above is the insets path, so only the false case needs a call of its own.
    if (autoFocus) {
        val hostView = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.LaunchedEffect(hostView) {
            SearchKeyboard.show(
                spec.useWindowInsetsController,
                throughInsetsController = {},
                throughInputMethodManager = {
                    hostView.post {
                        hostView.context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                            ?.showSoftInput(hostView, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                    }
                },
            )
        }
    }
    val fieldModifier = if (autoFocus) modifier.focusRequester(searchFocus) else modifier
    val t = rememberTints(spec.tints)
    val iconTint = spec.tints["icon"]
    @Composable
    fun fieldIcon(name: String, side: String = "") {
        val minDp = spec.iconMinSizeDp[side] ?: 0f
        // Checkable icon (CheckableImageButton): a tap toggles its checked state, exposed to screen readers as a checkbox.
        var iconChecked by remember { mutableStateOf(false) }
        val checkable = side in spec.iconCheckable
        val toggle =
            if (checkable) {
                Modifier.toggleable(value = iconChecked, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = { iconChecked = it })
            } else {
                Modifier
            }
        Box(toggle.defaultMinSize(minDp.dp, minDp.dp).testTag("field-icon-$side"), contentAlignment = androidx.compose.ui.Alignment.Center) {
            RenderImage(NativeSpec.Image(drawableName = name, contentDescription = spec.iconDescriptions[side], widthDp = 24f, heightDp = 24f, tintArgb = NativeMapper.color(iconTint), tintRef = NativeMapper.ref(iconTint), tintMode = spec.tintModes["icon"], scaleType = spec.iconScaleTypes[side].orEmpty()), Modifier)
        }
    }
    val supporting: (@Composable () -> Unit)? =
        if ((spec.error ?: spec.helper) == null && spec.counterMax <= 0) {
            null
        } else {
            {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
                    val msg = spec.error ?: spec.helper
                    val msgColor = if (spec.error != null) t["errorText"] else t["helperText"]
                    if (msg != null) AppearText(msg, spec.appearances[if (spec.error != null) "error" else "helper"], Modifier.weight(1f).let { if (spec.error != null && spec.errorLabel.isNotEmpty()) it.semantics { contentDescription = spec.errorLabel } else it }, msgColor ?: androidx.compose.ui.graphics.Color.Unspecified)
                    if (spec.counterMax > 0) {
                        if (msg == null) androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                        // Past the max the counter switches to the overflow colour/appearance (Material's default is the error colour).
                        val over = value.length > spec.counterMax
                        val counterColor = if (over) t["counterOverflow"] ?: androidx.compose.material3.MaterialTheme.colorScheme.error else t["counter"]
                        AppearText("${value.length} / ${spec.counterMax}", spec.appearances[if (over) "counterOverflow" else "counter"] ?: spec.appearances["counter"], color = counterColor ?: androidx.compose.ui.graphics.Color.Unspecified)
                    }
                }
            }
        }
    val leading: (@Composable () -> Unit)? =
        if (spec.search) {
            { FieldIcon(FieldIconKind.Search, Modifier.testTag("search-icon")) }
        } else if (spec.startIcon.isNotEmpty()) {
            { fieldIcon(spec.startIcon, "start") }
        } else {
            null
        }
    val trailing: (@Composable () -> Unit)? =
        when {
            spec.error != null && spec.errorIcon.isNotEmpty() -> {
                {
                    val et = spec.tints["errorIcon"]
                    RenderImage(
                        NativeSpec.Image(drawableName = spec.errorIcon, widthDp = 24f, heightDp = 24f, tintArgb = NativeMapper.color(et), tintRef = NativeMapper.ref(et), tintMode = spec.tintModes["errorIcon"]),
                        Modifier.testTag("error-icon").let { if (spec.errorIconDescription.isNotEmpty()) it.semantics { contentDescription = spec.errorIconDescription } else it },
                    )
                }
            }
            (spec.search || spec.clearText) && value.isNotEmpty() -> {
                {
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        FieldIcon(
                            FieldIconKind.Clear,
                            Modifier.testTag("search-clear").clickable {
                                value = ""
                                spec.action?.let { a -> onAction("$a:") }
                            },
                        )
                        // SearchView submitButtonEnabled: the go button, shown while the query is not empty.
                        if (spec.search && spec.submitButton) {
                            androidx.compose.material3.TextButton(
                                onClick = { spec.submitAction?.let { a -> onAction("$a:$value") } },
                                modifier = Modifier.testTag("search-submit"),
                            ) { androidx.compose.material3.Text("\u2192") }
                        }
                    }
                }
            }
            spec.passwordToggle -> {
                {
                    FieldIcon(
                        if (revealed) FieldIconKind.EyeOff else FieldIconKind.Eye,
                        Modifier.testTag("password-toggle").clickable { revealed = !revealed },
                        tint = t["passwordToggle"],
                    )
                }
            }
            spec.endIcon.isNotEmpty() -> {
                { fieldIcon(spec.endIcon, "end") }
            }
            else -> null
        }
    val shape: androidx.compose.ui.graphics.Shape? =
        if (spec.boxCornersDp.size == 4) {
            androidx.compose.foundation.shape.RoundedCornerShape(spec.boxCornersDp[0].dp, spec.boxCornersDp[1].dp, spec.boxCornersDp[2].dp, spec.boxCornersDp[3].dp)
        } else {
            null
        }
    val u = androidx.compose.ui.graphics.Color.Unspecified
    val text = spec.textArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: u
    val hint = spec.hintArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: u
    val plain = spec.textArgb == null && spec.hintArgb == null && spec.tints.isEmpty()
    val onChange: (String) -> Unit = {
        val next = if (spec.maxLength > 0 && it.length > spec.maxLength) it.take(spec.maxLength) else it
        value = next
        spec.action?.let { a -> onAction("$a:$next") }
    }
    val keyboard = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardTypeFor(spec.keyboard), imeAction = imeActionFor(spec.imeAction))
    // onEditorAction: the IME action key runs the action with Android's EditorInfo action id (go 2, search 3, send 4, next 5,
    // done 6, previous 7). Compose reports ImeAction.Default through onDone, which is what Android keyboards send there too.
    val editorKeys =
        spec.editorAction?.let { a ->
            androidx.compose.foundation.text.KeyboardActions(
                onDone = { onAction("$a:6") },
                onGo = { onAction("$a:2") },
                onSearch = { onAction("$a:3") },
                onSend = { onAction("$a:4") },
                onNext = { onAction("$a:5") },
                onPrevious = { onAction("$a:7") },
            )
        } ?: androidx.compose.foundation.text.KeyboardActions.Default
    val hintLines = if (spec.hintMaxLines > 0) spec.hintMaxLines else Int.MAX_VALUE
    val label: (@Composable () -> Unit)? = spec.hint?.let { h -> { AppearText(h, spec.appearances["hint"], maxLines = hintLines) } }
    val placeholder: (@Composable () -> Unit)? = spec.placeholder?.let { h -> { AppearText(h, spec.appearances["placeholder"]) } }
    val maxLines = if (spec.maxLines > 0) spec.maxLines else if (spec.singleLine) 1 else Int.MAX_VALUE
    val fieldStyle = androidx.compose.material3.LocalTextStyle.current.let { if (spec.textCentered) it.merge(androidx.compose.ui.text.TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Center)) else it }
    val visual = if (hidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    if (spec.boxMode == "filled" && !spec.expandedHint && spec.hint != null) {
        // expandedHintEnabled=false: the label stays collapsed (floating) even while empty and unfocused. Compose floats the
        // label from the value it is handed, so the decoration box gets a zero-width space while the field is empty.
        val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val fcolors = filledFieldColors(text, hint, t)
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = fieldModifier.defaultMinSize(minWidth = androidx.compose.material3.TextFieldDefaults.MinWidth, minHeight = androidx.compose.material3.TextFieldDefaults.MinHeight),
            enabled = spec.enabled,
            textStyle = fieldStyle.merge(androidx.compose.ui.text.TextStyle(color = if (text.isSpecified) text else androidx.compose.material3.LocalContentColor.current)),
            keyboardOptions = keyboard,
            keyboardActions = editorKeys,
            readOnly = spec.readOnly,
            singleLine = spec.singleLine,
            maxLines = maxLines,
            visualTransformation = visual,
            interactionSource = source,
            cursorBrush = androidx.compose.ui.graphics.SolidColor(if (spec.error != null && t["errorCursor"] != null) t["errorCursor"]!! else if (t["cursor"] != null) t["cursor"]!! else androidx.compose.material3.MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                androidx.compose.material3.TextFieldDefaults.DecorationBox(
                    value = if (value.isEmpty()) "\u200B" else value,
                    innerTextField = inner,
                    enabled = spec.enabled,
                    singleLine = spec.singleLine,
                    visualTransformation = visual,
                    interactionSource = source,
                    isError = spec.error != null,
                    label = label,
                    placeholder = placeholder,
                    leadingIcon = leading,
                    trailingIcon = trailing,
                    prefix = spec.prefix?.let { p -> { AppearText(p, spec.appearances["prefix"], color = t["prefix"] ?: u) } },
                    suffix = spec.suffix?.let { x -> { AppearText(x, spec.appearances["suffix"], color = t["suffix"] ?: u) } },
                    supportingText = supporting,
                    shape = shape ?: androidx.compose.material3.TextFieldDefaults.shape,
                    colors = fcolors,
                )
            },
        )
    } else if (spec.boxMode == "filled") {
        androidx.compose.material3.TextField(
            value = value,
            onValueChange = onChange,
            keyboardOptions = keyboard,
            keyboardActions = editorKeys,
            readOnly = spec.readOnly,
            label = label,
            placeholder = placeholder,
            supportingText = supporting,
            isError = spec.error != null,
            prefix = spec.prefix?.let { p -> { AppearText(p, spec.appearances["prefix"], color = t["prefix"] ?: u) } },
            suffix = spec.suffix?.let { x -> { AppearText(x, spec.appearances["suffix"], color = t["suffix"] ?: u) } },
            leadingIcon = leading,
            trailingIcon = trailing,
            enabled = spec.enabled,
            singleLine = spec.singleLine,
            maxLines = maxLines,
            visualTransformation = visual,
            textStyle = fieldStyle,
            shape = shape ?: androidx.compose.material3.TextFieldDefaults.shape,
            colors = filledFieldColors(text, hint, t),
            modifier = fieldModifier,
        )
    } else if (spec.strokeWidthDp > 0f || spec.strokeWidthFocusedDp > 0f || (spec.hint != null && (!spec.hintAnimation || !spec.expandedHint))) {
        // Material's OutlinedTextField has no stroke width setting, so the same field is put together from its parts
        // with the border thicknesses passed to the container.
        // hintAnimationEnabled=false joins this path too: the Compose label animation has no switch, so the hint is
        // drawn by hand - an inside hint that jumps to a floating caption the moment the field gains focus or text.
        // expandedHintEnabled=false (TextInputLayout: collapsed when hasText || !expandedHintEnabled || focused) keeps the hint floating always.
        val noHintAnim = spec.hint != null && (!spec.hintAnimation || !spec.expandedHint)
        val colors =
            if (plain) {
                androidx.compose.material3.OutlinedTextFieldDefaults.colors()
            } else {
                outlinedFieldColors(text, hint, t)
            }
        val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val focused by source.collectIsFocusedAsState()
        // With the animation off the hint has two still positions: inside while empty and unfocused, floating otherwise.
        val floated = focused || value.isNotEmpty() || !spec.expandedHint
        val labelSlot = if (noHintAnim) null else label
        val placeholderSlot =
            if (noHintAnim) {
                if (!floated) spec.hint.let { h -> { AppearText(h, spec.appearances["hint"], color = hint, maxLines = hintLines) } } else placeholder
            } else {
                placeholder
            }
        val boxShape = shape ?: androidx.compose.material3.OutlinedTextFieldDefaults.shape
        val isError = spec.error != null
        val unfocusedW = (if (spec.strokeWidthDp > 0f) spec.strokeWidthDp else 1f).dp
        val focusedW = (if (spec.strokeWidthFocusedDp > 0f) spec.strokeWidthFocusedDp else 2f).dp
        val fieldCore: @Composable (androidx.compose.ui.Modifier) -> Unit = { fm ->
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = fm.defaultMinSize(minWidth = androidx.compose.material3.OutlinedTextFieldDefaults.MinWidth, minHeight = androidx.compose.material3.OutlinedTextFieldDefaults.MinHeight),
                enabled = spec.enabled,
                textStyle = fieldStyle.merge(androidx.compose.ui.text.TextStyle(color = if (text.isSpecified) text else androidx.compose.material3.LocalContentColor.current)),
                keyboardOptions = keyboard,
            keyboardActions = editorKeys,
                readOnly = spec.readOnly,
                singleLine = spec.singleLine,
                maxLines = maxLines,
                visualTransformation = visual,
                interactionSource = source,
                cursorBrush = androidx.compose.ui.graphics.SolidColor(if (spec.error != null && t["errorCursor"] != null) t["errorCursor"]!! else if (t["cursor"] != null) t["cursor"]!! else androidx.compose.material3.MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    androidx.compose.material3.OutlinedTextFieldDefaults.DecorationBox(
                        value = value,
                        innerTextField = inner,
                        enabled = spec.enabled,
                        singleLine = spec.singleLine,
                        visualTransformation = visual,
                        interactionSource = source,
                        isError = isError,
                        label = labelSlot,
                        placeholder = placeholderSlot,
                        leadingIcon = leading,
                        trailingIcon = trailing,
                        prefix = spec.prefix?.let { p -> { AppearText(p, spec.appearances["prefix"], color = t["prefix"] ?: u) } },
                        suffix = spec.suffix?.let { x -> { AppearText(x, spec.appearances["suffix"], color = t["suffix"] ?: u) } },
                        supportingText = supporting,
                        colors = colors,
                        container = {
                            androidx.compose.material3.OutlinedTextFieldDefaults.Container(
                                enabled = spec.enabled, isError = isError, interactionSource = source, colors = colors, shape = boxShape,
                                focusedBorderThickness = focusedW, unfocusedBorderThickness = unfocusedW,
                            )
                        },
                    )
                },
            )
        }
        if (noHintAnim) {
            // The floating caption straddles the top border over a surface-coloured notch mask, like TextInputLayout's cutout.
            val capColor =
                when {
                    spec.error != null -> androidx.compose.material3.MaterialTheme.colorScheme.error
                    hint.isSpecified -> hint
                    focused -> androidx.compose.material3.MaterialTheme.colorScheme.primary
                    else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                }
            // A real TextInputLayout leaves half the collapsed label's height above the box (measured: ~5dp for the
            // 12sp label); 6dp here keeps the room and the straddle within a pixel of the real view.
            androidx.compose.foundation.layout.Box(modifier.padding(top = 6.dp)) {
                fieldCore(Modifier)
                if (floated) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.align(androidx.compose.ui.Alignment.TopStart).offset(y = (-6).dp)
                            .padding(start = 12.dp)
                            .background(androidx.compose.material3.MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 4.dp)
                            .testTag("hint-caption"),
                    ) {
                        AppearText(
                            spec.hint,
                            spec.appearances["hint"],
                            color = capColor,
                            base = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(lineHeight = 12.sp),
                            maxLines = hintLines,
                        )
                    }
                }
            }
        } else {
            fieldCore(fieldModifier)
        }
    } else {
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onChange,
            keyboardOptions = keyboard,
            keyboardActions = editorKeys,
            readOnly = spec.readOnly,
            label = label,
            placeholder = placeholder,
            supportingText = supporting,
            isError = spec.error != null,
            prefix = spec.prefix?.let { p -> { AppearText(p, spec.appearances["prefix"], color = t["prefix"] ?: u) } },
            suffix = spec.suffix?.let { x -> { AppearText(x, spec.appearances["suffix"], color = t["suffix"] ?: u) } },
            leadingIcon = leading,
            trailingIcon = trailing,
            enabled = spec.enabled,
            singleLine = spec.singleLine,
            maxLines = maxLines,
            visualTransformation = visual,
            textStyle = fieldStyle,
            shape = shape ?: androidx.compose.material3.OutlinedTextFieldDefaults.shape,
            colors =
                if (plain) {
                    androidx.compose.material3.OutlinedTextFieldDefaults.colors()
                } else {
                    outlinedFieldColors(text, hint, t)
                },
            modifier = fieldModifier,
        )
    }
}

/** The outlined field's colours, same rule as [filledFieldColors]: one copy, used by both outlined paths. */
@androidx.compose.runtime.Composable
private fun outlinedFieldColors(
    text: androidx.compose.ui.graphics.Color,
    hint: androidx.compose.ui.graphics.Color,
    t: Map<String, androidx.compose.ui.graphics.Color>,
): androidx.compose.material3.TextFieldColors {
    val u = androidx.compose.ui.graphics.Color.Unspecified
    return androidx.compose.material3.OutlinedTextFieldDefaults.colors(
        focusedTextColor = text, unfocusedTextColor = text, disabledTextColor = text,
        unfocusedLabelColor = hint, disabledLabelColor = hint,
        focusedContainerColor = t["container"] ?: u, unfocusedContainerColor = t["container"] ?: u, errorContainerColor = t["container"] ?: u,
        focusedBorderColor = t["stroke"] ?: u, unfocusedBorderColor = t["stroke"] ?: u, errorBorderColor = t["errorStroke"] ?: u,
        cursorColor = t["cursor"] ?: u, errorCursorColor = t["errorCursor"] ?: t["cursor"] ?: u,
        focusedPlaceholderColor = t["placeholder"] ?: u, unfocusedPlaceholderColor = t["placeholder"] ?: u,
    )
}

/**
 * The filled field's colours: every role a layout can set, in one place, for both the decoration-box path and
 * the stock field. Material's TextFieldDefaults.colors takes no shared instance, so this is the single copy.
 */
@androidx.compose.runtime.Composable
private fun filledFieldColors(
    text: androidx.compose.ui.graphics.Color,
    hint: androidx.compose.ui.graphics.Color,
    t: Map<String, androidx.compose.ui.graphics.Color>,
): androidx.compose.material3.TextFieldColors {
    val u = androidx.compose.ui.graphics.Color.Unspecified
    return androidx.compose.material3.TextFieldDefaults.colors(
        focusedTextColor = text, unfocusedTextColor = text, disabledTextColor = text,
        unfocusedLabelColor = hint, disabledLabelColor = hint,
        focusedContainerColor = t["container"] ?: u, unfocusedContainerColor = t["container"] ?: u, errorContainerColor = t["container"] ?: u,
        focusedIndicatorColor = t["stroke"] ?: u, unfocusedIndicatorColor = t["stroke"] ?: u, errorIndicatorColor = t["errorStroke"] ?: u,
        cursorColor = t["cursor"] ?: u, errorCursorColor = t["errorCursor"] ?: t["cursor"] ?: u,
        focusedPlaceholderColor = t["placeholder"] ?: u, unfocusedPlaceholderColor = t["placeholder"] ?: u,
        focusedLeadingIconColor = u, focusedTrailingIconColor = u,
    )
}

private fun imeActionFor(kind: String): androidx.compose.ui.text.input.ImeAction =
    when (kind) {
        "done" -> androidx.compose.ui.text.input.ImeAction.Done
        "next" -> androidx.compose.ui.text.input.ImeAction.Next
        "search" -> androidx.compose.ui.text.input.ImeAction.Search
        "send" -> androidx.compose.ui.text.input.ImeAction.Send
        "go" -> androidx.compose.ui.text.input.ImeAction.Go
        "previous" -> androidx.compose.ui.text.input.ImeAction.Previous
        "none" -> androidx.compose.ui.text.input.ImeAction.None
        else -> androidx.compose.ui.text.input.ImeAction.Default
    }

private fun keyboardTypeFor(kind: String): androidx.compose.ui.text.input.KeyboardType =
    when (kind) {
        "number" -> androidx.compose.ui.text.input.KeyboardType.Number
        "decimal" -> androidx.compose.ui.text.input.KeyboardType.Decimal
        "phone" -> androidx.compose.ui.text.input.KeyboardType.Phone
        "email" -> androidx.compose.ui.text.input.KeyboardType.Email
        "uri" -> androidx.compose.ui.text.input.KeyboardType.Uri
        "password" -> androidx.compose.ui.text.input.KeyboardType.Password
        "numberPassword" -> androidx.compose.ui.text.input.KeyboardType.NumberPassword
        else -> androidx.compose.ui.text.input.KeyboardType.Text
    }

/**
 * Material icon path data (24x24, Apache-2.0), parsed once and drawn scaled; no icon library needed. Checked against the official
 * google/material-design-icons repo (src/action/{search,visibility,visibility_off}, src/navigation/{close,check}, src/toggle/star,
 * materialicons/24px.svg): same commands and numbers, only written in absolute form with commas (e.g. the SVG's relative "m-6 0" after "z" is "M9.5,14").
 */
private object IconPaths {
    const val SEARCH =
        "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z"
    const val CLEAR = "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z"
    const val EYE =
        "M12,4.5C7,4.5 2.73,7.61 1,12c1.73,4.39 6,7.5 11,7.5s9.27,-3.11 11,-7.5c-1.73,-4.39 -6,-7.5 -11,-7.5zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,9c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z"
    const val EYE_OFF =
        "M12,7c2.76,0 5,2.24 5,5 0,0.65 -0.13,1.26 -0.36,1.83l2.92,2.92c1.51,-1.26 2.7,-2.89 3.43,-4.75 -1.73,-4.39 -6,-7.5 -11,-7.5 -1.4,0 -2.74,0.25 -3.98,0.7l2.16,2.16C10.74,7.13 11.35,7 12,7zM2,4.27l2.28,2.28 0.46,0.46C3.08,8.3 1.78,10.02 1,12c1.73,4.39 6,7.5 11,7.5 1.55,0 3.03,-0.3 4.38,-0.84l0.42,0.42L19.73,22 21,20.73 3.27,3 2,4.27zM7.53,9.8l1.55,1.55c-0.05,0.21 -0.08,0.43 -0.08,0.65 0,1.66 1.34,3 3,3 0.22,0 0.44,-0.03 0.65,-0.08l1.55,1.55c-0.67,0.33 -1.41,0.53 -2.2,0.53 -2.76,0 -5,-2.24 -5,-5 0,-0.79 0.2,-1.53 0.53,-2.2zM11.84,9.02l3.15,3.15 0.02,-0.16c0,-1.66 -1.34,-3 -3,-3l-0.17,0.01z"
    const val STAR = "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z"
    const val CHECK = "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z"

    private val cache = java.util.concurrent.ConcurrentHashMap<String, androidx.compose.ui.graphics.Path>()

    /** The 24x24 path for [data], parsed once. */
    fun path(data: String): androidx.compose.ui.graphics.Path =
        cache.getOrPut(data) { androidx.compose.ui.graphics.vector.PathParser().parsePathString(data).toPath() }
}

/** Draws a 24x24 Material icon path scaled to the canvas size. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIconPath(
    data: String,
    color: androidx.compose.ui.graphics.Color,
    style: androidx.compose.ui.graphics.drawscope.DrawStyle = androidx.compose.ui.graphics.drawscope.Fill,
) {
    val sc = size.minDimension / 24f
    scale(sc, sc, pivot = androidx.compose.ui.geometry.Offset.Zero) {
        drawPath(IconPaths.path(data), color, style = style)
    }
}

private enum class FieldIconKind { Search, Clear, Eye, EyeOff }

/** The Material search, clear, visibility and visibility-off icons. */
@Composable
private fun FieldIcon(
    kind: FieldIconKind,
    modifier: Modifier,
    tint: androidx.compose.ui.graphics.Color? = null,
) {
    val color = tint ?: androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    androidx.compose.foundation.Canvas(modifier.size(24.dp)) {
        drawIconPath(
            when (kind) {
                FieldIconKind.Search -> IconPaths.SEARCH
                FieldIconKind.Clear -> IconPaths.CLEAR
                FieldIconKind.Eye -> IconPaths.EYE
                FieldIconKind.EyeOff -> IconPaths.EYE_OFF
            },
            color,
        )
    }
}

@Composable
internal fun RenderCheckBox(
    spec: NativeSpec.CheckBox,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        // The spec value is the initial state; the user owns it after the first toggle.
        var checked by remember(spec) { mutableStateOf(spec.checked) }
        var indet by remember(spec) { mutableStateOf(spec.indeterminate) }
        val t = rememberTints(spec.tints)
        if (spec.checkedText) {
            val markTint = spec.tints["checkMark"]
            Row(
                Modifier.fillMaxWidth().clickable(enabled = spec.enabled) {
                    checked = !checked
                    spec.action?.let { a -> onAction("$a:$checked") }
                },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(spec.text, Modifier.weight(1f))
                if (checked) {
                    if (spec.checkMark.isNotEmpty()) {
                        Box(Modifier.testTag("checkedtext-mark")) {
                            RenderImage(NativeSpec.Image(drawableName = spec.checkMark, widthDp = 24f, heightDp = 24f, tintArgb = NativeMapper.color(markTint), tintRef = NativeMapper.ref(markTint), tintMode = spec.checkMarkTintMode.ifEmpty { null }), Modifier)
                        }
                    } else {
                        Text("\u2713", Modifier.testTag("checkedtext-mark"), color = t["checkMark"] ?: androidx.compose.ui.graphics.Color.Unspecified)
                    }
                }
            }
            return@Row
        }
        // MaterialCheckBox errorShown puts the error state on the box drawable; a uniform buttonTint has no error entry and wins over it.
        // useMaterialThemeColors replaces the buttonTint with the Material theme tint list, which does carry an error entry.
        val themeColors = spec.useMaterialThemeColors
        val scheme = androidx.compose.material3.MaterialTheme.colorScheme
        // useMaterialThemeColors tints from the app's own theme (colorControlActivated and friends), the way Material's
        // tint list does; the compose scheme is only the fallback when the theme does not define the attribute.
        val themeChecked = t["themeChecked"] ?: scheme.primary
        val themeErr = t["themeError"] ?: scheme.error
        val themeSurface = t["themeSurface"] ?: scheme.surface
        val themeOnSurface = t["themeOnSurface"] ?: scheme.onSurface
        // MaterialColors.layer(surface, colour, ALPHA_MEDIUM 0.54 / ALPHA_DISABLED 0.38): the colour drawn over the surface at that alpha.
        val themeUnchecked = ColorRefs.composite(themeSurface, themeOnSurface.copy(alpha = 0.54f), "src_over")
        val themeDisabled = ColorRefs.composite(themeSurface, themeOnSurface.copy(alpha = 0.38f), "src_over")
        val err = spec.errorShown && (themeColors || t["checked"] == null)
        val errColor = if (err) themeErr else androidx.compose.ui.graphics.Color.Unspecified
        if (spec.buttonIcon.isNotEmpty()) {
            // MaterialCheckBox buttonIcon: the drawable sits in the box in place of the tick while checked, buttonIconTint recolours it.
            // TriStateCheckbox has no icon slot, so the box is drawn by hand.
            val boxColor = if (err) errColor else if (themeColors) themeChecked else t["checked"] ?: scheme.primary
            val borderColor = if (err) errColor else if (themeColors) themeUnchecked else androidx.compose.ui.graphics.Color(0xFF757575)
            Box(
                Modifier
                    .size(20.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                    .then(if (checked) Modifier.background(boxColor) else Modifier.border(2.dp, borderColor, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
                    .clickable(enabled = spec.enabled) {
                        if (spec.toggleOnClick) {
                            val next = if (indet) true else !checked
                            indet = false
                            checked = next
                            spec.action?.let { a -> onAction("$a:$next") }
                        }
                    }
                    .testTag("checkbox-button-icon-box"),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                if (checked) {
                    val iconTint = spec.tints["buttonIcon"]
                    RenderImage(NativeSpec.Image(drawableName = spec.buttonIcon, widthDp = 14f, heightDp = 14f, tintArgb = NativeMapper.color(iconTint), tintRef = NativeMapper.ref(iconTint)), Modifier.testTag("checkbox-button-icon"))
                }
            }
            if (spec.text.isNotEmpty()) Text(spec.text)
            return@Row
        }
        androidx.compose.material3.TriStateCheckbox(
            state = if (indet) androidx.compose.ui.state.ToggleableState.Indeterminate else if (checked) androidx.compose.ui.state.ToggleableState.On else androidx.compose.ui.state.ToggleableState.Off,
            colors =
                androidx.compose.material3.CheckboxDefaults.colors(
                    checkedColor =
                        if (err) {
                            errColor
                        } else if (themeColors) {
                            // Material's theme tint list keys only state_checked, and setCheckedState(INDETERMINATE) clears
                            // the checked state, so an indeterminate box resolves to the unchecked entry.
                            if (indet) themeUnchecked else themeChecked
                        } else {
                            t["checked"]?.let { c -> if (spec.buttonTintMode.isEmpty()) c else ColorRefs.composite(androidx.compose.material3.MaterialTheme.colorScheme.primary, c, spec.buttonTintMode) } ?: androidx.compose.ui.graphics.Color.Unspecified
                        },
                    uncheckedColor = if (err) errColor else if (themeColors) themeUnchecked else androidx.compose.ui.graphics.Color.Unspecified,
                    // The framework box drawable is tinted as one shape, so its tick and dash are cut out and show what is behind.
                    checkmarkColor = if (themeColors && indet) themeSurface else androidx.compose.ui.graphics.Color.Unspecified,
                    disabledCheckedColor = if (themeColors) themeDisabled else androidx.compose.ui.graphics.Color.Unspecified,
                    disabledUncheckedColor = if (themeColors) themeDisabled else androidx.compose.ui.graphics.Color.Unspecified,
                ),
            modifier = if (spec.errorShown && spec.errorLabel.isNotEmpty()) Modifier.semantics { contentDescription = spec.errorLabel } else Modifier,
            enabled = spec.enabled,
            onClick = {
                if (spec.toggleOnClick) {
                    val next = if (indet) true else !checked
                    indet = false
                    checked = next
                    spec.action?.let { a -> onAction("$a:$next") }
                }
            },
        )
        if (spec.text.isNotEmpty()) Text(spec.text)
    }
}

@Composable
internal fun RenderSwitch(
    spec: NativeSpec.Switch,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    Row(modifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        var checked by remember(spec) { mutableStateOf(spec.checked) }
        val tRaw = rememberTints(spec.tints)
        val sd = androidx.compose.material3.SwitchDefaults.colors()
        val t = remember(tRaw, spec.solidTintModes, checked) {
            if (spec.solidTintModes.isEmpty()) tRaw else tRaw.toMutableMap().also { m ->
                spec.solidTintModes["thumb"]?.let { mode -> tRaw["thumb"]?.let { c -> m["thumb"] = ColorRefs.composite(if (checked) sd.checkedThumbColor else sd.uncheckedThumbColor, c, mode) } }
                spec.solidTintModes["track"]?.let { mode -> tRaw["track"]?.let { c -> m["track"] = ColorRefs.composite(if (checked) sd.checkedTrackColor else sd.uncheckedTrackColor, c, mode) } }
            }
        }
        if (spec.showText || spec.thumbStrokeWidthDp > 0f || spec.trackDecoration.isNotEmpty()) {
            SwitchWithTrackText(spec, checked, t) { next ->
                checked = next
                spec.action?.let { a -> onAction("$a:$next") }
            }
        } else androidx.compose.material3.Switch(
            colors =
                androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = t["thumb"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    checkedTrackColor = t["track"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    checkedBorderColor = t["stroke"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                    uncheckedBorderColor = t["stroke"] ?: androidx.compose.ui.graphics.Color.Unspecified,
                ),
            thumbContent =
                if (spec.thumbIcon.isEmpty()) {
                    null
                } else {
                    {
                        val size = if (spec.thumbIconSizeDp > 0f) spec.thumbIconSizeDp else 16f
                        val tint = spec.tints["thumbIcon"]
                        RenderImage(NativeSpec.Image(drawableName = spec.thumbIcon, widthDp = size, heightDp = size, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = spec.thumbIconTintMode.ifEmpty { null }), Modifier)
                    }
                },
            enabled = spec.enabled,
            checked = checked,
            onCheckedChange = {
                checked = it
                spec.action?.let { a -> onAction("$a:$it") }
            },
        )
        val label = (if (checked) spec.textOn else spec.textOff).ifEmpty { spec.text }
        if (label.isNotEmpty()) {
            if (spec.switchPaddingDp > 0f) androidx.compose.foundation.layout.Spacer(Modifier.width(spec.switchPaddingDp.dp))
            Text(label)
        }
    }
}

/**
 * A switch with `showText`: the Material Switch has no in-track text, so the track, thumb and text are drawn
 * by hand. [splitTrack] draws the track as two halves that stop at the thumb instead of one bar behind it.
 */
@Composable
private fun SwitchWithTrackText(
    spec: NativeSpec.Switch,
    checked: Boolean,
    t: Map<String, androidx.compose.ui.graphics.Color>,
    onToggle: (Boolean) -> Unit,
) {
    val d = androidx.compose.material3.SwitchDefaults.colors()
    val trackColor = t["track"] ?: if (checked) d.checkedTrackColor else d.uncheckedTrackColor
    val thumbColor = t["thumb"] ?: if (checked) d.checkedThumbColor else d.uncheckedThumbColor
    val textColor = if (checked) androidx.compose.material3.MaterialTheme.colorScheme.onPrimary else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    val width = (if (spec.switchMinWidthDp > 0f) spec.switchMinWidthDp else 64f).dp
    val pad = (if (spec.thumbTextPaddingDp > 0f) spec.thumbTextPaddingDp else 8f).dp
    val label = if (checked) spec.switchTextOn else spec.switchTextOff
    val thumbX by androidx.compose.animation.core.animateDpAsState(if (checked) width - 30.dp else 6.dp, label = "switchThumb")
    Box(
        Modifier
            .width(width)
            .height(32.dp)
            .clickable(enabled = spec.enabled) { onToggle(!checked) },
    ) {
        if (spec.splitTrack) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val hh = size.height
                val edge = thumbX.toPx() + 12.dp.toPx()
                trackSegment(0f, edge - 14.dp.toPx(), trackColor, hh / 2f, hh / 2f)
                trackSegment(edge + 14.dp.toPx(), size.width, trackColor, hh / 2f, hh / 2f)
            }
        } else {
            Box(Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape).background(trackColor))
        }
        if (spec.trackDecoration.isNotEmpty()) {
            val tint = spec.tints["trackDecoration"]
            Box(Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.CircleShape), contentAlignment = androidx.compose.ui.Alignment.Center) {
                RenderImage(NativeSpec.Image(drawableName = spec.trackDecoration, widthDp = 0f, heightDp = 0f, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = spec.trackDecorationTintMode.ifEmpty { null }), Modifier.fillMaxSize())
            }
        }
        if (label.isNotEmpty()) {
            val appearance = rememberAppearanceStyle(spec.switchTextAppearance.ifEmpty { null })
            Text(
                label,
                color = if (appearance == null) textColor else androidx.compose.ui.graphics.Color.Unspecified,
                style = appearance ?: androidx.compose.ui.text.TextStyle(fontSize = androidx.compose.ui.unit.TextUnit(12f, androidx.compose.ui.unit.TextUnitType.Sp)),
                maxLines = 1,
                modifier =
                    (if (checked) Modifier.align(androidx.compose.ui.Alignment.CenterStart).padding(start = pad) else Modifier.align(androidx.compose.ui.Alignment.CenterEnd).padding(end = pad))
                        .widthIn(max = width - 34.dp),
            )
        }
        Box(
            Modifier
                .align(androidx.compose.ui.Alignment.CenterStart)
                .offset { androidx.compose.ui.unit.IntOffset(thumbX.roundToPx(), 0) }
                .size(24.dp)
                .shadow(1.dp, androidx.compose.foundation.shape.CircleShape)
                .background(thumbColor, androidx.compose.foundation.shape.CircleShape)
                .then(
                    if (spec.thumbStrokeWidthDp > 0f) {
                        Modifier.border(spec.thumbStrokeWidthDp.dp, t["stroke"] ?: androidx.compose.material3.MaterialTheme.colorScheme.outline, androidx.compose.foundation.shape.CircleShape).testTag("switch-thumb-stroke")
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            if (spec.thumbIcon.isNotEmpty()) {
                val size = if (spec.thumbIconSizeDp > 0f) spec.thumbIconSizeDp else 16f
                val tint = spec.tints["thumbIcon"]
                RenderImage(NativeSpec.Image(drawableName = spec.thumbIcon, widthDp = size, heightDp = size, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = spec.thumbIconTintMode.ifEmpty { null }), Modifier)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderSlider(
    spec: NativeSpec.Slider,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.labelBehavior == "gone") {
        RenderSliderCore(spec, modifier, onAction)
        return
    }
    var shown by remember(spec) { mutableFloatStateOf(spec.value.coerceIn(spec.valueFrom, spec.valueTo)) }
    var pressed by remember { mutableStateOf(false) }
    // Where the slider's top edge sits in the window: a floating label that would leave the window is moved down to its top edge
    // (Material's overlay clips there; here the pill stays fully visible).
    var topInWindow by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val always = spec.labelBehavior == "visible"
    val reserve = always || spec.labelBehavior == "withinBounds"
    val d = androidx.compose.ui.platform.LocalDensity.current
    // Vendor TooltipDrawable (Widget.Material3.Slider.Label): at least 28dp wide and 32dp high, 4dp text padding on each side,
    // a full-corner pill in colorSurfaceInverse with colorOnSurfaceInverse text; BaseSlider.formatValue prints whole values
    // without decimals and the rest with two.
    // BaseSlider label animation: it scales and fades in over 83ms and out over 117ms, scaling about (0.5, 1.2) of the pill.
    val labelShow by androidx.compose.animation.core.animateFloatAsState(
        if (always || pressed) 1f else 0f,
        androidx.compose.animation.core.tween(if (always || pressed) 83 else 117, easing = androidx.compose.animation.core.LinearOutSlowInEasing),
        label = "sliderLabel",
    )
    val labelText = if (shown.toInt().toFloat() == shown) "%.0f".format(shown) else "%.2f".format(shown)
    androidx.compose.ui.layout.Layout(
        content = {
            RenderSliderCore(spec, Modifier, onAction, onValue = { shown = it })
            Box(
                Modifier.testTag("slider-label").graphicsLayer {
                    scaleX = labelShow
                    scaleY = labelShow
                    alpha = labelShow
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1.2f)
                }.defaultMinSize(28.dp, 32.dp).background(androidx.compose.material3.MaterialTheme.colorScheme.inverseSurface, androidx.compose.foundation.shape.CircleShape).padding(horizontal = 4.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                androidx.compose.material3.Text(labelText, color = androidx.compose.material3.MaterialTheme.colorScheme.inverseOnSurface, fontSize = 12.sp)
            }
        },
        modifier =
            modifier.onGloballyPositioned { topInWindow = it.positionInWindow().y }.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) pressed = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.any { it.pressed }
                }
            },
    ) { measurables, constraints ->
        val slider = measurables[0].measure(constraints)
        val label = measurables[1].measure(androidx.compose.ui.unit.Constraints())
        val labelSpace = if (reserve) label.height else 0
        val thumbW = (if (spec.look.thumbWidthDp >= 0f) spec.look.thumbWidthDp else 4f) * d.density
        val thumbH = (if (spec.look.thumbHeightDp >= 0f) spec.look.thumbHeightDp else 44f) * d.density
        val span = spec.valueTo - spec.valueFrom
        val f = if (span > 0f) ((shown - spec.valueFrom) / span).coerceIn(0f, 1f) else 0f
        val thumbCenterX = thumbW / 2f + f * (slider.width - thumbW)
        // BaseSlider.calculateLabelBounds: label bottom = track centre - (4dp label padding + half the thumb height).
        val trackCenter = labelSpace + slider.height / 2
        val labelBottom = trackCenter - (4 * d.density + thumbH / 2f)
        layout(slider.width, slider.height + labelSpace) {
            slider.place(0, labelSpace)
            if (labelShow > 0f) label.place((thumbCenterX - label.width / 2f).roundToInt(), maxOf(labelBottom - label.height, if (topInWindow == Float.MAX_VALUE) -Float.MAX_VALUE else -topInWindow).roundToInt())
        }
    }
}

/**
 * SeekBar `tickMark`: the drawable centred on every step. It is drawn inside the slider's own track slot, so the positions come from the
 * real track the Slider measured (the full width less the thumb width, inset by half the thumb at each end), not from an assumed inset.
 */
@Composable
internal fun TickMarks(spec: NativeSpec.Slider, steps: Int) {
    val tint = spec.tints["tickMark"]
    val count = steps + 2
    androidx.compose.ui.layout.Layout(
        content = {
            repeat(count) {
                Box(Modifier.testTag("slider-tickmark")) {
                    RenderImage(NativeSpec.Image(drawableName = spec.tickMark, widthDp = 4f, heightDp = 4f, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint), tintMode = spec.tickMarkTintMode.ifEmpty { null }), Modifier)
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val w = constraints.maxWidth
        val h = placeables.maxOfOrNull { it.height } ?: 0
        layout(w, h) {
            placeables.forEachIndexed { i, p -> p.placeRelative(tickCenterX(w, count, i) - p.width / 2, (h - p.height) / 2) }
        }
    }
}

/** The x of tick [index] of [count] along a track [width] px wide, ends included (the first and last sit on the track ends). */
internal fun tickCenterX(width: Int, count: Int, index: Int): Int = if (count <= 1) width / 2 else Math.round(width.toFloat() * index / (count - 1))

/**
 * `continuousModeTickCount`: tick dots across the track in continuous mode (stepSize 0). They are drawn by hand because
 * Compose's own steps would also snap the value, and Material keeps continuous mode snap-free. Dots on the value's side
 * take the active tick colour, the rest the inactive one.
 */
@Composable
internal fun ContinuousTicks(spec: NativeSpec.Slider, fraction: Float, tintMap: Map<String, androidx.compose.ui.graphics.Color>, colors: androidx.compose.material3.SliderColors) {
    val n = spec.look.continuousModeTickCount
    if (n <= 0 || spec.stepSize > 0f) return
    val active = tintMap["tickActive"] ?: colors.activeTickColor
    val inactive = tintMap["tickInactive"] ?: colors.inactiveTickColor
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(4.dp)) {
        val rA = (if (spec.look.tickRadiusActiveDp >= 0f) spec.look.tickRadiusActiveDp else 1f).dp.toPx()
        val rI = (if (spec.look.tickRadiusInactiveDp >= 0f) spec.look.tickRadiusInactiveDp else 1f).dp.toPx()
        val thumbX = size.width * fraction
        for (i in 0 until n) {
            val x = if (n == 1) size.width / 2f else size.width * i / (n - 1)
            val onActiveSide = x <= thumbX
            drawCircle(if (onActiveSide) active else inactive, if (onActiveSide) rA else rI, androidx.compose.ui.geometry.Offset(x, size.height / 2f))
        }
    }
}

/**
 * Slider `trackIconActiveStart`/`trackIconActiveEnd`/`trackIconInactiveStart`/`trackIconInactiveEnd`: drawables drawn
 * inside the track at its four positions - the track's start edge, just before the thumb, just after it, and the end
 * edge - inset by Material's 10dp track-icon padding, tinted by trackIconActiveColor/trackIconInactiveColor and sized
 * by trackIconSize (each drawable's intrinsic size when that is unset).
 */
@Composable
internal fun TrackIcons(spec: NativeSpec.Slider, fraction: Float) {
    val icons = buildList {
        if (spec.trackIconActiveStart.isNotEmpty()) add(0 to spec.trackIconActiveStart)
        if (spec.trackIconActiveEnd.isNotEmpty()) add(1 to spec.trackIconActiveEnd)
        if (spec.trackIconInactiveStart.isNotEmpty()) add(2 to spec.trackIconInactiveStart)
        if (spec.trackIconInactiveEnd.isNotEmpty()) add(3 to spec.trackIconInactiveEnd)
    }
    if (icons.isEmpty()) return
    val s = spec.look.trackIconSizeDp
    androidx.compose.ui.layout.Layout(
        content = {
            icons.forEach { (slot, name) ->
                val tintKey = if (slot <= 1) "trackIconActive" else "trackIconInactive"
                val tint = spec.tints[tintKey]
                Box(Modifier.testTag("slider-track-icon-$slot")) {
                    RenderImage(NativeSpec.Image(drawableName = name, widthDp = if (s >= 0f) s else 0f, heightDp = if (s >= 0f) s else 0f, tintArgb = NativeMapper.color(tint), tintRef = NativeMapper.ref(tint)), Modifier)
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        val w = constraints.maxWidth
        val h = placeables.maxOfOrNull { it.height } ?: 0
        val pad = 10.dp.roundToPx()
        val thumbX = w * fraction
        layout(w, h) {
            placeables.forEachIndexed { i, p ->
                val cx = when (icons[i].first) {
                    0 -> p.width / 2f + pad
                    1 -> thumbX - p.width / 2f - pad
                    2 -> thumbX + p.width / 2f + pad
                    else -> w - p.width / 2f - pad
                }
                p.placeRelative((cx - p.width / 2f).toInt(), ((h - p.height) / 2).coerceAtLeast(0))
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RenderSliderCore(
    spec: NativeSpec.Slider,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
    onValue: (Float) -> Unit = {},
) {
    run {
        var value by remember(spec) { mutableFloatStateOf(spec.value.coerceIn(spec.valueFrom, spec.valueTo)) }
        val tintMap = rememberTints(spec.tints)
        val colors = sliderColors(tintMap)
        val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        // One state and one change handler for both shapes. Compose counts the stops between the ends, so a
        // step of 10 over 0..100 is 9 steps.
        val sliderState =
            remember(spec.valueFrom, spec.valueTo, spec.stepSize) {
                androidx.compose.material3.SliderState(value = value, steps = SliderSteps.between(spec.valueFrom, spec.valueTo, spec.stepSize), trackRange = spec.valueFrom..spec.valueTo)
            }.also { it.value = value }
        val onChange: (Float) -> Unit = {
            value = it
            onValue(it)
            spec.action?.let { a -> onAction("$a:$it") }
        }
        if (spec.look.isDefault && !spec.hasTrackExtras) androidx.compose.material3.Slider(
            // The state overload draws Material's own thumb and track when neither slot is given, so the
            // default look is what the deprecated value overload drew.
            state = sliderState,
            onValueChange = onChange,
            modifier = modifier,
            colors = colors,
        ) else androidx.compose.material3.Slider(
            state = sliderState,
            onValueChange = onChange,
            modifier = modifier,
            colors = colors,
            interactionSource = source,
            thumb = { LookThumb(spec.look, colors, source, tintMap["halo"]) },
            track = { state ->
                Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                    val from = state.trackRange.start
                    val span = state.trackRange.endInclusive - from
                    val f = if (span > 0f) ((state.value - from) / span).coerceIn(0f, 1f) else 0f
                    if (spec.look.needsCustomTrack()) {
                        // Centered: the active track runs between the track's center and the thumb, flush at the center, gapped at the thumb.
                        if (spec.look.centered) {
                            if (f >= 0.5f) LookTrackCanvas(spec.look, colors, state.steps, 0.5f, f, gapAtStart = false, gapAtEnd = true)
                            else LookTrackCanvas(spec.look, colors, state.steps, f, 0.5f, gapAtStart = true, gapAtEnd = false)
                        } else {
                            LookTrackCanvas(spec.look, colors, state.steps, 0f, f, gapAtStart = false, gapAtEnd = true)
                        }
                    } else {
                        LookTrack(state, spec.look, colors)
                    }
                    if (spec.tickMark.isNotEmpty()) TickMarks(spec, state.steps)
                    ContinuousTicks(spec, f, tintMap, colors)
                    TrackIcons(spec, f)
                }
            },
        )
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderRangeSlider(
    spec: NativeSpec.RangeSlider,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var range by remember(spec) { mutableStateOf(spec.start..spec.end) }
    val tintMap = rememberTints(spec.tints)
    val colors = sliderColors(tintMap)
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    // One state and one change handler for both shapes, the same way the single slider does it.
    val rangeState =
        remember(spec.valueFrom, spec.valueTo, spec.stepSize) {
            androidx.compose.material3.RangeSliderState(
                startValue = range.start,
                endValue = range.endInclusive,
                steps = SliderSteps.between(spec.valueFrom, spec.valueTo, spec.stepSize),
                trackRange = spec.valueFrom..spec.valueTo,
            )
        }.also {
            it.startValue = range.start
            it.endValue = range.endInclusive
        }
    val onRangeChange: (ClosedFloatingPointRange<Float>) -> Unit = {
        range = it
        spec.action?.let { a -> onAction("$a:${it.start},${it.endInclusive}") }
    }
    if (spec.look.isDefault) androidx.compose.material3.RangeSlider(
        // The state overload draws Material's own thumbs and track when no slot is given.
        state = rangeState,
        onValueChange = onRangeChange,
        modifier = modifier,
        colors = colors,
    ) else androidx.compose.material3.RangeSlider(
        state = rangeState,
        onValueChange = onRangeChange,
        modifier = modifier,
        colors = colors,
        startThumbInteractionSource = source,
        endThumbInteractionSource = source,
        startThumb = { LookThumb(spec.look, colors, source, tintMap["halo"]) },
        endThumb = { LookThumb(spec.look, colors, source, tintMap["halo"]) },
        track = { state ->
            if (spec.look.needsCustomTrack()) {
                val from = state.trackRange.start
                val span = state.trackRange.endInclusive - from
                if (span > 0f) {
                    val f0 = ((state.startValue - from) / span).coerceIn(0f, 1f)
                    val f1 = ((state.endValue - from) / span).coerceIn(0f, 1f)
                    LookTrackCanvas(spec.look, colors, state.steps, f0, f1, gapAtStart = true, gapAtEnd = true)
                } else {
                    LookRangeTrack(state, spec.look, colors)
                }
            } else {
                LookRangeTrack(state, spec.look, colors)
            }
        },
    )
}

/** Material's own defaults for the two track sizes, used when the layout does not set the attr. */
private val DEFAULT_THUMB_TRACK_GAP = 6.dp
private val DEFAULT_TRACK_INSIDE_CORNER = 2.dp

/** True when a set attr needs the hand-drawn track (the Material track slot takes none of them). */
private fun NativeSpec.SliderLook.needsCustomTrack(): Boolean =
    trackHeightDp >= 0f || trackCornerDp >= 0f || stopIndicatorPaddingDp >= 0f || tickRadiusActiveDp >= 0f || tickRadiusInactiveDp >= 0f || centered

/** The track arguments both slider shapes share: the gap, the inside corner, and the stop-indicator and tick drawers. */
private class SliderTrackArgs(
    val gap: androidx.compose.ui.unit.Dp,
    val corner: androidx.compose.ui.unit.Dp,
    val stop: Float,
    val noTick: androidx.compose.ui.graphics.drawscope.DrawScope.(androidx.compose.ui.geometry.Offset, androidx.compose.ui.graphics.Color) -> Unit,
    val circle: (androidx.compose.ui.graphics.drawscope.DrawScope.(androidx.compose.ui.geometry.Offset) -> Unit)?,
)

private fun sliderTrackArgs(
    look: NativeSpec.SliderLook,
    colors: androidx.compose.material3.SliderColors,
): SliderTrackArgs {
    val stop = look.stopIndicatorDp
    val stopColor = colors.activeTrackColor
    return SliderTrackArgs(
        gap = if (look.thumbTrackGapDp >= 0f) look.thumbTrackGapDp.dp else DEFAULT_THUMB_TRACK_GAP,
        corner = if (look.trackInsideCornerDp >= 0f) look.trackInsideCornerDp.dp else DEFAULT_TRACK_INSIDE_CORNER,
        stop = stop,
        noTick = { _, _ -> },
        circle = if (stop > 0f) { o -> drawCircle(stopColor, radius = stop.dp.toPx() / 2f, center = o) } else null,
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LookTrack(
    state: androidx.compose.material3.SliderState,
    look: NativeSpec.SliderLook,
    colors: androidx.compose.material3.SliderColors,
) {
    val a = sliderTrackArgs(look, colors)
    if (a.stop < 0f && look.tickVisible) {
        androidx.compose.material3.SliderDefaults.Track(sliderState = state, colors = colors, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else if (a.stop < 0f) {
        androidx.compose.material3.SliderDefaults.Track(sliderState = state, colors = colors, drawTick = a.noTick, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else if (look.tickVisible) {
        androidx.compose.material3.SliderDefaults.Track(sliderState = state, colors = colors, drawStopIndicator = a.circle, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else {
        androidx.compose.material3.SliderDefaults.Track(sliderState = state, colors = colors, drawStopIndicator = a.circle, drawTick = a.noTick, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun LookRangeTrack(
    state: androidx.compose.material3.RangeSliderState,
    look: NativeSpec.SliderLook,
    colors: androidx.compose.material3.SliderColors,
) {
    val a = sliderTrackArgs(look, colors)
    if (a.stop < 0f && look.tickVisible) {
        androidx.compose.material3.SliderDefaults.Track(rangeSliderState = state, colors = colors, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else if (a.stop < 0f) {
        androidx.compose.material3.SliderDefaults.Track(rangeSliderState = state, colors = colors, drawTick = a.noTick, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else if (look.tickVisible) {
        androidx.compose.material3.SliderDefaults.Track(rangeSliderState = state, colors = colors, drawStopIndicator = a.circle, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    } else {
        androidx.compose.material3.SliderDefaults.Track(rangeSliderState = state, colors = colors, drawStopIndicator = a.circle, drawTick = a.noTick, thumbTrackGapSize = a.gap, trackInsideCornerSize = a.corner)
    }
}

@Composable
private fun LookThumb(
    look: NativeSpec.SliderLook,
    colors: androidx.compose.material3.SliderColors,
    source: androidx.compose.foundation.interaction.MutableInteractionSource,
    haloColor: androidx.compose.ui.graphics.Color? = null,
) {
    // haloRadius: the halo Material draws behind the thumb while it is pressed or dragged. The Material
    // slider does not forward its gestures to the thumb's interaction source, so the thumb watches its own
    // pointer stream passively (Initial pass: the slider may consume the events first).
    var haloOn by remember { mutableStateOf(false) }
    val haloWatch =
        if (look.haloRadiusDp >= 0f) {
            Modifier.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        haloOn = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.any { it.pressed }
                    }
                }
            }
        } else {
            Modifier
        }
    val haloMod =
        if (look.haloRadiusDp >= 0f) {
            haloWatch.drawBehind {
                if (haloOn) drawCircle(haloColor ?: colors.thumbColor.copy(alpha = 0.12f), radius = look.haloRadiusDp.dp.toPx(), center = center)
            }
        } else {
            Modifier
        }
    if (look.thumbRadiusDp >= 0f) {
        // thumbRadius: a round thumb, drawn by hand because the Material thumb slot is a bar.
        val r = look.thumbRadiusDp.dp
        val elev = (if (look.thumbElevationDp >= 0f) look.thumbElevationDp else 1f).dp
        Box(
            haloMod
                .size(r * 2)
                .shadow(elev, androidx.compose.foundation.shape.CircleShape)
                .background(colors.thumbColor, androidx.compose.foundation.shape.CircleShape),
        )
    } else if (look.haloRadiusDp >= 0f) {
        val w = if (look.thumbWidthDp >= 0f) look.thumbWidthDp.dp else 4.dp
        val h = if (look.thumbHeightDp >= 0f) look.thumbHeightDp.dp else 44.dp
        Box(haloMod.size(w, h).background(colors.thumbColor, androidx.compose.foundation.shape.RoundedCornerShape(w / 2)))
    } else {
        val w = if (look.thumbWidthDp >= 0f) look.thumbWidthDp.dp else 4.dp
        val h = if (look.thumbHeightDp >= 0f) look.thumbHeightDp.dp else 44.dp
        androidx.compose.material3.SliderDefaults.Thumb(interactionSource = source, colors = colors, thumbSize = androidx.compose.ui.unit.DpSize(w, h))
    }
}

/** A track end with its own corner radius, so the gap side can use trackInsideCornerSize. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.trackSegment(
    x0: Float,
    x1: Float,
    color: androidx.compose.ui.graphics.Color,
    leftR: Float,
    rightR: Float,
) {
    val w = x1 - x0
    val h = size.height
    if (w <= 0.5f) return
    val l = leftR.coerceIn(0f, minOf(w, h) / 2f)
    val r = rightR.coerceIn(0f, minOf(w, h) / 2f)
    val p = androidx.compose.ui.graphics.Path()
    p.moveTo(x0 + l, 0f)
    p.lineTo(x1 - r, 0f)
    if (r > 0f) p.arcTo(androidx.compose.ui.geometry.Rect(x1 - 2f * r, 0f, x1, 2f * r), 270f, 90f, false)
    p.lineTo(x1, h - r)
    if (r > 0f) p.arcTo(androidx.compose.ui.geometry.Rect(x1 - 2f * r, h - 2f * r, x1, h), 0f, 90f, false)
    p.lineTo(x0 + l, h)
    if (l > 0f) p.arcTo(androidx.compose.ui.geometry.Rect(x0, h - 2f * l, x0 + 2f * l, h), 90f, 90f, false)
    p.lineTo(x0, l)
    if (l > 0f) p.arcTo(androidx.compose.ui.geometry.Rect(x0, 0f, x0 + 2f * l, 2f * l), 180f, 90f, false)
    p.close()
    drawPath(p, color)
}

/**
 * Hand-drawn track for when trackHeight, trackCornerSize, tick radii or the stop padding are set:
 * the Material track slot takes none of them. [activeFrom]/[activeTo] are value fractions; [thumbAtStart]
 * is false for a plain Slider, whose low end has no thumb.
 */
@Composable
private fun LookTrackCanvas(
    look: NativeSpec.SliderLook,
    colors: androidx.compose.material3.SliderColors,
    steps: Int,
    activeFrom: Float,
    activeTo: Float,
    gapAtStart: Boolean,
    gapAtEnd: Boolean,
) {
    val h = (if (look.trackHeightDp >= 0f) look.trackHeightDp else 4f).dp
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val active = colors.activeTrackColor
    val inactive = colors.inactiveTrackColor
    val tickActive = colors.activeTickColor
    val tickInactive = colors.inactiveTickColor
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(h)) {
        val w = size.width
        val hh = size.height
        if (w <= 0f) return@Canvas
        val cy = hh / 2f
        val outer = if (look.trackCornerDp >= 0f) look.trackCornerDp.dp.toPx() else hh / 2f
        val inner = (if (look.trackInsideCornerDp >= 0f) look.trackInsideCornerDp else 2f).dp.toPx()
        val gap = (if (look.thumbTrackGapDp >= 0f) look.thumbTrackGapDp else 6f).dp.toPx()
        val thumbW =
            (when {
                look.thumbWidthDp >= 0f -> look.thumbWidthDp
                look.thumbRadiusDp >= 0f -> look.thumbRadiusDp * 2f
                else -> 4f
            }).dp.toPx()
        val off = thumbW / 2f + gap
        fun x(fr: Float) = if (rtl) w * (1f - fr) else w * fr
        val lo = minOf(activeFrom, activeTo)
        val hi = maxOf(activeFrom, activeTo)
        val left = minOf(x(lo), x(hi))
        val right = maxOf(x(lo), x(hi))
        val a0 = left + (if (gapAtStart) off else 0f)
        val a1 = right - (if (gapAtEnd) off else 0f)
        // Segments: absolute track ends and flush ends get the outer corner, gap ends the inner corner.
        if (lo > 0.0001f) trackSegment(0f, left - (if (gapAtStart) off else 0f), inactive, outer, if (gapAtStart) inner else outer)
        trackSegment(a0, a1, active, if (gapAtStart) inner else outer, if (gapAtEnd) inner else outer)
        trackSegment(right + (if (gapAtEnd) off else 0f), w, inactive, if (gapAtEnd) inner else outer, outer)
        // Stop indicator: a dot inside the active track at each thumb-facing end.
        val stopR = (if (look.stopIndicatorDp > 0f) look.stopIndicatorDp else 4f).dp.toPx() / 2f
        val stopPad = (if (look.stopIndicatorPaddingDp >= 0f) look.stopIndicatorPaddingDp else 2f).dp.toPx()
        if (stopR > 0f && a1 - a0 > 2f * (stopPad + stopR)) {
            if (gapAtStart) drawCircle(active, stopR, androidx.compose.ui.geometry.Offset(a0 + stopPad + stopR, cy))
            if (gapAtEnd) drawCircle(active, stopR, androidx.compose.ui.geometry.Offset(a1 - stopPad - stopR, cy))
        }
        // Ticks between the steps, skipping the thumb zones.
        if (steps > 0 && look.tickVisible) {
            val rA = (if (look.tickRadiusActiveDp >= 0f) look.tickRadiusActiveDp else 1f).dp.toPx()
            val rI = (if (look.tickRadiusInactiveDp >= 0f) look.tickRadiusInactiveDp else 1f).dp.toPx()
            for (i in 1..steps) {
                val fr = i.toFloat() / (steps + 1)
                val tx = w * fr
                if (gapAtStart && kotlin.math.abs(tx - left) < off) continue
                if (gapAtEnd && kotlin.math.abs(tx - right) < off) continue
                val on = fr in lo..hi
                drawCircle(if (on) tickActive else tickInactive, if (on) rA else rI, androidx.compose.ui.geometry.Offset(tx, cy))
            }
        }
    }
}

@Composable
private fun sliderColors(t: Map<String, androidx.compose.ui.graphics.Color>): androidx.compose.material3.SliderColors {
    val u = androidx.compose.ui.graphics.Color.Unspecified
    return androidx.compose.material3.SliderDefaults.colors(
        thumbColor = t["thumb"] ?: u,
        activeTrackColor = t["active"] ?: u,
        inactiveTrackColor = t["inactive"] ?: u,
        activeTickColor = t["tickActive"] ?: u,
        inactiveTickColor = t["tickInactive"] ?: u,
    )
}

// Morpho sets the locale from a layout attribute only to drive the picker's first day of week; no language packs are downloaded.
@SuppressLint("AppBundleLocaleChanges")
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderPicker(
    spec: NativeSpec.Picker,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    when (spec.kind) {
        NativeSpec.PickerKind.DATE -> {
            // Material's picker takes its week start from the locale (read when the state is made), so both the
            // state and the picker sit inside a configuration whose locale carries the Unicode `fw` keyword.
            val cfg = androidx.compose.ui.platform.LocalConfiguration.current
            val withDay =
                remember(cfg, spec.firstDayOfWeek) {
                    if (spec.firstDayOfWeek !in 1..7) {
                        cfg
                    } else {
                        val code = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")[spec.firstDayOfWeek - 1]
                        val locale = java.util.Locale.Builder().setLocale(cfg.locales[0]).setUnicodeLocaleKeyword("fw", code).build()
                        android.content.res.Configuration(cfg).also { it.setLocale(locale) }
                    }
                }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalConfiguration provides withDay) {
                val selectable =
                    remember(spec.minDateMillis, spec.maxDateMillis) {
                        object : androidx.compose.material3.SelectableDates {
                            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                                (spec.minDateMillis == null || utcTimeMillis >= spec.minDateMillis) &&
                                    (spec.maxDateMillis == null || utcTimeMillis <= spec.maxDateMillis)
                        }
                    }
                // material3 1.5.0 takes the picker's locale (and so its week start) from LocalLocale, so the locale is passed in.
                val state =
                    remember(withDay, spec.dateMillis, selectable) {
                        androidx.compose.material3.DatePickerState(locale = withDay.locales[0], initialSelectedDateMillis = spec.dateMillis, selectableDates = selectable)
                    }
                val picked = state.selectedDateMillis
                androidx.compose.runtime.LaunchedEffect(picked) {
                    if (picked != null && picked != spec.dateMillis) spec.action?.let { a -> onAction("$a:$picked") }
                }
                androidx.compose.material3.DatePicker(state = state, modifier = modifier)
            }
        }
        NativeSpec.PickerKind.TIME -> {
            val state = androidx.compose.material3.rememberTimePickerState(spec.hour, spec.minute, spec.is24Hour)
            androidx.compose.runtime.LaunchedEffect(state.hour, state.minute) {
                if (state.hour != spec.hour || state.minute != spec.minute) {
                    spec.action?.let { a -> onAction("$a:%02d:%02d".format(state.hour, state.minute)) }
                }
            }
            androidx.compose.material3.TimePicker(state = state, modifier = modifier)
        }
        NativeSpec.PickerKind.NUMBER -> {
            RenderNumberWheel(spec, modifier, onAction)
        }
    }
}

@Composable
internal fun RenderSnack(
    spec: NativeSpec.Snack,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    // Morpho's XML snackbar slides up and fades in over 200ms on show when its `animated` flag is set
    // (its 150ms dismiss fade is a runtime hide with no trigger in a static layout).
    val appear = remember(spec) { androidx.compose.animation.core.Animatable(if (spec.animated) 0f else 1f) }
    if (spec.animated) androidx.compose.runtime.LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(200)) }
    androidx.compose.material3.Snackbar(
        modifier = modifier.graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 48f },
        action =
            spec.actionText?.let { label ->
                { androidx.compose.material3.TextButton(onClick = { spec.action?.let { a -> onAction(a) } }) { Text(label) } }
            },
    ) { Text(spec.text) }
}

@Composable
internal fun RenderMedia(
    spec: NativeSpec.Media,
    modifier: Modifier = Modifier,
) {
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            when (spec.kind) {
                NativeSpec.MediaKind.SURFACE -> android.view.SurfaceView(ctx)
                NativeSpec.MediaKind.TEXTURE -> android.view.TextureView(ctx)
                NativeSpec.MediaKind.VIDEO ->
                    android.widget.VideoView(ctx).apply {
                        // Same rule as the View path: web, app resources and assets only.
                        spec.uri?.takeIf { com.morpho.core.render.WebUrls.isAllowedMedia(it) }?.let { setVideoURI(it.trim().toUri()) }
                        if (spec.controller) setMediaController(android.widget.MediaController(ctx).also { it.setAnchorView(this) })
                        if (spec.loop || spec.autoplay) {
                            setOnPreparedListener { mp ->
                                mp.isLooping = spec.loop
                                if (spec.autoplay) start()
                            }
                        }
                    }
            }
        },
        modifier = modifier,
    )
}

/** A scroll wheel like NumberPicker: three rows, the middle one selected, snapping to whole values. */
@Composable
internal fun RenderNumberWheel(
    spec: NativeSpec.Picker,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val count = spec.max - spec.min + 1
    val rowHeight = 40.dp
    val state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = (spec.value - spec.min).coerceIn(0, count - 1))
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val settled = androidx.compose.runtime.snapshotFlow { if (state.isScrollInProgress) null else state.firstVisibleItemIndex }
    androidx.compose.runtime.LaunchedEffect(spec) {
        var last = spec.value
        settled.collect { index ->
            // The first visible row is the selected one because the list is padded by one row at the top.
            if (index != null && spec.min + index != last) {
                last = spec.min + index
                spec.action?.let { a -> onAction("$a:$last") }
            }
        }
    }
    val firstVisible by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { state.firstVisibleItemIndex } }
    androidx.compose.foundation.lazy.LazyColumn(
        state = state,
        flingBehavior = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = rowHeight),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        modifier = modifier.height(rowHeight * 3).width(72.dp).testTag("number-wheel"),
    ) {
        items(count) { i ->
            val selected = firstVisible == i
            androidx.compose.foundation.layout.Box(
                Modifier.height(rowHeight).fillMaxWidth().clickable { scope.launch { state.animateScrollToItem(i) } },
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Text(
                    (spec.min + i).toString(),
                    style =
                        if (selected) {
                            androidx.compose.material3.MaterialTheme.typography.headlineSmall
                        } else {
                            androidx.compose.material3.MaterialTheme.typography.bodyLarge
                        },
                    color =
                        androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                            .copy(alpha = if (selected) 1f else 0.5f),
                )
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
/** What the drawer draws before an entry: an optional separator and an optional subheader title. */
private data class DrawerBreak(val title: String?, val separator: Boolean, val below: Float)

@Composable
internal fun RenderRail(
    spec: NativeSpec.Rail,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableIntStateOf(spec.selected) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Titles and icons from the menu resource when there is one; otherwise the plain label list.
    // Vendor NavigationMenuPresenter.prepareMenuItems: a submenu becomes a separator (8dp above, none below; not before the first
    // item), its title as a subheader, then its items; a plain item in a new group gets a separator with 8dp above and below.
    val built =
        remember(spec) {
            val id = spec.menu?.let { com.morpho.core.render.MorphoResources.idOf(ctx, it, "menu") } ?: 0
            if (id == 0) {
                spec.items.map { it to null } to emptyMap<Int, DrawerBreak>()
            } else {
                val menu = android.widget.PopupMenu(ctx, android.view.View(ctx)).menu
                android.view.MenuInflater(ctx).inflate(id, menu)
                fun entry(item: android.view.MenuItem) =
                    item.title.toString() to item.icon?.let { d ->
                        val w = d.intrinsicWidth.takeIf { it > 0 } ?: 48
                        val h = d.intrinsicHeight.takeIf { it > 0 } ?: 48
                        val bmp = androidx.core.graphics.createBitmap(w, h)
                        d.setBounds(0, 0, w, h)
                        d.draw(android.graphics.Canvas(bmp))
                        bmp.asImageBitmap()
                    }
                val list = mutableListOf<Pair<String, androidx.compose.ui.graphics.ImageBitmap?>>()
                val breaks = mutableMapOf<Int, DrawerBreak>()
                var group = -1
                for (i in 0 until menu.size()) {
                    val item = menu[i]
                    if (item.hasSubMenu()) {
                        val sub = item.subMenu!!
                        if (sub.size() > 0) {
                            breaks[list.size] = DrawerBreak(item.title.toString(), separator = i != 0, below = 0f)
                            for (j in 0 until sub.size()) list += entry(sub[j])
                        }
                    } else {
                        if (item.groupId != group && i != 0) breaks[list.size] = DrawerBreak(null, separator = true, below = 8f)
                        group = item.groupId
                        list += entry(item)
                    }
                }
                list to breaks
            }
        }
    val entries = built.first
    val breaks = built.second
    val t = rememberTints(spec.tints)
    val un = androidx.compose.ui.graphics.Color.Unspecified
    val iconSize = (if (spec.itemIconSizeDp > 0f) spec.itemIconSizeDp else 24f).dp
    val itemBg = t["background"]
    val minH = (if (spec.itemMinHeightDp > 0f) Modifier.heightIn(min = spec.itemMinHeightDp.dp) else Modifier).let { if (itemBg != null) it.background(itemBg) else it }
    val pad = spec.itemPaddingDp
    fun padDp(x: Float) = (if (x > 0f) x else 0f).dp
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val indicator = remember(spec.indicatorStyle, config) { if (spec.indicatorStyle.isEmpty()) null else styleColor(ctx, spec.indicatorStyle) }
    val indicatorColor = indicator?.let { androidx.compose.ui.graphics.Color(it) } ?: un
    val pick: (Int) -> Unit = { i ->
        selected = i
        spec.action?.let { a -> onAction("$a:${entries[i].first}") }
    }
    val iconOf: @Composable (Int) -> Unit = { i ->
        val (label, icon) = entries[i]
        Box(Modifier.padding(top = padDp(pad.top), start = padDp(pad.start), bottom = if (spec.kind == "drawer") 0.dp else padDp(spec.itemIconPaddingDp), end = if (spec.kind == "drawer") padDp(spec.itemIconPaddingDp) else 0.dp)) {
            if (icon != null) {
                androidx.compose.material3.Icon(androidx.compose.ui.graphics.painter.BitmapPainter(icon), contentDescription = label, modifier = Modifier.size(iconSize))
            } else {
                Text(label.take(1).uppercase())
            }
        }
    }
    val labelOf: @Composable (Int) -> Unit = { i ->
        // labelFontScalingEnabled=false: the label is laid out with the font scale pinned to 1, so its sp size stays as written.
        val dens = androidx.compose.ui.platform.LocalDensity.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalDensity provides if (spec.labelFontScaling) dens else androidx.compose.ui.unit.Density(dens.density, 1f),
        ) {
            AppearText(
                entries[i].first,
                spec.appearances[if (i == selected) "active" else "inactive"] ?: spec.appearances["text"],
                modifier = Modifier.padding(bottom = padDp(pad.bottom), end = padDp(pad.end)),
                maxLines = if (spec.itemMaxLines > 0) spec.itemMaxLines else Int.MAX_VALUE,
                bold = spec.boldActive && i == selected,
            )
        }
    }
    // activeIndicatorLabelPadding (NavigationBarView): the gap between the selected item's indicator pill and its
    // label (vendor default 4dp). Compose's item slots have a fixed spacing, so a set value draws the item by hand
    // after the Material3 item: the 64x32 pill, the icon, the gap, the label.
    val handItemContent: @Composable (Int) -> Unit = { i ->
        val showLabel =
            when (spec.labelMode) {
                "selected" -> i == selected
                "unlabeled" -> false
                else -> true
            }
        Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
            if (i == selected) Box(Modifier.width(64.dp).height(32.dp).background(indicatorColor, androidx.compose.foundation.shape.CircleShape))
            val iconColor = t["icon"] ?: if (i == selected) androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides iconColor) { iconOf(i) }
        }
        if (showLabel) {
            androidx.compose.foundation.layout.Spacer(Modifier.height(spec.activeIndicatorLabelPaddingDp.dp).testTag("nav-label-gap-$i"))
            val labelColor = t["text"] ?: if (i == selected) androidx.compose.material3.MaterialTheme.colorScheme.onSurface else androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides labelColor) { labelOf(i) }
        }
    }
    val ripple = t["ripple"]
    val withRipple: @Composable (@Composable () -> Unit) -> Unit = { body ->
        if (ripple == null) {
            body()
        } else {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalRippleConfiguration provides androidx.compose.material3.RippleConfiguration(color = ripple),
            ) { body() }
        }
    }
    withRipple {
        when (spec.kind) {
            "bottom" -> {
                val colors =
                    androidx.compose.material3.NavigationBarItemDefaults.colors(
                        selectedIconColor = t["icon"] ?: un, unselectedIconColor = t["icon"] ?: un,
                        selectedTextColor = t["text"] ?: un, unselectedTextColor = t["text"] ?: un,
                        indicatorColor = indicatorColor,
                    )
                if (spec.activeIndicatorLabelPaddingDp >= 0f) {
                    androidx.compose.material3.NavigationBar(modifier) {
                        entries.indices.forEach { i ->
                            androidx.compose.foundation.layout.Column(
                                minH.weight(1f).clickable { pick(i) }.testTag("nav-item-$i"),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                            ) { handItemContent(i) }
                        }
                    }
                } else if (spec.itemIconGravity == "start") {
                    androidx.compose.material3.ShortNavigationBar(modifier) {
                        entries.indices.forEach { i ->
                            androidx.compose.material3.ShortNavigationBarItem(
                                modifier = minH,
                                selected = i == selected,
                                onClick = { pick(i) },
                                icon = { iconOf(i) },
                                label = {
                                    if (spec.iconLabelSpacingDp < 0f) {
                                        labelOf(i)
                                    } else {
                                        // iconLabelHorizontalSpacing: Compose's start-icon item has a fixed gap (4dp, measured); the label slot grows or
                                        // shrinks by the difference and the label shifts with it.
                                        val dx = with(androidx.compose.ui.platform.LocalDensity.current) { (spec.iconLabelSpacingDp - 4f).dp.roundToPx() }
                                        Box(
                                            Modifier.layout { m, c ->
                                                val pl = m.measure(c.copy(minWidth = 0))
                                                layout((pl.width + dx).coerceAtLeast(0), pl.height) { pl.place(dx, 0) }
                                            },
                                        ) { labelOf(i) }
                                    }
                                },
                                iconPosition = androidx.compose.material3.NavigationItemIconPosition.Start,
                                colors =
                                    androidx.compose.material3.ShortNavigationBarItemDefaults.colors(
                                        selectedIconColor = t["icon"] ?: un, unselectedIconColor = t["icon"] ?: un,
                                        selectedTextColorTopIconPosition = t["text"] ?: un, selectedTextColorStartIconPosition = t["text"] ?: un, unselectedTextColor = t["text"] ?: un,
                                        selectedIndicatorColor = indicatorColor,
                                    ),
                            )
                        }
                    }
                } else androidx.compose.material3.NavigationBar(modifier) {
                    entries.indices.forEach { i ->
                        NavigationBarItem(
                            modifier = minH,
                            colors = colors,
                            selected = i == selected,
                            onClick = { pick(i) },
                            icon = { iconOf(i) },
                            label = { labelOf(i) },
                            alwaysShowLabel =
                                when (spec.labelMode) {
                                    "selected" -> false
                                    "unlabeled" -> false
                                    "labeled" -> true
                                    else -> entries.size <= 3
                                },
                        )
                    }
                }
            }
            "drawer" -> {
                val colors =
                    androidx.compose.material3.NavigationDrawerItemDefaults.colors(
                        selectedIconColor = t["icon"] ?: un, unselectedIconColor = t["icon"] ?: un,
                        selectedTextColor = t["text"] ?: un, unselectedTextColor = t["text"] ?: un,
                        selectedContainerColor = if (indicator != null) indicatorColor else androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer,
                    )
                val shape =
                    remember(spec.itemShape, config) {
                        val p = if (spec.itemShape.isEmpty()) null else ShapeRefs.fromStyle(ctx, spec.itemShape)
                        if (p == null) null else ShapeRefs.build(p.cut ?: false, p.sizes, 0f)
                    }
                // NavigationView extends ScrimInsetsFrameLayout: a scrim band covers the status-bar and nav-bar
                // inset areas of the drawer menu (vendor default colour #40000000), each gated on its own flag.
                // The band heights follow the system bars; their real size is device-side.
                val scrimBand = spec.insetScrimColorArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: androidx.compose.ui.graphics.Color(0x40000000)
                val scrimTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val scrimBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                // Material 1.14 adds the start and end bands; their widths follow the system insets' start and end.
                val sideInsets = WindowInsets.systemBars.asPaddingValues()
                val scrimStart = sideInsets.calculateLeftPadding(androidx.compose.ui.platform.LocalLayoutDirection.current)
                val scrimEnd = sideInsets.calculateRightPadding(androidx.compose.ui.platform.LocalLayoutDirection.current)
                androidx.compose.material3.Surface(modifier) {
                    Box {
                        if (spec.startInsetScrimEnabled) Box(Modifier.align(androidx.compose.ui.Alignment.CenterStart).fillMaxHeight().width(scrimStart).background(scrimBand).testTag("drawer-start-inset-scrim"))
                        if (spec.endInsetScrimEnabled) Box(Modifier.align(androidx.compose.ui.Alignment.CenterEnd).fillMaxHeight().width(scrimEnd).background(scrimBand).testTag("drawer-end-inset-scrim"))
                    androidx.compose.foundation.layout.Column {
                        if (spec.topInsetScrimEnabled) Box(Modifier.fillMaxWidth().height(scrimTop).background(scrimBand).testTag("drawer-top-inset-scrim"))
                        androidx.compose.foundation.layout.Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(12.dp)) {
                        if (spec.headerLayout.isNotEmpty()) {
                            val layoutId = remember(spec.headerLayout) { com.morpho.core.render.MorphoResources.idOf(ctx, spec.headerLayout, "layout") }
                            if (layoutId != 0) {
                                androidx.compose.ui.viewinterop.AndroidView(
                                    factory = { c -> android.view.LayoutInflater.from(c).inflate(layoutId, null) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        entries.indices.forEach { i ->
                            breaks[i]?.let { br ->
                                if (br.separator) {
                                    val ds = (if (spec.dividerInsetStartDp >= 0f) spec.dividerInsetStartDp else 28f).dp
                                    val de = (if (spec.dividerInsetEndDp >= 0f) spec.dividerInsetEndDp else 28f).dp
                                    Box(Modifier.fillMaxWidth().padding(start = ds, end = de, top = 8.dp, bottom = br.below.dp).height(1.dp).background(androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant).testTag("drawer-separator"))
                                }
                                br.title?.let { title ->
                                    val hs = (if (spec.subheaderInsetStartDp >= 0f) spec.subheaderInsetStartDp else 28f).dp
                                    val he = (if (spec.subheaderInsetEndDp >= 0f) spec.subheaderInsetEndDp else 28f).dp
                                    // design_navigation_item_subheader: 48dp (listPreferredItemHeightSmall) row, text centred vertically at the start, one line.
                                    Box(Modifier.fillMaxWidth().height(48.dp).padding(start = hs, end = he).testTag("drawer-subheader"), contentAlignment = androidx.compose.ui.Alignment.CenterStart) {
                                        androidx.compose.material3.Text(title, maxLines = 1, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                            if (i > 0 && spec.itemSpacingDp > 0f) androidx.compose.foundation.layout.Spacer(Modifier.height(spec.itemSpacingDp.dp))
                            androidx.compose.material3.NavigationDrawerItem(
                                modifier = minH,
                                colors = colors,
                                selected = i == selected,
                                onClick = { pick(i) },
                                icon = { iconOf(i) },
                                label = { Box(Modifier.padding(top = padDp(pad.top), bottom = padDp(pad.bottom))) { labelOf(i) } },
                                shape = shape ?: androidx.compose.foundation.shape.CircleShape,
                            )
                        }
                        }
                        if (spec.bottomInsetScrimEnabled) Box(Modifier.fillMaxWidth().height(scrimBottom).background(scrimBand).testTag("drawer-bottom-inset-scrim"))
                    }
                    }
                }
            }
            else -> {
                val itemColors =
                    androidx.compose.material3.NavigationRailItemDefaults.colors(
                        selectedIconColor = t["icon"] ?: un, unselectedIconColor = t["icon"] ?: un,
                        selectedTextColor = t["text"] ?: un, unselectedTextColor = t["text"] ?: un,
                        indicatorColor = indicatorColor,
                    )
                if (spec.expandedRail) {
                    ExpandedRail(entries.size, selected, modifier.widthIn(min = if (spec.expandedMinWidthDp >= 0f) spec.expandedMinWidthDp.dp else androidx.compose.ui.unit.Dp.Unspecified, max = if (spec.expandedMaxWidthDp >= 0f) spec.expandedMaxWidthDp.dp else androidx.compose.ui.unit.Dp.Unspecified).testTag("nav-rail"), minH, t["icon"] ?: un, t["text"] ?: un, indicatorColor, { iconOf(it) }, { labelOf(it) }, pick, breaks, spec.submenuDividers)
                } else
                androidx.compose.material3.NavigationRail(modifier) {
                    if (spec.menuGravity == "center" || spec.menuGravity == "bottom") androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    entries.indices.forEach { i ->
                        if (i > 0 && spec.itemSpacingDp > 0f) androidx.compose.foundation.layout.Spacer(Modifier.height(spec.itemSpacingDp.dp))
                        if (spec.activeIndicatorLabelPaddingDp >= 0f) {
                            androidx.compose.foundation.layout.Column(
                                minH.clickable { pick(i) }.testTag("nav-item-$i"),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                            ) { handItemContent(i) }
                        } else {
                        androidx.compose.material3.NavigationRailItem(
                            modifier = minH,
                            colors = itemColors,
                            selected = i == selected,
                            onClick = { pick(i) },
                            icon = { iconOf(i) },
                            label = { labelOf(i) },
                        )
                        }
                    }
                    if (spec.menuGravity == "center") androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
internal fun RenderDropdown(
    spec: NativeSpec.Dropdown,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableIntStateOf(spec.selected) }
    var open by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.foundation.layout.Box(modifier.onSizeChanged { anchorWidthPx = it.width }) {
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
        // Classic Spinner popup: the prompt (when set) as the popup title, then a plain list with the selected row highlighted.
        androidx.compose.material3.DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            offset = PopupMath.dropdownOffset(spec.dropDownHorizontalOffsetDp, spec.dropDownVerticalOffsetDp),
            modifier =
                when {
                    spec.dropDownWidthDp > 0f -> Modifier.width(spec.dropDownWidthDp.dp)
                    spec.dropDownWidthDp < 0f && anchorWidthPx > 0 -> Modifier.width(with(density) { anchorWidthPx.toDp() })
                    else -> Modifier
                }.testTag("spinner-popup"),
        ) {
            spec.prompt?.takeIf { it.isNotEmpty() }?.let { title ->
                Text(
                    title,
                    style = androidx.compose.material3.MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).testTag("spinner-prompt"),
                )
            }
            val highlight = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
            spec.entries.forEachIndexed { i, entry ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(entry) },
                    modifier = Modifier
                        .testTag("spinner-item-$i")
                        .then(if (i == selected) Modifier.background(highlight) else Modifier)
                        .androidxSelected(i == selected),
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

private fun Modifier.androidxSelected(on: Boolean): Modifier = semantics { selected = on }

@Composable
internal fun RenderRating(
    spec: NativeSpec.Rating,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var value by remember(spec) { mutableFloatStateOf(spec.rating) }
    // stepSize 0.5 (or finer) lets a tap on the left half of a star give a half star, like Android's RatingBar.
    val halves = spec.step > 0f && spec.step <= 0.5f
    fun pick(v: Float) {
        value = v
        spec.action?.let { a -> onAction("$a:$value") }
    }
    Row(modifier) {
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

/** The Material star path: outline always, filled for [fill] of its width (0, 0.5 or 1). */
@Composable
private fun RatingStar(
    fill: Float,
    modifier: Modifier,
) {
    val color = androidx.compose.material3.MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(modifier) {
        drawIconPath(IconPaths.STAR, color, androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f))
        if (fill > 0f) {
            clipRect(right = size.width * fill) { drawIconPath(IconPaths.STAR, color) }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderTabs(
    spec: NativeSpec.Tabs,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var selected by remember(spec) { mutableIntStateOf(spec.selected) }
    var selectedSet by remember(spec) { mutableStateOf(setOf(spec.selected)) }
    // viewPager: the row follows the linked pager's current page, and a tap scrolls the pager
    // (tabsSmoothScroll picks an animated or instant move). The registry is a state map, so a
    // pager that composes after this row still links up.
    val linkedPager = if (spec.viewPager.isNotEmpty()) LocalPagerRegistry.current[spec.viewPager] else null
    // tabsAutoRefresh: the tab list follows the linked pager's live page count instead of the
    // static spec list, the way TabLayoutMediator(autoRefresh = true) rebuilds the tabs when the
    // adapter's data changes. PagerState.pageCount is snapshot state, so adding or removing pages
    // recomposes this row with the new tab set. Labels and icons come from the spec by index, with
    // a "Tab N" fallback past the end of the static list.
    val tabCount = if (spec.autoRefresh && linkedPager != null) linkedPager.pageCount else spec.tabs.size
    if (tabCount == 0) return
    val sel = selected.coerceAtMost(tabCount - 1)
    fun label(i: Int): String = spec.tabs.getOrElse(i) { "Tab ${i + 1}" }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (linkedPager != null) {
        androidx.compose.runtime.LaunchedEffect(linkedPager) {
            androidx.compose.runtime.snapshotFlow { linkedPager.currentPage }.collect { idx ->
                if (idx in 0 until linkedPager.pageCount) {
                    selected = idx
                    selectedSet = setOf(idx)
                }
            }
        }
    }
    fun isOn(i: Int) = if (spec.multiSelect) i in selectedSet else i == selected
    fun tap(i: Int) {
        linkedPager?.let { p ->
            if (i in 0 until p.pageCount) scope.launch { if (spec.smoothScroll) p.animateScrollToPage(i) else p.scrollToPage(i) }
        }
        if (spec.multiSelect) {
            val on = i !in selectedSet
            selectedSet = if (on) selectedSet + i else selectedSet - i
            selected = i
            spec.action?.let { a -> onAction("$a:$i:$on") }
        } else {
            selected = i
            spec.action?.let { a -> onAction("$a:$i") }
        }
    }
    val t = rememberTints(spec.tints)
    val indicatorColor = t["indicator"] ?: androidx.compose.material3.MaterialTheme.colorScheme.primary
    val indicatorH = (if (spec.indicatorHeightDp > 0f) spec.indicatorHeightDp else if (spec.indicatorFullWidth) 2f else 3f).dp
    val indicator: @Composable androidx.compose.material3.TabIndicatorScope.() -> Unit = {
        when (spec.indicatorGravity) {
            // tabIndicatorGravity: top draws the bar at the tab's top, stretch fills the whole tab height.
            "top" ->
                Box(Modifier.fillMaxSize()) {
                    androidx.compose.material3.TabRowDefaults.SecondaryIndicator(
                        Modifier.align(androidx.compose.ui.Alignment.TopStart).tabIndicatorOffset(sel),
                        height = indicatorH,
                        color = indicatorColor,
                    )
                }
            "stretch" -> Box(Modifier.tabIndicatorOffset(sel).fillMaxHeight().background(indicatorColor))
            else ->
                if (spec.indicatorFullWidth) {
                    androidx.compose.material3.TabRowDefaults.SecondaryIndicator(Modifier.tabIndicatorOffset(sel), height = indicatorH, color = indicatorColor)
                } else {
                    androidx.compose.material3.TabRowDefaults.PrimaryIndicator(Modifier.tabIndicatorOffset(sel), height = indicatorH, color = indicatorColor)
                }
        }
    }
    val customIndicator = t.containsKey("indicator") || spec.indicatorHeightDp > 0f || spec.indicatorFullWidth || spec.indicatorGravity.isNotEmpty()
    // tabIndicatorAnimationDuration/Mode have no setting on the Material3 rows, so they switch the row to the
    // positions-based indicator slot and AnimatedTabIndicator drives both edges itself.
    val ownAnim = spec.indicatorAnimDurationMs >= 0 || spec.indicatorAnimMode.isNotEmpty()
    val animIndicator: @Composable (List<androidx.compose.material3.TabPosition>) -> Unit = { positions ->
        AnimatedTabIndicator(
            positions = positions,
            selected = sel,
            height = indicatorH,
            color = indicatorColor,
            durationMs = if (spec.indicatorAnimDurationMs >= 0) spec.indicatorAnimDurationMs else 250,
            mode = spec.indicatorAnimMode,
            fullWidth = spec.indicatorFullWidth,
            gravity = spec.indicatorGravity,
        )
    }
    val container = t["container"] ?: androidx.compose.material3.TabRowDefaults.primaryContainerColor
    var tabMod: Modifier = Modifier
    if (spec.tabMinWidthDp > 0f) tabMod = tabMod.widthIn(min = spec.tabMinWidthDp.dp)
    if (spec.tabPadding != NativeSpec.Insets()) tabMod = tabMod.insets(spec.tabPadding)
    val selectedContent = t["selectedText"] ?: androidx.compose.material3.LocalContentColor.current
    val unselectedContent = t["text"] ?: t["selectedText"] ?: androidx.compose.material3.LocalContentColor.current
    val iconPad = (if (spec.iconPaddingDp > 0f) spec.iconPaddingDp else 8f).dp
    fun iconOf(i: Int): Boolean = i < spec.icons.size && spec.icons[i].isNotEmpty()
    fun tabIcon(name: String): NativeSpec.Image =
        NativeSpec.Image(
            drawableName = name,
            widthDp = 24f,
            heightDp = 24f,
            tintArgb = NativeMapper.color(spec.tints["icon"]),
            tintRef = NativeMapper.ref(spec.tints["icon"]),
        )

    // tabInlineLabel: the icon sits beside the label; otherwise it goes in the Tab icon slot above the label.
    val labelOf: @Composable (Int) -> Unit = { i ->
        if (iconOf(i) && spec.inlineLabel) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RenderImage(tabIcon(spec.icons[i]), Modifier)
                androidx.compose.foundation.layout.Spacer(Modifier.width(iconPad))
                Text(label(i))
            }
        } else {
            Text(label(i))
        }
    }
    fun tabIconSlot(i: Int): (@Composable () -> Unit)? =
        if (iconOf(i) && !spec.inlineLabel) {
            val icon: @Composable () -> Unit = { RenderImage(tabIcon(spec.icons[i]), Modifier) }
            icon
        } else {
            null
        }

    // Content for the hand-drawn tab (tabUnboundedRipple): the icon sits above the label, like the Tab icon slot.
    val tabBody: @Composable (Int) -> Unit = { i ->
        if (iconOf(i) && !spec.inlineLabel) {
            androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                RenderImage(tabIcon(spec.icons[i]), Modifier)
                Text(label(i))
            }
        } else {
            labelOf(i)
        }
    }
    val tabOf: @Composable (Int) -> Unit = { i ->
        if (spec.unboundedRipple) {
            MorphoTab(
                selected = isOn(i),
                onClick = { tap(i) },
                modifier = tabMod,
                selectedContentColor = selectedContent,
                unselectedContentColor = unselectedContent,
                rippleColor = t["ripple"],
            ) {
                tabBody(i)
            }
        } else {
            androidx.compose.material3.Tab(
                modifier = tabMod,
                selectedContentColor = selectedContent,
                unselectedContentColor = unselectedContent,
                selected = isOn(i),
                onClick = { tap(i) },
                text = { labelOf(i) },
                icon = tabIconSlot(i),
            )
        }
    }
    val content: @Composable () -> Unit = {
        if (spec.tabGravity == "center" && !spec.scrollable) {
            // tabGravity="center": the tabs pack in the middle, each carrying the indicator under the selected one.
            Row(modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                for (i in 0 until tabCount) {
                    androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        tabOf(i)
                        if (isOn(i)) Box(Modifier.height(indicatorH).fillMaxWidth().background(indicatorColor))
                    }
                }
            }
        } else {
            val tabs: @Composable () -> Unit = {
                for (i in 0 until tabCount) {
                    tabOf(i)
                }
            }
            if (spec.scrollable) {
                if (ownAnim) {
                    @Suppress("DEPRECATION") // PrimaryScrollableTabRow takes a TabIndicatorScope, which cannot hand an indicator the tab positions; the animated indicator needs them.
                    androidx.compose.material3.ScrollableTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, edgePadding = 16.dp, indicator = animIndicator, tabs = tabs)
                } else if (customIndicator) {
                    androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, edgePadding = 16.dp, indicator = indicator, tabs = tabs)
                } else {
                    androidx.compose.material3.PrimaryScrollableTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, edgePadding = 16.dp, tabs = tabs)
                }
            } else if (ownAnim) {
                @Suppress("DEPRECATION") // Same reason as the scrollable row above: the animated indicator needs the tab positions.
                androidx.compose.material3.TabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, indicator = animIndicator, tabs = tabs)
            } else if (customIndicator) {
                androidx.compose.material3.PrimaryTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, indicator = indicator, tabs = tabs)
            } else {
                androidx.compose.material3.PrimaryTabRow(selectedTabIndex = selected, modifier = modifier, containerColor = container, tabs = tabs)
            }
        }
    }
    val ripple = t["ripple"]
    if (ripple != null) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalRippleConfiguration provides androidx.compose.material3.RippleConfiguration(color = ripple),
        ) { content() }
    } else {
        content()
    }
}

@Composable
internal fun RenderDivider(
    spec: NativeSpec.Divider,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.HorizontalDivider(
        modifier = modifier.padding(start = spec.insetStartDp.dp, end = spec.insetEndDp.dp),
        thickness = spec.thicknessDp.dp,
        color = spec.colorArgb?.let { androidx.compose.ui.graphics.Color(it) } ?: androidx.compose.material3.DividerDefaults.color,
    )
}



/** NavigationRailView `expanded`: the wide rail, items with the label beside the icon (Material 1.14 expanded state). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedRail(
    count: Int,
    selected: Int,
    modifier: Modifier,
    itemModifier: Modifier,
    iconTint: androidx.compose.ui.graphics.Color,
    textTint: androidx.compose.ui.graphics.Color,
    indicatorColor: androidx.compose.ui.graphics.Color,
    icon: @Composable (Int) -> Unit,
    label: @Composable (Int) -> Unit,
    pick: (Int) -> Unit,
    breaks: Map<Int, DrawerBreak>,
    dividers: Boolean,
) {
    val state = androidx.compose.material3.rememberWideNavigationRailState(androidx.compose.material3.WideNavigationRailValue.Expanded)
    val colors =
        androidx.compose.material3.WideNavigationRailItemDefaults.colors(
            selectedIconColor = iconTint, unselectedIconColor = iconTint,
            selectedTextColorTopIconPosition = textTint, selectedTextColorStartIconPosition = textTint, unselectedTextColor = textTint,
            selectedIndicatorColor = indicatorColor,
        )
    androidx.compose.material3.WideNavigationRail(modifier = modifier, state = state) {
        (0 until count).forEach { i ->
            // Vendor NavigationBarDividerView (shown only in the expanded rail): 28dp insets, 8dp above and 3dp below, a 1dp outline-variant line.
            val br = breaks[i]
            if (dividers && br?.title != null && br.separator) {
                androidx.compose.material3.HorizontalDivider(
                    Modifier.padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 3.dp).testTag("rail-divider"),
                    thickness = 1.dp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                )
            }
            androidx.compose.material3.WideNavigationRailItem(
                railExpanded = true,
                modifier = itemModifier.testTag("nav-item-$i"),
                colors = colors,
                selected = i == selected,
                onClick = { pick(i) },
                icon = { icon(i) },
                label = { label(i) },
            )
        }
    }
}
