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
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
/** Items for list views, keyed by the list node's id. Provide it with CompositionLocalProvider around MorphoNative. */
public val LocalMorphoLists: androidx.compose.runtime.ProvidableCompositionLocal<Map<String, List<Map<String, Any?>>>> =
    androidx.compose.runtime.compositionLocalOf { emptyMap() }

private fun parts(g: String) = g.split('|').map { it.trim() }.toSet()
@com.morpho.annot.MorphoInternalApi public fun hAlign(g: String): androidx.compose.ui.Alignment.Horizontal = parts(g).let {
    when {
        "center_horizontal" in it || "center" in it -> androidx.compose.ui.Alignment.CenterHorizontally
        "end" in it -> androidx.compose.ui.Alignment.End
        "right" in it -> androidx.compose.ui.AbsoluteAlignment.Right
        "left" in it -> androidx.compose.ui.AbsoluteAlignment.Left
        else -> androidx.compose.ui.Alignment.Start
    }
}
@com.morpho.annot.MorphoInternalApi public fun vAlign(g: String): androidx.compose.ui.Alignment.Vertical = parts(g).let {
    when {
        "center_vertical" in it || "center" in it -> androidx.compose.ui.Alignment.CenterVertically
        "bottom" in it -> androidx.compose.ui.Alignment.Bottom
        else -> androidx.compose.ui.Alignment.Top
    }
}
@com.morpho.annot.MorphoInternalApi public fun vArrangement(g: String): androidx.compose.foundation.layout.Arrangement.Vertical = parts(g).let {
    when {
        "center_vertical" in it || "center" in it -> androidx.compose.foundation.layout.Arrangement.Center
        "bottom" in it -> androidx.compose.foundation.layout.Arrangement.Bottom
        else -> androidx.compose.foundation.layout.Arrangement.Top
    }
}
@com.morpho.annot.MorphoInternalApi public fun hArrangement(g: String): androidx.compose.foundation.layout.Arrangement.Horizontal = parts(g).let {
    when {
        "center_horizontal" in it || "center" in it -> androidx.compose.foundation.layout.Arrangement.Center
        "end" in it -> androidx.compose.foundation.layout.Arrangement.End
        "right" in it -> androidx.compose.foundation.layout.Arrangement.Absolute.Right
        "left" in it -> androidx.compose.foundation.layout.Arrangement.Absolute.Left
        else -> androidx.compose.foundation.layout.Arrangement.Start
    }
}
@com.morpho.annot.MorphoInternalApi public fun boxAlign(g: String): androidx.compose.ui.Alignment = parts(g).let {
    // h: 0 start, 1 center, 2 end (logical); 3 absolute left, 4 absolute right
    val h = when {
        "center_horizontal" in it || "center" in it -> 1
        "end" in it -> 2
        "right" in it -> 4
        "left" in it -> 3
        else -> 0
    }
    val v = when { "center_vertical" in it || "center" in it -> 1; "bottom" in it -> 2; else -> 0 }
    androidx.compose.ui.Alignment.Companion.let { a ->
        val abs = androidx.compose.ui.AbsoluteAlignment
        when (h) {
            3 -> when (v) { 0 -> abs.TopLeft; 1 -> abs.CenterLeft; else -> abs.BottomLeft }
            4 -> when (v) { 0 -> abs.TopRight; 1 -> abs.CenterRight; else -> abs.BottomRight }
            else -> when (v * 3 + h) {
                0 -> a.TopStart; 1 -> a.TopCenter; 2 -> a.TopEnd
                3 -> a.CenterStart; 4 -> a.Center; 5 -> a.CenterEnd
                6 -> a.BottomStart; 7 -> a.BottomCenter; else -> a.BottomEnd
            }
        }
    }
}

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
        is NativeSpec.Column -> Column(
            m,
            verticalArrangement = vArrangement(spec.gravity),
            horizontalAlignment = hAlign(spec.gravity)
        ) {
            spec.children.forEach { c -> MorphoNative(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
        }
        is NativeSpec.Row -> Row(
            m,
            horizontalArrangement = hArrangement(spec.gravity),
            verticalAlignment = vAlign(spec.gravity)
        ) {
            spec.children.forEach { c -> MorphoNative(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
        }
        is NativeSpec.Styled -> {
            val st = spec.style
            var sm = modifier
            // Alpha must come first: a modifier only affects what is drawn after it in the chain.
            if (st.alpha != 1f || st.visibility == NativeSpec.Visibility.INVISIBLE) {
                sm = sm.alpha(if (st.visibility == NativeSpec.Visibility.INVISIBLE) 0f else st.alpha)
            }
            if (st.marginDp > 0f) sm = sm.padding(st.marginDp.dp)
            if (st.margin != NativeSpec.Insets()) sm = sm.insets(st.margin)
            if (st.fillWidth) sm = sm.fillMaxWidth() else if (st.widthDp > 0f) sm = sm.width(st.widthDp.dp)
            if (st.fillHeight) sm = sm.fillMaxHeight() else if (st.heightDp > 0f) sm = sm.height(st.heightDp.dp)
            val shape = if (st.cornerDp > 0f) androidx.compose.foundation.shape.RoundedCornerShape(st.cornerDp.dp)
                else androidx.compose.ui.graphics.RectangleShape
            if (st.elevationDp > 0f) sm = sm.shadow(st.elevationDp.dp, shape)
            var pressed = false
            var focused = false
            if (st.stateBackgrounds.containsKey("pressed")) {
                val down = remember { androidx.compose.runtime.mutableStateOf(false) }
                pressed = down.value
                sm = sm.pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        down.value = true
                        waitForUpOrCancellation()
                        down.value = false
                    }
                }
            }
            if (st.stateBackgrounds.containsKey("focused")) {
                val foc = remember { androidx.compose.runtime.mutableStateOf(false) }
                focused = foc.value
                sm = sm.onFocusChanged { foc.value = it.isFocused }.focusable()
            }
            val active = buildSet { addAll(st.staticStates); if (pressed) add("pressed"); if (focused) add("focused") }
            val fill = StateSelector.pick(st.backgroundArgb, st.stateBackgrounds, active)
            if (st.gradient != null && fill == st.backgroundArgb) {
                val rad = Math.toRadians(st.gradient.angle.toDouble())
                val dx = Math.cos(rad).toFloat(); val dy = Math.sin(rad).toFloat()
                sm = sm.background(
                    object : androidx.compose.ui.graphics.ShaderBrush() {
                        override fun createShader(size: androidx.compose.ui.geometry.Size) =
                            androidx.compose.ui.graphics.LinearGradientShader(
                                androidx.compose.ui.geometry.Offset(size.width / 2f * (1 - dx), size.height / 2f * (1 - dy)),
                                androidx.compose.ui.geometry.Offset(size.width / 2f * (1 + dx), size.height / 2f * (1 + dy)),
                                st.gradient.colors.map { Color(it) }
                            )
                    }, shape
                )
            } else if (fill != null) sm = sm.background(Color(fill), shape)
            if (st.strokeArgb != null && st.strokeDp > 0f) sm = sm.border(st.strokeDp.dp, Color(st.strokeArgb), shape)
            if (st.padding != NativeSpec.Insets()) sm = sm.insets(st.padding)
            if (st.direction == NativeSpec.Direction.INHERIT) MorphoNative(spec.child, sm, onAction)
            else androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides
                    if (st.direction == NativeSpec.Direction.RTL) androidx.compose.ui.unit.LayoutDirection.Rtl
                    else androidx.compose.ui.unit.LayoutDirection.Ltr
            ) { MorphoNative(spec.child, sm, onAction) }
        }
        is NativeSpec.ConstraintBox -> {
            val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
            val density = androidx.compose.ui.platform.LocalDensity.current.density
            val rules = remember(spec, rtl, density) {
                spec.children.map { ConstraintRules.resolve(it.id, it.constraints, rtl, it.matchWidth, it.matchHeight, it.kind, density) }
            }
            androidx.compose.ui.layout.Layout(
                content = { spec.children.forEach { MorphoNative(it.spec, Modifier, onAction) } },
                modifier = m
            ) { measurables, constraints ->
                val parentW = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
                val parentH = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
                val cache = arrayOfNulls<androidx.compose.ui.layout.Placeable>(measurables.size)
                val placed = ConstraintSolver.solve(rules, parentW, parentH, baselineOf = { i ->
                    cache[i]?.get(androidx.compose.ui.layout.FirstBaseline)?.takeIf { it != androidx.compose.ui.layout.AlignmentLine.Unspecified } ?: -1
                }) { i, ew, eh ->
                    val c = androidx.compose.ui.unit.Constraints(
                        minWidth = ew ?: 0, maxWidth = ew ?: parentW.coerceAtLeast(0),
                        minHeight = eh ?: 0, maxHeight = eh ?: parentH.coerceAtLeast(0)
                    )
                    val pl = measurables[i].measure(c)
                    cache[i] = pl
                    pl.width to pl.height
                }
                layout(parentW, parentH) {
                    placed.forEachIndexed { i, p -> cache[i]?.place(p.x, p.y) }
                }
            }
        }
        is NativeSpec.ItemList -> {
            val items = LocalMorphoLists.current[spec.listId].orEmpty()
            val tpl = spec.template
            val itemContent: @Composable (Map<String, Any?>) -> Unit = { item ->
                if (tpl != null) {
                    val itemSpec = remember(tpl, item) { NativeMapper.map(NativeItemBinder.bind(tpl, item)) }
                    MorphoNative(itemSpec, Modifier, onAction)
                }
            }
            val data = if (spec.reverse) items.asReversed() else items
            val keyOf = remember(data) { stableItemKeys(data) }
            when {
                spec.kind == NativeSpec.ListKind.GRID && spec.vertical ->
                    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(spec.spans), modifier = m
                    ) { items(data.size, key = keyOf) { itemContent(data[it]) } }
                spec.kind == NativeSpec.ListKind.GRID ->
                    androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(
                        rows = androidx.compose.foundation.lazy.grid.GridCells.Fixed(spec.spans), modifier = m
                    ) { items(data.size, key = keyOf) { itemContent(data[it]) } }
                spec.vertical -> androidx.compose.foundation.lazy.LazyColumn(m) { items(data.size, key = keyOf) { itemContent(data[it]) } }
                else -> androidx.compose.foundation.lazy.LazyRow(m) { items(data.size, key = keyOf) { itemContent(data[it]) } }
            }
        }
        is NativeSpec.WebView -> {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx -> android.webkit.WebView(ctx).apply { if (spec.url.isNotEmpty()) loadUrl(spec.url) } },
                update = { w -> if (spec.url.isNotEmpty() && w.url != spec.url) w.loadUrl(spec.url) },
                modifier = m
            )
        }
        is NativeSpec.Chip -> androidx.compose.material3.AssistChip(
            onClick = { spec.action?.let(onAction) }, label = { Text(spec.text) }, modifier = m
        )
        is NativeSpec.Fab ->
            if (spec.text.isEmpty()) androidx.compose.material3.FloatingActionButton(onClick = { spec.action?.let(onAction) }, modifier = m) {
                Text("+")
            } else androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { spec.action?.let(onAction) }, modifier = m
            ) { Text(spec.text) }
        is NativeSpec.HScroll -> Box(m.horizontalScroll(rememberScrollState())) { MorphoNative(spec.child, Modifier, onAction) }
        is NativeSpec.Progress ->
            if (spec.indeterminate) androidx.compose.material3.CircularProgressIndicator(modifier = m)
            else androidx.compose.material3.LinearProgressIndicator(progress = { spec.fraction }, modifier = m)
        is NativeSpec.AppBar -> androidx.compose.material3.Surface(m, tonalElevation = if (spec.bottom) 3.dp else 0.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (spec.title.isNotEmpty()) Text(spec.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                    spec.subtitle?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
                }
                spec.items.forEach { item ->
                    androidx.compose.material3.TextButton(onClick = { spec.action?.let { a -> onAction("$a:$item") } }) { Text(item) }
                }
            }
        }
        is NativeSpec.RadioButton -> Row(m, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            var selected by remember(spec) { mutableStateOf(spec.checked) }
            androidx.compose.material3.RadioButton(
                selected = selected,
                onClick = { selected = true; spec.action?.let { a -> onAction("$a:true") } }
            )
            if (spec.text.isNotEmpty()) Text(spec.text)
        }
        is NativeSpec.Box -> Box(m, contentAlignment = boxAlign(spec.gravity)) { spec.children.forEach { MorphoNative(it, Modifier, onAction) } }
        is NativeSpec.Scroll -> Box(m.verticalScroll(rememberScrollState())) { MorphoNative(spec.child, Modifier, onAction) }
        is NativeSpec.Text -> Text(
            text = spec.text,
            modifier = m,
            color = spec.colorArgb?.let { Color(it) } ?: Color.Unspecified,
            fontSize = spec.sizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontWeight = if (spec.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
            fontStyle = if (spec.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
            maxLines = if (spec.maxLines > 0) spec.maxLines else Int.MAX_VALUE,
            textAlign = textAlignFor(spec.gravity)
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
                label = spec.hint?.let { hint -> { Text(hint) } },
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

/** Logical start/end follow the layout direction; left/right are absolute. */
@com.morpho.annot.MorphoInternalApi public fun textAlignFor(g: String): androidx.compose.ui.text.style.TextAlign? = parts(g).let {
    when {
        "center_horizontal" in it || "center" in it -> androidx.compose.ui.text.style.TextAlign.Center
        "end" in it -> androidx.compose.ui.text.style.TextAlign.End
        "right" in it -> androidx.compose.ui.text.style.TextAlign.Right
        "left" in it -> androidx.compose.ui.text.style.TextAlign.Left
        "start" in it -> androidx.compose.ui.text.style.TextAlign.Start
        else -> null
    }
}

/** Absolute left/right plus logical start/end padding; start/end flip in RTL. */
private fun Modifier.insets(i: NativeSpec.Insets): Modifier =
    this.absolutePadding(i.left.dp, i.top.dp, i.right.dp, i.bottom.dp).padding(start = i.start.dp, end = i.end.dp)


/**
 * Stable keys for lazy list items: an item's `id` field, so reordering or inserting keeps each row's state.
 * Returns null (index keys) unless every item has a distinct, non-blank id, because a duplicate key crashes Compose.
 */
@com.morpho.annot.MorphoInternalApi public fun stableItemKeys(data: List<Map<String, Any?>>): ((Int) -> Any)? {
    if (data.isEmpty()) return null
    val ids = ArrayList<String>(data.size)
    val seen = HashSet<String>(data.size * 2)
    for (item in data) {
        val id = item["id"]?.toString()?.takeIf { it.isNotBlank() } ?: return null
        if (!seen.add(id)) return null
        ids.add(id)
    }
    return { index -> ids[index] }
}
