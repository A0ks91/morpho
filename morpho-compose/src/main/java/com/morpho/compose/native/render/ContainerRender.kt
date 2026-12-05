package com.morpho.compose.nativeui

import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** One child slot in a LayoutTransition container: content-keyed so a child that left can play its exit animation. */
@com.morpho.annot.MorphoInternalApi public class TransitionChild(
    public val key: Int,
    public val spec: NativeSpec,
    public val visible: androidx.compose.animation.core.MutableTransitionState<Boolean>,
)

/** Content key: the spec's identity plus its occurrence index among equal siblings, so removing one sibling shifts no other key. */
private fun transitionKeys(children: List<NativeSpec>): List<Int> {
    val seen = HashMap<NativeSpec, Int>()
    return children.map { c ->
        val k = seen[c] ?: 0
        seen[c] = k + 1
        c.hashCode() * 31 + k
    }
}

/**
 * The slot list for [children] given the current one: a slot whose key is still there keeps its visibility state, a new
 * key gets a slot that fades in, and a slot whose key is gone keeps its old index with its exit animation running.
 *
 * The slot for a key is found through a map built once, so the work is linear in the number of children; the previous
 * version searched the current list for every child, which is quadratic and re-hashed whole specs while doing it.
 */
@com.morpho.annot.MorphoInternalApi public fun syncTransitionChildren(
    current: List<TransitionChild>,
    children: List<NativeSpec>,
): List<TransitionChild> {
    val keys = transitionKeys(children)
    val unmatched = HashMap<Int, TransitionChild>(current.size)
    for (slot in current) unmatched[slot.key] = slot
    val next = ArrayList<TransitionChild>(children.size + current.size)
    for (i in keys.indices) {
        val key = keys[i]
        val spec = children[i]
        val kept = unmatched.remove(key)
        next.add(
            if (kept != null) {
                TransitionChild(key, spec, kept.visible)
            } else {
                TransitionChild(key, spec, androidx.compose.animation.core.MutableTransitionState(false).apply { targetState = true })
            },
        )
    }
    current.forEachIndexed { oldIdx, slot ->
        // Anything still unmatched has left the container: it keeps its old position and plays its exit animation there.
        if (unmatched.containsKey(slot.key)) {
            slot.visible.targetState = false
            next.add(minOf(oldIdx, next.size), slot)
        }
    }
    return next
}

/**
 * `android:animateLayoutChanges` on a linear container: children appear, disappear and shift the way Android's
 * LayoutTransition plays them - an arriving child fades in while it expands, a leaving child fades out while it
 * shrinks, and the siblings follow the animating child's size. The first composition draws everything at once
 * (Android plays no transition for the first layout).
 */
@Composable
internal fun TransitionChildren(
    children: List<NativeSpec>,
    vertical: Boolean,
    childModifier: (Int, NativeSpec) -> Modifier,
    onAction: (String) -> Unit,
) {
    val rendered =
        androidx.compose.runtime.remember {
            val keys = transitionKeys(children)
            androidx.compose.runtime.mutableStateListOf<TransitionChild>().also { list ->
                children.forEachIndexed { i, c -> list.add(TransitionChild(keys[i], c, androidx.compose.animation.core.MutableTransitionState(true))) }
            }
        }
    androidx.compose.runtime.LaunchedEffect(children) {
        val next = syncTransitionChildren(rendered, children)
        rendered.clear()
        rendered.addAll(next)
    }
    rendered.forEachIndexed { i, slot ->
        androidx.compose.runtime.key(slot.key) {
            androidx.compose.animation.AnimatedVisibility(
                visibleState = slot.visible,
                modifier = childModifier(i, slot.spec),
                enter =
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(300)) +
                        if (vertical) androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(300)) else androidx.compose.animation.expandHorizontally(androidx.compose.animation.core.tween(300)),
                exit =
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(300)) +
                        if (vertical) androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(300)) else androidx.compose.animation.shrinkHorizontally(androidx.compose.animation.core.tween(300)),
            ) {
                if (!slot.visible.targetState && slot.visible.isIdle) androidx.compose.runtime.SideEffect { rendered.remove(slot) }
                RenderSpec(slot.spec, Modifier, onAction)
            }
        }
    }
}

@Composable
internal fun RenderColumn(
    spec: NativeSpec.Column,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.statusBarForegroundArgb != null) {
        // AppBarLayout statusBarForeground: a band over the bar's status-bar area.
        Box {
            RenderColumn(spec.copy(statusBarForegroundArgb = null), modifier, onAction)
            StatusBarBand(spec.statusBarForegroundArgb, "appbar-status-bar-foreground")
        }
        return
    }
    if (spec.measureWithLargestChild && spec.dividers == null && spec.layoutAnimationRef.isEmpty() && spec.children.any { weightOf(it) != null }) {
        LargestChildColumn(spec, modifier, onAction)
        return
    }
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    Column(
        if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier,
        verticalArrangement = vArrangement(spec.gravity),
        horizontalAlignment = hAlign(spec.gravity),
    ) {
        val dv = spec.dividers
        if (dv != null && "beginning" in dv.sides) LinearDividerLine(dv, true)
        if (spec.animateLayoutChanges && dv == null && layoutAnim == null) {
            TransitionChildren(spec.children, vertical = true, childModifier = { _, c -> weightOf(c)?.let { Modifier.weight(it) } ?: Modifier }, onAction = onAction)
        } else {
            spec.children.forEachIndexed { i, c ->
                val w = weightOf(c)?.let { Modifier.weight(it) } ?: Modifier
                if (layoutAnim != null) {
                    LayoutAnimatedChild(i, spec.children.size, layoutAnim, animParentSize, w) { RenderSpec(c, Modifier, onAction) }
                } else {
                    // A scroll-out search bar (SearchBar defaultScrollFlagsEnabled on an AppBarLayout child) slides out
                    // of the coordinator's top with the content scroll; the coordinator owns the offset. Applied at the
                    // child slot so a Styled wrap (background, border) slides with the field, like Android's view offset.
                    val slide = if (isScrollOutBar(c)) LocalScrollOut.current else null
                    val cm =
                        if (slide != null) {
                            w.then(Modifier.onSizeChanged { slide.maxPx = it.height.toFloat() }.graphicsLayer { translationY = slide.offsetPx })
                        } else {
                            w
                        }
                    RenderSpec(c, cm, onAction)
                }
                if (dv != null && ((i < spec.children.lastIndex && "middle" in dv.sides) || (i == spec.children.lastIndex && "end" in dv.sides))) LinearDividerLine(dv, true)
            }
        }
    }
}

@Composable
internal fun RenderRow(
    spec: NativeSpec.Row,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.statusBarForegroundArgb != null) {
        // AppBarLayout statusBarForeground: a band over the bar's status-bar area.
        Box {
            RenderRow(spec.copy(statusBarForegroundArgb = null), modifier, onAction)
            StatusBarBand(spec.statusBarForegroundArgb, "appbar-status-bar-foreground")
        }
        return
    }
    if (spec.overflowMode == "menu") {
        RowOverflow(spec, modifier, onAction)
        return
    }
    if (spec.measureWithLargestChild && spec.dividers == null && spec.layoutAnimationRef.isEmpty() && spec.children.any { weightOf(it) != null }) {
        LargestChildRow(spec, modifier, onAction)
        return
    }
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    Row(
        if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier,
        horizontalArrangement = hArrangement(spec.gravity),
        verticalAlignment = vAlign(spec.gravity),
    ) {
        val dv = spec.dividers
        // Android baseline-aligns a horizontal LinearLayout's text children unless the gravity pins them vertically.
        val alignBaseline = spec.baselineAligned && vAlign(spec.gravity) == androidx.compose.ui.Alignment.Top
        if (dv != null && "beginning" in dv.sides) LinearDividerLine(dv, false)
        if (spec.animateLayoutChanges && dv == null && layoutAnim == null) {
            TransitionChildren(spec.children, vertical = false, childModifier = { _, c -> weightOf(c)?.let { Modifier.weight(it) } ?: Modifier }, onAction = onAction)
        } else {
            spec.children.forEachIndexed { i, c ->
                val w = weightOf(c)?.let { Modifier.weight(it) } ?: Modifier
                // alignByBaseline asks the child for its first baseline; only text cores provide one.
                val wm = if (alignBaseline && c is NativeSpec.Text) w.then(Modifier.alignByBaseline()) else w
                if (layoutAnim != null) {
                    LayoutAnimatedChild(i, spec.children.size, layoutAnim, animParentSize, wm) { RenderSpec(c, Modifier, onAction) }
                } else {
                    RenderSpec(c, wm, onAction)
                }
                if (dv != null && ((i < spec.children.lastIndex && "middle" in dv.sides) || (i == spec.children.lastIndex && "end" in dv.sides))) LinearDividerLine(dv, false)
            }
        }
    }
}

private fun flexMainH(justify: String, reversed: Boolean): androidx.compose.foundation.layout.Arrangement.Horizontal =
    when (justify) {
        "flex_end" -> if (reversed) androidx.compose.foundation.layout.Arrangement.Start else androidx.compose.foundation.layout.Arrangement.End
        "center" -> androidx.compose.foundation.layout.Arrangement.Center
        "space_between" -> androidx.compose.foundation.layout.Arrangement.SpaceBetween
        "space_around" -> androidx.compose.foundation.layout.Arrangement.SpaceAround
        "space_evenly" -> androidx.compose.foundation.layout.Arrangement.SpaceEvenly
        else -> if (reversed) androidx.compose.foundation.layout.Arrangement.End else androidx.compose.foundation.layout.Arrangement.Start
    }

private fun flexMainV(justify: String, reversed: Boolean): androidx.compose.foundation.layout.Arrangement.Vertical =
    when (justify) {
        "flex_end" -> if (reversed) androidx.compose.foundation.layout.Arrangement.Top else androidx.compose.foundation.layout.Arrangement.Bottom
        "center" -> androidx.compose.foundation.layout.Arrangement.Center
        "space_between" -> androidx.compose.foundation.layout.Arrangement.SpaceBetween
        "space_around" -> androidx.compose.foundation.layout.Arrangement.SpaceAround
        "space_evenly" -> androidx.compose.foundation.layout.Arrangement.SpaceEvenly
        else -> if (reversed) androidx.compose.foundation.layout.Arrangement.Bottom else androidx.compose.foundation.layout.Arrangement.Top
    }

private fun flexLinesV(alignContent: String): androidx.compose.foundation.layout.Arrangement.Vertical =
    when (alignContent) {
        "flex_end" -> androidx.compose.foundation.layout.Arrangement.Bottom
        "center" -> androidx.compose.foundation.layout.Arrangement.Center
        "space_between" -> androidx.compose.foundation.layout.Arrangement.SpaceBetween
        "space_around" -> androidx.compose.foundation.layout.Arrangement.SpaceAround
        "space_evenly" -> androidx.compose.foundation.layout.Arrangement.SpaceEvenly
        else -> androidx.compose.foundation.layout.Arrangement.Top
    }

private fun flexLinesH(alignContent: String): androidx.compose.foundation.layout.Arrangement.Horizontal =
    when (alignContent) {
        "flex_end" -> androidx.compose.foundation.layout.Arrangement.End
        "center" -> androidx.compose.foundation.layout.Arrangement.Center
        "space_between" -> androidx.compose.foundation.layout.Arrangement.SpaceBetween
        "space_around" -> androidx.compose.foundation.layout.Arrangement.SpaceAround
        "space_evenly" -> androidx.compose.foundation.layout.Arrangement.SpaceEvenly
        else -> androidx.compose.foundation.layout.Arrangement.Start
    }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun RenderFlex(
    spec: NativeSpec.Flex,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val horizontal = spec.direction != "column" && spec.direction != "column_reverse"
    val reversed = spec.direction.endsWith("_reverse")
    // layout_order: ascending wins; ties keep the document order (sortedBy is stable). A reverse direction mirrors the result.
    // Remembered: sorting on every recomposition re-allocated the index list for a flex container that had not changed.
    val sorted =
        remember(spec) { spec.children.indices.sortedBy { spec.orders.getOrElse(it) { 0 } } }
    val idx = remember(sorted, reversed) { if (reversed) sorted.asReversed() else sorted }
    fun grow(i: Int) = spec.grows.getOrElse(i) { 0f }
    fun basis(i: Int) = spec.basisPercents.getOrElse(i) { -1f }
    fun align(i: Int) = spec.alignSelfs.getOrElse(i) { "" }.takeIf { it.isNotEmpty() && it != "auto" } ?: spec.alignItems
    if (spec.wrap == "wrap_reverse" || spec.shrinks.any { it >= 0f }) {
        FlexLayoutBox(spec, horizontal, reversed, sorted, modifier, onAction)
    } else if (spec.wrap == "nowrap") {
        if (horizontal) {
            Row(modifier, horizontalArrangement = flexMainH(spec.justify, reversed), verticalAlignment = when (spec.alignItems) { "flex_end" -> androidx.compose.ui.Alignment.Bottom; "center" -> androidx.compose.ui.Alignment.CenterVertically; else -> androidx.compose.ui.Alignment.Top }) {
                idx.forEach { i ->
                    var m: Modifier = Modifier
                    if (grow(i) > 0f) m = m.weight(grow(i))
                    if (basis(i) >= 0f) m = m.fillMaxWidth(basis(i).coerceAtMost(1f))
                    RenderSpec(spec.children[i], m, onAction)
                }
            }
        } else {
            Column(modifier, verticalArrangement = flexMainV(spec.justify, reversed), horizontalAlignment = when (spec.alignItems) { "flex_end" -> androidx.compose.ui.Alignment.End; "center" -> androidx.compose.ui.Alignment.CenterHorizontally; else -> androidx.compose.ui.Alignment.Start }) {
                idx.forEach { i ->
                    var m: Modifier = Modifier
                    if (grow(i) > 0f) m = m.weight(grow(i))
                    if (basis(i) >= 0f) m = m.fillMaxHeight(basis(i).coerceAtMost(1f))
                    RenderSpec(spec.children[i], m, onAction)
                }
            }
        }
    } else if (horizontal) {
        androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = flexMainH(spec.justify, reversed), verticalArrangement = flexLinesV(spec.alignContent)) {
            idx.forEach { i ->
                var m: Modifier = Modifier
                if (grow(i) > 0f) m = m.weight(grow(i))
                if (basis(i) >= 0f) m = m.fillMaxWidth(basis(i).coerceAtMost(1f))
                m =
                    m.then(
                        when (align(i)) {
                            "stretch" -> Modifier.fillMaxRowHeight(1f)
                            "center" -> Modifier.align(androidx.compose.ui.Alignment.CenterVertically)
                            "flex_end" -> Modifier.align(androidx.compose.ui.Alignment.Bottom)
                            else -> Modifier
                        },
                    )
                RenderSpec(spec.children[i], m, onAction)
            }
        }
    } else {
        androidx.compose.foundation.layout.FlowColumn(modifier, verticalArrangement = flexMainV(spec.justify, reversed), horizontalArrangement = flexLinesH(spec.alignContent)) {
            idx.forEach { i ->
                var m: Modifier = Modifier
                if (grow(i) > 0f) m = m.weight(grow(i))
                if (basis(i) >= 0f) m = m.fillMaxHeight(basis(i).coerceAtMost(1f))
                m =
                    m.then(
                        when (align(i)) {
                            "stretch" -> Modifier.fillMaxColumnWidth(1f)
                            "center" -> Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally)
                            "flex_end" -> Modifier.align(androidx.compose.ui.Alignment.End)
                            else -> Modifier
                        },
                    )
                RenderSpec(spec.children[i], m, onAction)
            }
        }
    }
}

@Composable
internal fun RenderConstraintBox(
    spec: NativeSpec.ConstraintBox,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val rules =
        remember(spec, rtl, density) {
            spec.children.map { ConstraintRules.resolve(it.id, it.constraints, rtl, it.matchWidth, it.matchHeight, it.kind, density) }
        }
    androidx.compose.ui.layout.Layout(
        content = { spec.children.forEach { RenderSpec(it.spec, Modifier, onAction) } },
        modifier = modifier,
    ) { measurables, constraints ->
        val parentW = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val parentH = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val cache = arrayOfNulls<androidx.compose.ui.layout.Placeable>(measurables.size)
        val placed =
            ConstraintSolver.solve(rules, parentW, parentH, baselineOf = { i ->
                cache[i]?.get(androidx.compose.ui.layout.FirstBaseline)?.takeIf {
                    it !=
                        androidx.compose.ui.layout.AlignmentLine.Unspecified
                }
                    ?: -1
            }) { i, ew, eh ->
                val c =
                    androidx.compose.ui.unit.Constraints(
                        minWidth = ew ?: 0,
                        maxWidth = ew ?: if (constraints.hasBoundedWidth) parentW.coerceAtLeast(0) else androidx.compose.ui.unit.Constraints.Infinity,
                        minHeight = eh ?: 0,
                        maxHeight = eh ?: if (constraints.hasBoundedHeight) parentH.coerceAtLeast(0) else androidx.compose.ui.unit.Constraints.Infinity,
                    )
                val pl = measurables[i].measure(c)
                cache[i] = pl
                pl.width to pl.height
            }
        // With no bound (inside a scroll, or wrap_content) the box takes the extent of what was placed, not zero.
        val outW = if (constraints.hasBoundedWidth) parentW else placed.maxOfOrNull { it.x + it.w }?.coerceIn(constraints.minWidth, constraints.maxWidth) ?: parentW
        val outH = if (constraints.hasBoundedHeight) parentH else placed.maxOfOrNull { it.y + it.h }?.coerceIn(constraints.minHeight, constraints.maxHeight) ?: parentH
        layout(outW, outH) {
            placed.forEachIndexed { i, p -> cache[i]?.place(p.x, p.y) }
        }
    }
}

/**
 * `onScrollChanged` for a list: the scroll offset in px, estimated the way RecyclerView.computeVerticalScrollOffset
 * does (the first visible item's index times the average visible item size, plus how far that item is scrolled past).
 * A list never scrolls its own View, so the platform's own onScrollChanged reports zero for it; this is what a scroll
 * listener computes from the visible children instead.
 */
@com.morpho.annot.MorphoInternalApi
public fun listScrollPx(
    firstIndex: Int,
    firstOffset: Int,
    avgItemSize: Int,
): Int {
    val off = firstOffset.coerceAtLeast(0)
    return if (firstIndex <= 0) off else off + firstIndex * avgItemSize.coerceAtLeast(0)
}

/** Fires [action] with `:0,<px>` (or `:<px>,0` in a horizontal list) each time the list's scroll offset changes. */
@Composable
private fun ReportListScroll(
    action: String?,
    horizontal: Boolean,
    onAction: (String) -> Unit,
    snapshot: () -> Triple<Int, Int, Int>,
) {
    if (action == null) return
    androidx.compose.runtime.LaunchedEffect(action) {
        var last = -1
        androidx.compose.runtime.snapshotFlow { snapshot() }.collect { (index, offset, avg) ->
            val px = listScrollPx(index, offset, avg)
            if (px != last) {
                val moved = last >= 0
                last = px
                if (moved) onAction(if (horizontal) "$action:$px,0" else "$action:0,$px")
            }
        }
    }
}

@Composable
internal fun RenderItemList(
    spec: NativeSpec.ItemList,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val items = LocalMorphoLists.current[spec.listId].orEmpty()
    val tpl = spec.template
    val mapper = LocalNativeSpecMapper.current
    val itemContent: @Composable (Map<String, Any?>) -> Unit = { item ->
        if (tpl != null) {
            val itemSpec = remember(tpl, item, mapper) { mapper.map(NativeItemBinder.bind(tpl, item)) }
            RenderSpec(itemSpec, Modifier, onAction)
        }
    }
    // choiceMode (ListView/GridView): single keeps at most one checked row, multiple toggles rows; a checked row
    // shows the platform-style check mark at its end. multipleModal is Morpho's own selection mode: a long press
    // starts it (checking that row, like the platform's action mode), taps toggle rows, and a top bar with the
    // count and a Done button leaves it - the platform bar is the window's action mode, so Morpho draws its own.
    // The checked set is reported through LocalMorphoChoiceChecks after every change (the host-side equivalent of
    // the platform's getCheckedItemPositions, which is a pull API on the view), and each row tap fires the list's
    // onItemClick action with the row index, like the platform listener.
    val checkedRows = remember(spec.listId, spec.choiceMode) { androidx.compose.runtime.mutableStateOf(setOf<Int>()) }
    var modalSelecting by remember(spec.listId, spec.choiceMode) { androidx.compose.runtime.mutableStateOf(false) }
    val choiceBridge = LocalMorphoChoiceChecks.current
    val rowContent: @Composable (Int, Map<String, Any?>) -> Unit = { i, item ->
        if (spec.choiceMode != "single" && spec.choiceMode != "multiple" && spec.choiceMode != "multiplemodal") {
            itemContent(item)
        } else {
            val on = i in checkedRows.value
            val selecting = spec.choiceMode != "multiplemodal" || modalSelecting
            Box(
                Modifier.combinedClickable(
                    onClick = {
                        spec.action?.let { onAction("$it:$i") }
                        if (selecting) {
                            checkedRows.value =
                                if (spec.choiceMode == "single") {
                                    if (on) emptySet() else setOf(i)
                                } else {
                                    if (on) checkedRows.value - i else checkedRows.value + i
                                }
                            choiceBridge?.invoke(spec.listId, checkedRows.value)
                        }
                    },
                    onLongClick =
                        if (spec.choiceMode == "multiplemodal" && !modalSelecting) {
                            {
                                modalSelecting = true
                                checkedRows.value = checkedRows.value + i
                                choiceBridge?.invoke(spec.listId, checkedRows.value)
                            }
                        } else {
                            null
                        },
                ).testTag("choice-row-$i"),
            ) {
                itemContent(item)
                // Checked rows stay marked after Done leaves the selection mode, like the platform keeping its
                // checked items when the action mode finishes; they just cannot change outside it.
                if (on) androidx.compose.material3.Text("\u2713", Modifier.align(androidx.compose.ui.Alignment.CenterEnd).padding(end = 8.dp).testTag("choice-check-$i"), color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
            }
        }
    }
    val data = if (spec.reverse) items.asReversed() else items
    val keyOf = remember(data) { stableItemKeys(data) }
    // clipToPadding=false: the padding is content padding, so it scrolls away with the items.
    val cp = if (!spec.clipToPadding && spec.paddingDp > 0f) androidx.compose.foundation.layout.PaddingValues(spec.paddingDp.dp) else androidx.compose.foundation.layout.PaddingValues()
    Box {
    when {
        spec.kind == NativeSpec.ListKind.GRID && spec.vertical ->
            run {
                val st = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                ReportListScroll(spec.scrollAction, false, onAction) {
                    val v = st.layoutInfo.visibleItemsInfo
                    Triple(v.firstOrNull()?.index ?: 0, st.firstVisibleItemScrollOffset, if (v.isEmpty()) 0 else v.sumOf { it.size.height } / v.size)
                }
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns =
                    if (spec.columnWidthDp > 0f && spec.stretchMode != "columnWidth") {
                        GridViewStretchCells(spec.columnWidthDp.dp, spec.stretchMode)
                    } else if (spec.columnWidthDp > 0f) {
                        androidx.compose.foundation.lazy.grid.GridCells
                            .Adaptive(spec.columnWidthDp.dp)
                    } else {
                        androidx.compose.foundation.lazy.grid.GridCells
                            .Fixed(spec.spans)
                    },
                state = st,
                contentPadding = cp,
                modifier = modifier.scrollbarVGrid(st, spec.spans, spec.scrollbars, spec.fastScroll),
                horizontalArrangement = if (spec.columnWidthDp > 0f && spec.stretchMode != "columnWidth") GridViewStretchArrangement(spec.hSpacingDp.dp, spec.stretchMode) else androidx.compose.foundation.layout.Arrangement.spacedBy(spec.hSpacingDp.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spec.vSpacingDp.dp),
            ) { items(data.size, key = keyOf) { i -> androidx.compose.foundation.layout.Box(if (spec.itemAnimator) Modifier.animateItem() else Modifier) { rowContent(i, data[i]) } } }
            }
        spec.kind == NativeSpec.ListKind.GRID ->
            run {
                val st = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                ReportListScroll(spec.scrollAction, true, onAction) {
                    val v = st.layoutInfo.visibleItemsInfo
                    Triple(v.firstOrNull()?.index ?: 0, st.firstVisibleItemScrollOffset, if (v.isEmpty()) 0 else v.sumOf { it.size.width } / v.size)
                }
                androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(
                rows =
                    androidx.compose.foundation.lazy.grid.GridCells
                        .Fixed(spec.spans),
                state = st,
                contentPadding = cp,
                modifier = modifier.scrollbarHGrid(st, spec.spans, spec.scrollbars, spec.fastScroll),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spec.hSpacingDp.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spec.vSpacingDp.dp),
            ) { items(data.size, key = keyOf) { i -> androidx.compose.foundation.layout.Box(if (spec.itemAnimator) Modifier.animateItem() else Modifier) { rowContent(i, data[i]) } } }
            }
        spec.vertical ->
            run {
                val st = androidx.compose.foundation.lazy.rememberLazyListState()
                ReportListScroll(spec.scrollAction, false, onAction) {
                    val v = st.layoutInfo.visibleItemsInfo
                    Triple(st.firstVisibleItemIndex, st.firstVisibleItemScrollOffset, if (v.isEmpty()) 0 else v.sumOf { it.size } / v.size)
                }
                // stackFromBottom: the lazy list is laid out from the bottom, so its items are handed over last-first to read first-to-last.
                val colData = if (spec.stackFromBottom) data.asReversed() else data
                val colKeys = if (spec.stackFromBottom) remember(colData) { stableItemKeys(colData) } else keyOf
                if (spec.transcriptMode != "disabled") {
                    // transcriptMode: on added items, pin the tail (the last lazy index, or index 0 under reverseLayout).
                    val tailIdx = if (spec.stackFromBottom) 0 else colData.size - 1
                    val prevSize = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(colData.size) }
                    androidx.compose.runtime.LaunchedEffect(colData.size) {
                        if (colData.size > prevSize.intValue && colData.isNotEmpty()) {
                            val atEnd = st.layoutInfo.visibleItemsInfo.any { it.index == tailIdx }
                            if (spec.transcriptMode == "alwaysscroll" || atEnd) st.scrollToItem(tailIdx)
                        }
                        prevSize.intValue = colData.size
                    }
                }
                androidx.compose.foundation.lazy
                .LazyColumn(modifier.scrollbarVLazy(st, spec.scrollbars, spec.fastScroll), st, reverseLayout = spec.stackFromBottom, contentPadding = cp) { items(colData.size, key = colKeys) { i -> androidx.compose.foundation.layout.Column { androidx.compose.foundation.layout.Box(if (spec.itemAnimator) Modifier.animateItem() else Modifier) { rowContent(i, colData[i]) }
                    if (spec.dividerArgb != null && i < colData.size - 1) {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(spec.dividerHeightDp.dp).background(androidx.compose.ui.graphics.Color(spec.dividerArgb)).testTag("list-divider"))
                    }
                } } }
            }
        else ->
            run {
                val st = androidx.compose.foundation.lazy.rememberLazyListState()
                ReportListScroll(spec.scrollAction, true, onAction) {
                    val v = st.layoutInfo.visibleItemsInfo
                    Triple(st.firstVisibleItemIndex, st.firstVisibleItemScrollOffset, if (v.isEmpty()) 0 else v.sumOf { it.size } / v.size)
                }
                androidx.compose.foundation.lazy
                .LazyRow(modifier.scrollbarHLazy(st, spec.scrollbars, spec.fastScroll), st, contentPadding = cp) { items(data.size, key = keyOf) { i -> androidx.compose.foundation.layout.Box(if (spec.itemAnimator) Modifier.animateItem() else Modifier) { rowContent(i, data[i]) } } }
            }
    }
    if (spec.choiceMode == "multiplemodal" && modalSelecting) {
        androidx.compose.foundation.layout.Row(
            Modifier.align(androidx.compose.ui.Alignment.TopCenter).fillMaxWidth().background(androidx.compose.ui.graphics.Color(0xFF323232)).padding(horizontal = 12.dp, vertical = 6.dp).testTag("choice-modal-bar"),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Text("${'$'}{checkedRows.value.size} selected", Modifier.weight(1f), color = androidx.compose.ui.graphics.Color.White)
            androidx.compose.material3.Text("Done", Modifier.clickable { modalSelecting = false }.testTag("choice-modal-done"), color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
        }
    }
    }
}

@Composable
internal fun RenderHScroll(
    spec: NativeSpec.HScroll,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val st = rememberScrollState()
    val sb = spec.scrollbars
    OverscrollProvider(sb, canScroll = { st.maxValue > 0 }) {
        RenderHScrollBody(spec, modifier, onAction, st, sb)
    }
}

/** Installs Morpho's overscroll handling for one scroll container: null for `never`, otherwise the recording wrapper. */
@Composable
private fun OverscrollProvider(sb: NativeSpec.Scrollbars, canScroll: () -> Boolean, content: @Composable () -> Unit) {
    val recorder = LocalMorphoOverscrollRecorder.current
    val platform = androidx.compose.foundation.LocalOverscrollFactory.current
    val factory =
        androidx.compose.runtime.remember(sb.overScrollNever, sb.overScrollAlways, platform, recorder) {
            if (sb.overScrollNever) {
                null
            } else {
                MorphoOverscrollFactory(if (sb.overScrollAlways) ({ true }) else canScroll, sb.overScrollAlways, recorder ?: {}, platform)
            }
        }
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.foundation.LocalOverscrollFactory provides factory) {
        content()
    }
}

@Composable
private fun RenderHScrollBody(
    spec: NativeSpec.HScroll,
    modifier: Modifier,
    onAction: (String) -> Unit,
    st: androidx.compose.foundation.ScrollState,
    sb: NativeSpec.Scrollbars,
) {
    var viewportW by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // onScrollChanged: fire with the new scrollX once it actually moves (the initial emission is not a change).
    if (spec.scrollAction != null) {
        val a = spec.scrollAction
        androidx.compose.runtime.LaunchedEffect(st) {
            var last = -1
            androidx.compose.runtime.snapshotFlow { st.value }.collect { v ->
                if (v != last) {
                    val moved = last >= 0
                    last = v
                    if (moved) onAction("$a:$v,0")
                }
            }
        }
    }
    Box(
        modifier.then(if (sb.inset && sb.horizontalEnabled) Modifier.padding(bottom = 4.dp) else Modifier)
            .onSizeChanged { viewportW = it.width }
            .horizontalScroll(st)
            .scrollbarH(st, sb),
    ) {
        val minW = if (spec.fillViewport && viewportW > 0) with(androidx.compose.ui.platform.LocalDensity.current) { viewportW.toDp() } else 0.dp
        // clipToPadding=false: the padding lives inside the scroll, so it scrolls away with the content.
        val innerPad = if (!spec.clipToPadding && spec.paddingDp > 0f) Modifier.padding(spec.paddingDp.dp) else Modifier
        Box(innerPad.then(if (minW > 0.dp) Modifier.widthIn(min = minW) else Modifier)) { RenderSpec(spec.child, Modifier, onAction) }
    }
}

/** A colour band the height of the status bar across a container's top (CoordinatorLayout statusBarBackground, AppBarLayout statusBarForeground). The band's height follows the system bars, so its real size is device-side. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.StatusBarBand(argb: Int?, tag: String) {
    if (argb == null) return
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.align(androidx.compose.ui.Alignment.TopCenter).fillMaxWidth().height(top).background(androidx.compose.ui.graphics.Color(argb)).testTag(tag))
}

@Composable
internal fun RenderBox(
    spec: NativeSpec.Box,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    // One walk over the children per spec: the coordinator flags were five separate scans, each allocating a function
    // reference on every recomposition.
    val flags =
        remember(spec) {
            var bars = false
            var scrollOut = false
            var nested = false
            for (child in spec.children) {
                if (hasHideBar(child) || hasCollapsing(child) || hasLiftBar(child) || hasScrollOutBar(child)) bars = true
                if (hasScrollOutBar(child)) scrollOut = true
                if (drivesNestedScroll(child)) nested = true
            }
            BoxFlags(bars, scrollOut, nested)
        }
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    // The box body is the same in both branches: a status-bar band and the children, each animated when the box carries
    // a layout animation.
    val body: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
        StatusBarBand(spec.statusBarBackgroundArgb, "coordinator-status-bar-background")
        spec.children.forEachIndexed { i, child ->
            if (layoutAnim != null) {
                LayoutAnimatedChild(i, spec.children.size, layoutAnim, animParentSize) { RenderSpec(child, Modifier, onAction) }
            } else {
                RenderSpec(child, Modifier, onAction)
            }
        }
    }
    if (spec.coordinator && flags.bars && flags.nested) {
        // A CoordinatorLayout can hold a collapsing toolbar and a hideOnScroll bottom bar at once: a forward scroll
        // collapses the bar first and slides the bottom bar away, a reverse scroll brings the bottom bar back at once
        // and re-expands the bar once the scrolling child is back at its top.
        val hs = remember { HideScrollState() }
        val st = remember { CollapseState() }
        val so = remember { ScrollOutState() }
        val connection =
            remember(hs, st, so) {
                object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                    override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                        if (available.y < 0f) {
                            hs.hidden = true
                            var rest = available.y
                            var used = 0f
                            // The collapsing bar consumes first, then the scroll-out search bar slides away.
                            if (st.offsetPx > -st.maxPx) {
                                val next = (st.offsetPx + rest).coerceAtLeast(-st.maxPx)
                                used = next - st.offsetPx
                                st.offsetPx = next
                                rest -= used
                            }
                            if (so.maxPx > 0f && so.offsetPx > -so.maxPx && rest < 0f) {
                                val next = (so.offsetPx + rest).coerceAtLeast(-so.maxPx)
                                val took = next - so.offsetPx
                                so.offsetPx = next
                                used += took
                            }
                            return androidx.compose.ui.geometry.Offset(0f, used)
                        }
                        if (available.y > 0f) {
                            hs.hidden = false
                            // enterAlways: the scroll-out bar re-enters at once on a reverse scroll, wherever the list is.
                            if (so.maxPx > 0f && so.offsetPx < 0f) {
                                val next = (so.offsetPx + available.y).coerceAtMost(0f)
                                val used = next - so.offsetPx
                                so.offsetPx = next
                                return androidx.compose.ui.geometry.Offset(0f, used)
                            }
                        }
                        return androidx.compose.ui.geometry.Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                        // snap: a bar left mid-slide settles to fully shown or fully hidden (AppBarLayout SCROLL_FLAG_SNAP).
                        if (so.maxPx > 0f && so.offsetPx < 0f && so.offsetPx > -so.maxPx) {
                            val target = if (so.offsetPx > -so.maxPx / 2f) 0f else -so.maxPx
                            androidx.compose.animation.core.Animatable(so.offsetPx).animateTo(target) { so.offsetPx = value }
                        }
                        return androidx.compose.ui.unit.Velocity.Zero
                    }

                    override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                        // liftOnScroll: how far the scrolling child has moved off its top (content moving up is a negative consumed y).
                        hs.scrolledPx = (hs.scrolledPx - consumed.y).coerceAtLeast(0f)
                        if (available.y <= 0f || st.offsetPx >= 0f) return androidx.compose.ui.geometry.Offset.Zero
                        val next = (st.offsetPx + available.y).coerceAtMost(0f)
                        val used = next - st.offsetPx
                        st.offsetPx = next
                        return androidx.compose.ui.geometry.Offset(0f, used)
                    }
                }
            }
        // A scroll-out bar slides past the coordinator's top edge; clip there, as Android's clipChildren does.
        val clip = if (flags.scrollOut) Modifier.clipToBounds() else Modifier
        androidx.compose.runtime.CompositionLocalProvider(LocalHideOnScroll provides hs, LocalCollapse provides st, LocalScrollOut provides so) {
            Box(if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it }.nestedScroll(connection).then(clip) else modifier.nestedScroll(connection).then(clip), contentAlignment = boxAlign(spec.gravity)) {
                body()
            }
        }
    } else {
        Box(if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier, contentAlignment = boxAlign(spec.gravity)) {
            body()
        }
    }
}

/** What the box's children need from a coordinator: bars that react to scroll, a scroll-out bar, and a scrolling child. */
private class BoxFlags(
    val bars: Boolean,
    val scrollOut: Boolean,
    val nested: Boolean,
)

/** How far the bar has scrolled away: [offsetPx] runs from 0 (expanded) down to -[maxPx] (collapsed). */
internal class CollapseState {
    var offsetPx by androidx.compose.runtime.mutableFloatStateOf(0f)
    var maxPx by androidx.compose.runtime.mutableFloatStateOf(0f)

    /** The bar's fully expanded height in px, set by the layout pass. */
    var fullPx by androidx.compose.runtime.mutableFloatStateOf(0f)
}

internal val LocalCollapse = androidx.compose.runtime.compositionLocalOf<CollapseState?> { null }

internal class HideScrollState {
    var hidden by androidx.compose.runtime.mutableStateOf(false)

    /** Distance the scrolling child sits below its top, in px; above 0 a liftOnScroll bar is lifted. */
    var scrolledPx by androidx.compose.runtime.mutableFloatStateOf(0f)
}

internal val LocalHideOnScroll = androidx.compose.runtime.compositionLocalOf<HideScrollState?> { null }

/** A SearchBar with AppBarLayout scroll flags (defaultScrollFlagsEnabled): how far it has slid out, 0 (shown) down to -[maxPx] (its height). */
internal class ScrollOutState {
    var offsetPx by androidx.compose.runtime.mutableFloatStateOf(0f)
    var maxPx by androidx.compose.runtime.mutableFloatStateOf(0f)
}

internal val LocalScrollOut = androidx.compose.runtime.compositionLocalOf<ScrollOutState?> { null }

/** A scroll container whose scrolls reach a CoordinatorLayout's behaviours; false when it set nestedScrollingEnabled=false. */
private fun drivesNestedScroll(spec: NativeSpec): Boolean =
    when (spec) {
        is NativeSpec.Scroll -> spec.nestedScrollingEnabled
        is NativeSpec.HScroll -> spec.nestedScrollingEnabled
        is NativeSpec.ItemList -> spec.nestedScrollingEnabled
        is NativeSpec.Pager -> true
        is NativeSpec.Styled -> drivesNestedScroll(spec.child)
        is NativeSpec.Column -> spec.children.any(::drivesNestedScroll)
        is NativeSpec.Row -> spec.children.any(::drivesNestedScroll)
        is NativeSpec.Box -> spec.children.any(::drivesNestedScroll)
        is NativeSpec.Flex -> spec.children.any(::drivesNestedScroll)
        else -> false
    }

private fun hasLiftBar(spec: NativeSpec): Boolean =
    when (spec) {
        is NativeSpec.AppBar -> spec.liftOnScroll
        is NativeSpec.Box -> spec.children.any(::hasLiftBar)
        is NativeSpec.Column -> spec.children.any(::hasLiftBar)
        is NativeSpec.Row -> spec.children.any(::hasLiftBar)
        is NativeSpec.Styled -> hasLiftBar(spec.child)
        else -> false
    }

private fun hasHideBar(spec: NativeSpec): Boolean =
    when (spec) {
        is NativeSpec.AppBar -> spec.hideOnScroll
        is NativeSpec.Box -> spec.children.any(::hasHideBar)
        is NativeSpec.Column -> spec.children.any(::hasHideBar)
        is NativeSpec.Row -> spec.children.any(::hasHideBar)
        is NativeSpec.Styled -> hasHideBar(spec.child)
        else -> false
    }

private fun hasScrollOutBar(spec: NativeSpec): Boolean =
    when (spec) {
        is NativeSpec.TextField -> spec.scrollOut
        is NativeSpec.Box -> spec.children.any(::hasScrollOutBar)
        is NativeSpec.Column -> spec.children.any(::hasScrollOutBar)
        is NativeSpec.Row -> spec.children.any(::hasScrollOutBar)
        is NativeSpec.Styled -> hasScrollOutBar(spec.child)
        else -> false
    }

private fun isScrollOutBar(spec: NativeSpec): Boolean =
    (spec is NativeSpec.TextField && spec.scrollOut) ||
        (spec is NativeSpec.Styled && spec.child is NativeSpec.TextField && (spec.child as NativeSpec.TextField).scrollOut)

private fun hasCollapsing(spec: NativeSpec): Boolean =
    when (spec) {
        is NativeSpec.CollapsingToolbar -> true
        is NativeSpec.Box -> spec.children.any(::hasCollapsing)
        is NativeSpec.Column -> spec.children.any(::hasCollapsing)
        is NativeSpec.Row -> spec.children.any(::hasCollapsing)
        is NativeSpec.Styled -> hasCollapsing(spec.child)
        else -> false
    }

@Composable
internal fun RenderCollapsingToolbar(
    spec: NativeSpec.CollapsingToolbar,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val st = LocalCollapse.current
    val tints =
        rememberTints(
            buildMap {
                if (spec.titleColor.isNotEmpty()) put("title", spec.titleColor)
                if (spec.titleCollapsedColor.isNotEmpty()) put("collapsed", spec.titleCollapsedColor)
                if (spec.contentScrim.isNotEmpty()) put("scrim", spec.contentScrim)
                if (spec.statusBarScrim.isNotEmpty()) put("status", spec.statusBarScrim)
            },
        )
    // Material's defaults for the expanded title margins are 32dp on every side.
    fun mg(v: Float) = (if (v >= 0f) v else 32f).dp
    val density = androidx.compose.ui.platform.LocalDensity.current
    val minPx = with(density) { spec.minHeightDp.dp.roundToPx() }
    val fraction = if (st != null && st.maxPx > 0f) (-st.offsetPx / st.maxPx).coerceIn(0f, 1f) else 0f
    val extraTitleLinePx = androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val shrink =
        Modifier.layout { measurable, constraints ->
            val fixed = with(density) { spec.heightDp.dp.roundToPx() }
            // extraMultilineHeightEnabled: the bar is taller by (lines - 1) single-line heights of the wrapped expanded title
            // (CollapsingToolbarLayout.onMeasure; only with titleMaxLines above 1).
            val extra = if (spec.extraMultilineHeight && spec.titleMaxLines > 1) extraTitleLinePx.intValue else 0
            val p = measurable.measure(if (fixed > 0) constraints.copy(minHeight = fixed + extra, maxHeight = fixed + extra) else constraints.copy(minHeight = constraints.minHeight + extra, maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight + extra else constraints.maxHeight))
            val full = p.height
            val floor = minOf(minPx, full)
            if (st != null) {
                st.maxPx = (full - floor).toFloat()
                st.fullPx = full.toFloat()
            }
            val h = if (st != null) (full + st.offsetPx).toInt().coerceIn(floor, full) else full
            layout(p.width, h) { p.placeRelative(0, 0) }
        }
    Box(modifier.testTag("collapsing-toolbar").then(shrink).androidx_clip(), contentAlignment = boxAlign(spec.gravity)) {
        spec.children.forEachIndexed { i, child ->
            // layout_collapseMode: a pinned child stays put (the shrinking clip keeps it in view); a parallax child drifts up at
            // (1 - multiplier) of the collapse, the same end position Material's top-and-bottom offset of multiplier x collapse gives.
            val (mode, mult) = spec.collapseModes.getOrNull(i) ?: ("" to 0.5f)
            // The drift is read during composition (like the scrim gate below) so a scroll recomposes the child with the
            // settled offset; a placement-lambda read never re-ran in the collapse pixel tests.
            val drift = if (st != null && mode == "parallax") ((1f - mult) * st.offsetPx).toInt() else 0
            RenderSpec(child, if (drift != 0) Modifier.offset { androidx.compose.ui.unit.IntOffset(0, drift) } else Modifier, onAction)
        }
        // Material shows the scrim once the visible bar height drops under the trigger (default: twice the collapsed height,
        // capped at the full height) and fades it over scrimAnimationDuration (600ms by default).
        val triggerPx =
            if (spec.scrimTriggerDp >= 0f) {
                with(density) { spec.scrimTriggerDp.dp.toPx() }
            } else if (st != null) {
                minOf(2f * minPx, st.fullPx)
            } else {
                0f
            }
        val scrimOn = st != null && st.maxPx > 0f && st.fullPx + st.offsetPx < triggerPx
        val scrimDuration = if (spec.scrimDurationMs > 0) spec.scrimDurationMs else 600
        val scrimAlpha by androidx.compose.animation.core.animateFloatAsState(if (scrimOn) 1f else 0f, androidx.compose.animation.core.tween(scrimDuration), label = "scrim")
        val scrim = tints["scrim"]
        if (scrim != null && scrimAlpha > 0f) Box(Modifier.matchParentSize().background(scrim.copy(alpha = scrim.alpha * scrimAlpha)).testTag("collapsing-scrim"))
        val status = tints["status"]
        if (status != null && scrimAlpha > 0f) Box(Modifier.fillMaxWidth().height(24.dp).background(status.copy(alpha = status.alpha * scrimAlpha)))
        if (spec.titleEnabled && spec.title.isNotEmpty()) {
            val expandedSize = if (spec.titleSizeSp > 0f) spec.titleSizeSp else if (st != null) 28f else -1f
            val collapsedSize = if (spec.titleCollapsedSizeSp > 0f) spec.titleCollapsedSizeSp else 20f
            val size = if (expandedSize > 0f) androidx.compose.ui.util.lerp(expandedSize, collapsedSize, fraction) else -1f
            val base = if (size > 0f) androidx.compose.ui.text.TextStyle(fontSize = size.sp) else null
            val expandedColor = tints["title"] ?: androidx.compose.ui.graphics.Color.Unspecified
            val color =
                if (tints["collapsed"] != null && expandedColor != androidx.compose.ui.graphics.Color.Unspecified) androidx.compose.ui.graphics.lerp(expandedColor, tints["collapsed"]!!, fraction)
                else if (fraction >= 0.5f && tints["collapsed"] != null) tints["collapsed"]!! else expandedColor
            val appearance = (if (fraction >= 0.5f) spec.titleCollapsedAppearance.ifEmpty { spec.titleAppearance } else spec.titleAppearance).ifEmpty { null }
            val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current
            val expandedAlign = boxAlign(spec.titleGravity)
            val collapsedAlign = boxAlign(spec.titleCollapsedGravity)
            val left = with(density) { mg(spec.titleMarginDp.start).roundToPx() }
            val top = with(density) { mg(spec.titleMarginDp.top).roundToPx() }
            val right = with(density) { mg(spec.titleMarginDp.end).roundToPx() }
            val bottom = with(density) { mg(spec.titleMarginDp.bottom).roundToPx() }
            val edge = with(density) { 16.dp.roundToPx() }
            if (spec.titleFade && st != null) {
                // titleCollapseMode="fade": the title does not scale or move; the expanded title fades out and the collapsed
                // one fades in, starting when the scrim trigger is crossed, like CollapsingTextHelper's fade mode.
                val fadeStart = if (st.maxPx > 0f) ((st.fullPx - triggerPx) / st.maxPx).coerceIn(0f, 1f) else 0f
                val ft = if (fadeStart >= 1f) (if (fraction >= 1f) 1f else 0f) else ((fraction - fadeStart) / (1f - fadeStart)).coerceIn(0f, 1f)
                // The visible window height, read during composition (like the scrim gate) so a scroll recomposes the
                // placement with the settled value; a measure-lambda read never re-ran in the collapse pixel tests.
                val visibleH =
                    if (st.fullPx > 0f) {
                        (st.fullPx + st.offsetPx).toInt().coerceIn(minOf(minPx, st.fullPx.toInt()), st.fullPx.toInt())
                    } else {
                        0
                    }
                fun placeAt(
                    align: androidx.compose.ui.Alignment,
                    l: Int,
                    tp: Int,
                    r: Int,
                    b: Int,
                ) =
                    Modifier.matchParentSize().layout { measurable, constraints ->
                        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        val w = constraints.maxWidth
                        val h = constraints.maxHeight
                        val space = androidx.compose.ui.unit.IntSize((w - l - r).coerceAtLeast(0), (h - tp - b).coerceAtLeast(0))
                        val o = align.align(androidx.compose.ui.unit.IntSize(p.width, p.height), space, rtl) + androidx.compose.ui.unit.IntOffset(l, tp)
                        layout(w, h) { p.placeRelative(o.x, o.y) }
                    }
                val collapsedOnly = tints["collapsed"] ?: expandedColor
                Box(placeAt(expandedAlign, left, top, right, bottom).graphicsLayer { alpha = 1f - ft }) {
                    Column(Modifier.testTag("collapsing-title-box")) {
                        AppearText(spec.title, spec.titleAppearance.ifEmpty { null }, Modifier.testTag("collapsing-title"), expandedColor, base = androidx.compose.ui.text.TextStyle(fontSize = (if (expandedSize > 0f) expandedSize else 28f).sp))
                        if (spec.subtitle.isNotEmpty()) {
                            androidx.compose.foundation.layout.Spacer(Modifier.height(spec.titleSpacingDp.dp))
                            AppearText(spec.subtitle, spec.subtitleAppearance.ifEmpty { null }, Modifier.testTag("collapsing-subtitle"), expandedColor)
                        }
                    }
                }
                // The collapsed title sits centred in the visible bar: a plain box sized to the visible window (visibleH
                // is read in composition above) and pinned to the top of the clipped full-height box.
                Box(Modifier.matchParentSize()) {
                    Box(
                        (if (visibleH > 0) Modifier.fillMaxWidth().height(with(density) { visibleH.toDp() }) else Modifier.matchParentSize())
                            .align(androidx.compose.ui.Alignment.TopCenter)
                            .graphicsLayer { alpha = ft },
                        contentAlignment = collapsedAlign,
                    ) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp)) {
                        AppearText(spec.title, spec.titleCollapsedAppearance.ifEmpty { spec.titleAppearance }.ifEmpty { null }, Modifier.testTag("collapsing-title-collapsed"), collapsedOnly, base = androidx.compose.ui.text.TextStyle(fontSize = collapsedSize.sp))
                        if (spec.subtitle.isNotEmpty()) {
                            androidx.compose.foundation.layout.Spacer(Modifier.height(spec.titleSpacingDp.dp))
                            AppearText(spec.subtitle, spec.subtitleCollapsedAppearance.ifEmpty { spec.subtitleAppearance }.ifEmpty { null }, color = collapsedOnly)
                        }
                    }
                    }
                }
            } else {
                Box(
                    Modifier.matchParentSize().layout { measurable, constraints ->
                        // The expanded title wraps inside the margins (CollapsingToolbarLayout's expanded bounds).
                        val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (constraints.maxWidth - left - right).coerceAtLeast(0)))
                        val w = constraints.maxWidth
                        val h = constraints.maxHeight
                        val eSpace = androidx.compose.ui.unit.IntSize((w - left - right).coerceAtLeast(0), (h - top - bottom).coerceAtLeast(0))
                        val e = expandedAlign.align(androidx.compose.ui.unit.IntSize(p.width, p.height), eSpace, rtl) + androidx.compose.ui.unit.IntOffset(left, top)
                        val cSpace = androidx.compose.ui.unit.IntSize((w - 2 * edge).coerceAtLeast(0), h)
                        val c = collapsedAlign.align(androidx.compose.ui.unit.IntSize(p.width, p.height), cSpace, rtl) + androidx.compose.ui.unit.IntOffset(edge, 0)
                        layout(w, h) {
                            p.placeRelative(
                                androidx.compose.ui.util.lerp(e.x, c.x, fraction),
                                androidx.compose.ui.util.lerp(e.y, c.y, fraction),
                            )
                        }
                    },
                ) {
                    Column(Modifier.testTag("collapsing-title-box")) {
                        AppearText(
                            spec.title, appearance, Modifier.testTag("collapsing-title"), color, base = base,
                            maxLines = if (spec.titleMaxLines > 0) spec.titleMaxLines else Int.MAX_VALUE,
                            onTextLayout = { r -> if (spec.extraMultilineHeight && r.lineCount > 1) extraTitleLinePx.intValue = Math.round(r.getLineBottom(0) - r.getLineTop(0)) * (r.lineCount - 1) else extraTitleLinePx.intValue = 0 },
                        )
                        if (spec.subtitle.isNotEmpty()) {
                            androidx.compose.foundation.layout.Spacer(Modifier.height(spec.titleSpacingDp.dp))
                            AppearText(spec.subtitle, (if (fraction >= 0.5f) spec.subtitleCollapsedAppearance.ifEmpty { spec.subtitleAppearance } else spec.subtitleAppearance).ifEmpty { null }, Modifier.testTag("collapsing-subtitle"), color)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.androidx_clip(): Modifier = this.clipToBounds()

@Composable
internal fun RenderScroll(
    spec: NativeSpec.Scroll,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val st = rememberScrollState()
    val sb = spec.scrollbars
    var viewportH by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    OverscrollProvider(sb, canScroll = { st.maxValue > 0 }) {
        RenderScrollBody(spec, modifier, onAction, st, sb)
    }
}

@Composable
private fun RenderScrollBody(
    spec: NativeSpec.Scroll,
    modifier: Modifier,
    onAction: (String) -> Unit,
    st: androidx.compose.foundation.ScrollState,
    sb: NativeSpec.Scrollbars,
) {
    var viewportH by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // onScrollChanged: fire with the new scrollY once it actually moves (the initial emission is not a change).
    if (spec.scrollAction != null) {
        val a = spec.scrollAction
        androidx.compose.runtime.LaunchedEffect(st) {
            var last = -1
            androidx.compose.runtime.snapshotFlow { st.value }.collect { v ->
                if (v != last) {
                    val moved = last >= 0
                    last = v
                    if (moved) onAction("$a:0,$v")
                }
            }
        }
    }
    Box(
        modifier.then(if (sb.inset && sb.verticalEnabled) Modifier.padding(end = 4.dp) else Modifier)
            .onSizeChanged { viewportH = it.height }
            .verticalScroll(st)
            .scrollbarV(st, sb),
    ) {
        val minH = if (spec.fillViewport && viewportH > 0) with(androidx.compose.ui.platform.LocalDensity.current) { viewportH.toDp() } else 0.dp
        // clipToPadding=false: the padding lives inside the scroll, so it scrolls away with the content.
        val innerPad = if (!spec.clipToPadding && spec.paddingDp > 0f) Modifier.padding(spec.paddingDp.dp) else Modifier
        Box(innerPad.then(if (minH > 0.dp) Modifier.heightIn(min = minH) else Modifier)) { RenderSpec(spec.child, Modifier, onAction) }
    }
}

@Composable
internal fun RenderPager(
    spec: NativeSpec.Pager,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.pages.isEmpty()) return
    val state = androidx.compose.foundation.pager.rememberPagerState { spec.pages.size }
    if (spec.id.isNotEmpty()) {
        val registry = LocalPagerRegistry.current
        androidx.compose.runtime.DisposableEffect(spec.id, state) {
            registry[spec.id] = state
            onDispose { registry.remove(spec.id) }
        }
    }
    androidx.compose.foundation.pager.HorizontalPager(
        state = state,
        modifier = modifier,
        userScrollEnabled = spec.swipeEnabled,
        beyondViewportPageCount = spec.offscreenPages,
    ) { page -> RenderSpec(spec.pages[page], Modifier, onAction) }
}

@Composable
internal fun RenderTable(
    spec: NativeSpec.Table,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val columns = remember(spec) { spec.rows.maxOfOrNull { r -> r.maxOf { it.column + it.span } } ?: 0 }
    val flatCells = remember(spec) { spec.rows.flatten() }
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    androidx.compose.ui.layout.Layout(
        content = {
            flatCells.forEachIndexed { i, cell ->
                if (layoutAnim != null) {
                    LayoutAnimatedChild(i, flatCells.size, layoutAnim, animParentSize) { RenderSpec(cell.spec, Modifier, onAction) }
                } else {
                    RenderSpec(cell.spec, Modifier, onAction)
                }
            }
        },
        modifier = if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier,
    ) { measurables, constraints ->
        val flat = spec.rows.flatten()
        val wanted = flat.indices.map { i -> measurables[i].maxIntrinsicWidth(constraints.maxHeight.coerceAtMost(INTRINSIC_HEIGHT)) }
        val natural =
            TableSolver.columnWidths(columns, flat.mapIndexed { i, c -> Triple(c.column, c.span, wanted[i]) })
        val widths = if (constraints.hasBoundedWidth) TableSolver.fit(natural, constraints.maxWidth, spec.stretch, spec.shrink) else natural
        val xs = IntArray(columns + 1).also { for (i in 0 until columns) it[i + 1] = it[i] + widths[i] }
        val width = xs[columns].coerceIn(constraints.minWidth, if (constraints.hasBoundedWidth) maxOf(constraints.maxWidth, constraints.minWidth) else xs[columns])
        var i = 0
        var y = 0
        val placements = ArrayList<Triple<androidx.compose.ui.layout.Placeable, Int, Int>>(flat.size)
        for (row in spec.rows) {
            var rowH = 0
            for (cell in row) {
                val end = minOf(columns, cell.column + cell.span)
                val cw = xs[end] - xs[cell.column]
                val pl = measurables[i++].measure(androidx.compose.ui.unit.Constraints(minWidth = cw, maxWidth = cw))
                placements += Triple(pl, if (rtl) xs[columns] - xs[cell.column] - cw else xs[cell.column], y)
                rowH = maxOf(rowH, pl.height)
            }
            y += rowH
        }
        layout(width, y.coerceIn(constraints.minHeight, maxOf(constraints.maxHeight, constraints.minHeight))) {
            placements.forEach { (p, x, py) -> p.place(x, py) }
        }
    }
}

private const val INTRINSIC_HEIGHT = 100_000

@Composable
internal fun RenderAbsolute(
    spec: NativeSpec.Absolute,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    androidx.compose.ui.layout.Layout(
        content = {
            spec.children.forEachIndexed { i, child ->
                if (layoutAnim != null) {
                    LayoutAnimatedChild(i, spec.children.size, layoutAnim, animParentSize) { RenderSpec(child.spec, Modifier, onAction) }
                } else {
                    RenderSpec(child.spec, Modifier, onAction)
                }
            }
        },
        modifier = if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier,
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placed = measurables.map { it.measure(loose) }
        val xs = spec.children.map { (it.xDp * density).toInt() }
        val ys = spec.children.map { (it.yDp * density).toInt() }
        val w = placed.indices.maxOfOrNull { xs[it] + placed[it].width } ?: 0
        val h = placed.indices.maxOfOrNull { ys[it] + placed[it].height } ?: 0
        layout(w.coerceIn(constraints.minWidth, maxOf(constraints.maxWidth, constraints.minWidth)), h.coerceIn(constraints.minHeight, maxOf(constraints.maxHeight, constraints.minHeight))) {
            placed.forEachIndexed { i, p -> p.place(xs[i], ys[i]) }
        }
    }
}

@Composable
internal fun RenderFlipper(
    spec: NativeSpec.Flipper,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.children.isEmpty()) return
    val first = if (spec.displayed in spec.children.indices) spec.displayed else 0
    var index by remember(spec) { androidx.compose.runtime.mutableIntStateOf(first) }
    if (spec.autoFlipMs > 0 && spec.children.size > 1) {
        androidx.compose.runtime.LaunchedEffect(spec) {
            while (true) {
                kotlinx.coroutines.delay(spec.autoFlipMs)
                index = (index + 1) % spec.children.size
            }
        }
    }
    val align = boxAlign(spec.gravity)
    if (spec.animation.isEmpty()) {
        Box(modifier, contentAlignment = align) { RenderSpec(spec.children[index], Modifier, onAction) }
    } else {
        val slide = spec.animation == "slide"
        androidx.compose.animation.AnimatedContent(
            targetState = index,
            modifier = modifier,
            contentAlignment = align,
            transitionSpec = {
                val forward = targetState >= initialState
                if (slide) {
                    androidx.compose.animation.ContentTransform(
                        androidx.compose.animation.slideInHorizontally { if (forward) it else -it } +
                            androidx.compose.animation.fadeIn(),
                        androidx.compose.animation.slideOutHorizontally { if (forward) -it else it } +
                            androidx.compose.animation.fadeOut(),
                    )
                } else {
                    androidx.compose.animation.ContentTransform(androidx.compose.animation.fadeIn(), androidx.compose.animation.fadeOut())
                }
            },
            label = "flipper",
        ) { i -> RenderSpec(spec.children[i], Modifier, onAction) }
    }
}

@Composable
internal fun RenderGrid(
    spec: NativeSpec.Grid,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val columns = remember(spec) { spec.cells.maxOfOrNull { it.column + it.columnSpan } ?: 0 }
    val rows = remember(spec) { spec.cells.maxOfOrNull { it.row + it.rowSpan } ?: 0 }
    val gridDensity = androidx.compose.ui.platform.LocalDensity.current.density
    val alignBounds = spec.alignmentMode == "alignBounds"
    val leadMargins = androidx.compose.runtime.remember(spec, gridDensity, rtl) { spec.cells.map { gridLeadingMargins(it.spec, gridDensity, rtl) } }
    val layoutAnim = rememberLayoutAnim(spec.layoutAnimationRef)
    var animParentSize by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    androidx.compose.ui.layout.Layout(
        content = {
            spec.cells.forEachIndexed { i, cell ->
                if (layoutAnim != null) {
                    LayoutAnimatedChild(i, spec.cells.size, layoutAnim, animParentSize) { RenderSpec(cell.spec, Modifier, onAction) }
                } else {
                    RenderSpec(cell.spec, Modifier, onAction)
                }
            }
        },
        modifier = if (layoutAnim != null) modifier.onSizeChanged { animParentSize = it } else modifier,
    ) { measurables, constraints ->
        val wanted = measurables.map { it.maxIntrinsicWidth(constraints.maxHeight.coerceAtMost(INTRINSIC_HEIGHT)) }
        val natural = TableSolver.columnWidths(columns, spec.cells.mapIndexed { i, c -> Triple(c.column, c.columnSpan, wanted[i]) })
        val colWeights = GridSolver.lineWeights(columns, spec.cells.map { Triple(it.column, it.columnSpan, it.columnWeight) })
        val widths = if (constraints.hasBoundedWidth) GridSolver.spread(natural, colWeights, constraints.maxWidth) else natural
        val xs = IntArray(columns + 1).also { for (i in 0 until columns) it[i + 1] = it[i] + widths[i] }
        val hAlign = spec.cells.map { GridSolver.align(it.gravity, true, rtl) }
        val vAlign = spec.cells.map { GridSolver.align(it.gravity, false, rtl) }
        fun cellWidth(c: NativeSpec.GridCell) = xs[minOf(columns, c.column + c.columnSpan)] - xs[c.column]
        // A cell that fills vertically cannot be measured before the row height is known, so it contributes its
        // intrinsic height first and is measured once afterwards at the final height.
        val placeables = arrayOfNulls<androidx.compose.ui.layout.Placeable>(spec.cells.size)
        val rowNeed = ArrayList<Triple<Int, Int, Int>>(spec.cells.size)
        spec.cells.forEachIndexed { i, c ->
            val cw = cellWidth(c)
            if (vAlign[i] == GridSolver.FILL) {
                val h = runCatching { measurables[i].maxIntrinsicHeight(cw) }.getOrDefault(0)
                rowNeed += Triple(c.row, c.rowSpan, h)
            } else {
                val wide = if (hAlign[i] == GridSolver.NONE || hAlign[i] == GridSolver.FILL) cw else 0
                placeables[i] = measurables[i].measure(androidx.compose.ui.unit.Constraints(minWidth = wide, maxWidth = cw))
                rowNeed += Triple(c.row, c.rowSpan, placeables[i]!!.height)
            }
        }
        val naturalRows = TableSolver.columnWidths(rows, rowNeed)
        val rowWeights = GridSolver.lineWeights(rows, spec.cells.map { Triple(it.row, it.rowSpan, it.rowWeight) })
        val heights = if (constraints.hasBoundedHeight) GridSolver.spread(naturalRows, rowWeights, constraints.maxHeight) else naturalRows
        val ys = IntArray(rows + 1).also { for (i in 0 until rows) it[i + 1] = it[i] + heights[i] }
        fun cellHeight(c: NativeSpec.GridCell) = ys[minOf(rows, c.row + c.rowSpan)] - ys[c.row]
        spec.cells.forEachIndexed { i, c ->
            if (placeables[i] == null) {
                val ch = cellHeight(c)
                val wide = if (hAlign[i] == GridSolver.NONE || hAlign[i] == GridSolver.FILL) cellWidth(c) else 0
                placeables[i] = measurables[i].measure(androidx.compose.ui.unit.Constraints(minWidth = wide, maxWidth = cellWidth(c), minHeight = ch, maxHeight = ch))
            }
        }
        val width = xs[columns].coerceIn(constraints.minWidth, maxOf(if (constraints.hasBoundedWidth) constraints.maxWidth else xs[columns], constraints.minWidth))
        val height = ys[rows].coerceIn(constraints.minHeight, maxOf(if (constraints.hasBoundedHeight) constraints.maxHeight else ys[rows], constraints.minHeight))
        // ALIGN_BOUNDS aligns the raw view bounds, so it works off each column's and row's largest leading margin
        // (GridLayout's Axis.computeMargins fills those per cell line, keyed by the span's start).
        val groupLeft = IntArray(columns + 1)
        val groupTop = IntArray(rows + 1)
        if (alignBounds) {
            spec.cells.forEachIndexed { i, c ->
                if (c.column in 0..columns) groupLeft[c.column] = maxOf(groupLeft[c.column], leadMargins[i].first)
                if (c.row in 0..rows) groupTop[c.row] = maxOf(groupTop[c.row], leadMargins[i].second)
            }
        }
        layout(width, height) {
            spec.cells.forEachIndexed { i, c ->
                val p = placeables[i]!!
                val cw = cellWidth(c)
                val dx = GridSolver.offset(hAlign[i], cw, p.width)
                // Alignment is physical (left/right already resolved for RTL); only the column origin mirrors.
                val origin = if (rtl) xs[columns] - xs[c.column] - cw else xs[c.column]
                // The box already carries its own margins as padding, so ALIGN_MARGINS is the box sitting in the cell.
                // ALIGN_BOUNDS pushes it in by how much smaller its margin is than its group's, which lines the raw
                // view bounds up instead.
                val shiftX = if (alignBounds) groupLeft[c.column.coerceIn(0, columns)] - leadMargins[i].first else 0
                val shiftY = if (alignBounds) groupTop[c.row.coerceIn(0, rows)] - leadMargins[i].second else 0
                val x = origin + dx + if (rtl) -shiftX else shiftX
                p.place(x, ys[c.row] + GridSolver.offset(vAlign[i], cellHeight(c), p.height) + shiftY)
            }
        }
    }
}

/**
 * A button group in `overflowMode` menu: the buttons that do not fit move behind a trailing overflow button, which opens
 * a menu of their labels and runs their actions. The fit rule follows the vendor's (MaterialButtonGroup
 * .maybeUpdateOverflowMenu): walk the children in order and stop at the first one that would not fit beside the overflow
 * button; that child and every child after it go into the menu. When they all fit, no overflow button is drawn. Children
 * are subcomposed only as far as they are shown, so a hidden button is not in the tree at all.
 */
@Composable
private fun RowOverflow(
    spec: NativeSpec.Row,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var visibleCount by androidx.compose.runtime.remember(spec) { androidx.compose.runtime.mutableIntStateOf(spec.children.size) }
    var menuOpen by androidx.compose.runtime.remember(spec) { androidx.compose.runtime.mutableStateOf(false) }
    val dotColor = androidx.compose.material3.LocalContentColor.current
    Box(modifier) {
        androidx.compose.ui.layout.SubcomposeLayout { constraints ->
            val available = constraints.maxWidth
            val overflow = subcompose("overflow") { OverflowDots(dotColor) { menuOpen = true } }
                .first().measure(androidx.compose.ui.unit.Constraints())
            var used = 0
            var shown = 0
            val placed = ArrayList<androidx.compose.ui.layout.Placeable>(spec.children.size)
            var overflowed = false
            for (i in spec.children.indices) {
                if (used + overflow.width > available) {
                    overflowed = true
                    break
                }
                val child = subcompose(i) { RenderSpec(spec.children[i], Modifier, onAction) }
                    .first().measure(androidx.compose.ui.unit.Constraints())
                if (used + child.width + overflow.width > available) {
                    overflowed = true
                    break
                }
                used += child.width
                placed += child
                shown++
            }
            if (shown != visibleCount) visibleCount = shown
            val totalWidth = if (overflowed) used + overflow.width else used
            val lineHeight = maxOf(placed.maxOfOrNull { it.height } ?: 0, if (overflowed) overflow.height else 0)
            layout(if (constraints.hasBoundedWidth) constraints.maxWidth else totalWidth, lineHeight) {
                var x = 0
                placed.forEach {
                    it.place(x, (lineHeight - it.height) / 2)
                    x += it.width
                }
                if (overflowed) overflow.place(x, (lineHeight - overflow.height) / 2)
            }
        }
        val hidden = spec.children.drop(visibleCount)
        if (hidden.isNotEmpty()) {
            androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                hidden.forEach { child ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { androidx.compose.material3.Text(buttonLabel(child).ifEmpty { "..." }) },
                        onClick = {
                            menuOpen = false
                            buttonAction(child)?.let(onAction)
                        },
                    )
                }
            }
        }
    }
}

/** The three-dot overflow button of a button group, drawn with the content colour so it follows the theme. */
@Composable
private fun OverflowDots(color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(Modifier.testTag("button-group-overflow").clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
            val radius = size.minDimension / 8f
            val cy = size.height / 2f
            for (f in listOf(0.2f, 0.5f, 0.8f)) {
                drawCircle(color = color, radius = radius, center = androidx.compose.ui.geometry.Offset(size.width * f, cy))
            }
        }
    }
}

/** The label a hidden button shows in the overflow menu, read from its spec. */
private fun buttonLabel(spec: NativeSpec): String {
    var node: NativeSpec = spec
    while (node is NativeSpec.Styled) node = node.child
    return (node as? NativeSpec.Button)?.text.orEmpty()
}

/** The action a hidden button runs from the overflow menu. */
private fun buttonAction(spec: NativeSpec): String? {
    var node: NativeSpec = spec
    while (node is NativeSpec.Styled) node = node.child
    return (node as? NativeSpec.Button)?.action
}

/**
 * The child's leading margins in pixels: left and top for LTR, right and top for RTL, since GridLayout reads its leading
 * margin from the physical leading edge. A margin is applied as padding inside the child's box (see StyledRender), so the
 * box already carries it and ALIGN_BOUNDS only has to move the box by the difference from its group's margin.
 */
private fun gridLeadingMargins(spec: NativeSpec, density: Float, rtl: Boolean): Pair<Int, Int> {
    var node: NativeSpec = spec
    var style: NativeSpec.Style? = null
    while (node is NativeSpec.Styled) {
        style = node.style
        node = node.child
    }
    val st = style ?: return 0 to 0
    val horizontal = st.marginDp + if (rtl) st.margin.right else st.margin.left
    val vertical = st.marginDp + st.margin.top
    return (horizontal * density).toInt() to (vertical * density).toInt()
}

/**
 * A DrawerLayout: the content fills the box and each drawer slides in from its edge over a scrim. A drag from the edge
 * pulls the drawer out with the finger; the release settles by DrawerLayout's rule (a 400dp/s fling decides on its own,
 * otherwise half open or more stays open, see [DrawerMath]). A tap on the scrim or a drag back closes it. The elevation
 * shadow is our own gradient strip at the drawer's leading edge, scaling with the slide. `locked_closed` ignores the
 * open swipe, `locked_open` starts open and cannot be closed by the user.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderRefresh(
    spec: NativeSpec.Refresh,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    // SwipeRefreshLayout: Material's pull-to-refresh box. The pull gesture rides the child's nested-scroll stream, so
    // a non-scrollable child cannot be pulled, like the platform view; onRefresh fires once the pull crosses the
    // threshold and is released, and the host keeps the indicator up by re-rendering with refreshing=true.
    val state = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
    val schemeTints = rememberTints(buildMap { spec.colorScheme.forEachIndexed { i, c -> put("c$i", c) }; if (spec.progressBackground.isNotEmpty()) put("bg", spec.progressBackground) })
    val schemeColors = spec.colorScheme.indices.mapNotNull { schemeTints["c$it"] }
    // The platform spinner steps to its next colour once per revolution while it spins.
    var colorIndex by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(spec.refreshing, schemeColors.size) {
        if (!spec.refreshing) colorIndex = 0
        while (spec.refreshing && schemeColors.size > 1) {
            kotlinx.coroutines.delay(1332L)
            colorIndex = (colorIndex + 1) % schemeColors.size
        }
    }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = spec.refreshing,
        onRefresh = { spec.action?.let(onAction) },
        modifier = modifier,
        state = state,
        threshold = if (spec.triggerDp >= 0f) spec.triggerDp.dp else androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.PositionalThreshold,
        indicator = {
            androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = spec.refreshing,
                modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter).testTag("refresh-indicator"),
                containerColor = schemeTints["bg"] ?: androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.containerColor,
                color = schemeColors.getOrNull(colorIndex) ?: androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.indicatorColor,
            )
        },
    ) {
        Box { spec.children.forEach { RenderSpec(it, Modifier, onAction) } }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RenderDrawer(
    spec: NativeSpec.Drawer,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var open by androidx.compose.runtime.remember(spec) { androidx.compose.runtime.mutableIntStateOf(if (spec.lockMode == "locked_open" && spec.panes.isNotEmpty()) 0 else -1) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scrim = spec.scrimArgb ?: 0x99000000.toInt()
    val canOpen = spec.lockMode == "unlocked"
    val canClose = spec.lockMode == "unlocked"
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val minFling = with(density) { 400.dp.toPx() }
    Box(modifier) {
        Box(Modifier.fillMaxWidth().fillMaxHeight()) { spec.content.forEach { RenderSpec(it, Modifier, onAction) } }
        spec.panes.forEachIndexed { i, pane ->
            val widthDp = if (pane.widthDp > 0f) pane.widthDp else 280f
            val widthPx = with(density) { widthDp.dp.toPx() }
            val progress = androidx.compose.runtime.remember(spec, i) { androidx.compose.animation.core.Animatable(if (spec.lockMode == "locked_open") 1f else 0f) }
            val p = progress.value
            val align = if (pane.end) androidx.compose.ui.Alignment.CenterEnd else androidx.compose.ui.Alignment.CenterStart
            fun settle(openIt: Boolean) {
                open = if (openIt) i else -1
                scope.launch { progress.animateTo(if (openIt) 1f else 0f) }
            }
            if (canOpen && open == -1) {
                Box(
                    Modifier.align(align).fillMaxHeight().width(20.dp).testTag("drawer-edge-$i")
                        .then(
                            Modifier.draggable(
                                orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                                state =
                                    androidx.compose.foundation.gestures.rememberDraggableState { d ->
                                        val towardOpen = if (pane.end) -d else d
                                        scope.launch { progress.snapTo((progress.value + towardOpen / widthPx).coerceIn(0f, 1f)) }
                                    },
                                onDragStopped = { vel ->
                                    val towardOpenVel = if (pane.end) -vel else vel
                                    settle(DrawerMath.settle(progress.value, towardOpenVel, minFling))
                                },
                            ),
                        ),
                )
            }
            if (p > 0f) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight().background(androidx.compose.ui.graphics.Color(scrim).copy(alpha = androidx.compose.ui.graphics.Color(scrim).alpha * p))
                        .then(if (canClose) Modifier.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { settle(false) } else Modifier)
                        .testTag("drawer-scrim-$i"),
                )
                Box(
                    Modifier.align(align).width(widthDp.dp).fillMaxHeight()
                        .graphicsLayer { translationX = (1f - p) * widthPx * (if (pane.end) 1f else -1f) }
                        .then(
                            if (canClose) {
                                Modifier.draggable(
                                    orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                                    state =
                                        androidx.compose.foundation.gestures.rememberDraggableState { d ->
                                            val towardOpen = if (pane.end) -d else d
                                            scope.launch { progress.snapTo((progress.value + towardOpen / widthPx).coerceIn(0f, 1f)) }
                                        },
                                    onDragStopped = { vel ->
                                        val towardOpenVel = if (pane.end) -vel else vel
                                        settle(DrawerMath.settle(progress.value, towardOpenVel, minFling))
                                    },
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) { RenderSpec(pane.spec, Modifier, onAction) }
                if (spec.elevationDp > 0f) {
                    val stripDp = spec.elevationDp * DrawerMath.shadowFraction(p)
                    if (stripDp > 0f) {
                        val dark = androidx.compose.ui.graphics.Color(0x52000000)
                        Box(
                            Modifier.align(align)
                                .offset { androidx.compose.ui.unit.IntOffset((p * widthPx * (if (pane.end) -1f else 1f)).toInt(), 0) }
                                .width(stripDp.dp).fillMaxHeight()
                                .background(
                                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        if (pane.end) listOf(androidx.compose.ui.graphics.Color.Transparent, dark) else listOf(dark, androidx.compose.ui.graphics.Color.Transparent),
                                    ),
                                )
                                .testTag("drawer-shadow-$i"),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One divider of a LinearLayout, padded at its two ends by `dividerPadding`. A colour is a 1dp line; a drawable
 * (shape, vector, bitmap) is drawn at its own size across the layout: its height on a vertical list, its width on a row.
 */
@Composable
private fun LinearDividerLine(dv: NativeSpec.LinearDividers, horizontalLine: Boolean) {
    if (dv.drawable.isNotEmpty()) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val density = androidx.compose.ui.platform.LocalDensity.current
        val drawable =
            remember(dv.drawable) {
                val ref = dv.drawable
                val id = com.morpho.core.render.MorphoResources.idOf(ctx, ref, "drawable").takeIf { it != 0 } ?: com.morpho.core.render.MorphoResources.idOf(ctx, ref, "mipmap")
                if (id == 0) null else androidx.core.content.ContextCompat.getDrawable(ctx, id)?.mutate()
            }
        if (drawable != null) {
            val thickPx = (if (horizontalLine) drawable.intrinsicHeight else drawable.intrinsicWidth).takeIf { it > 0 } ?: with(density) { 1.dp.roundToPx() }
            val thick = with(density) { thickPx.toDp() }
            val pad = dv.paddingDp.dp
            val box = if (horizontalLine) Modifier.fillMaxWidth().padding(horizontal = pad).height(thick) else Modifier.fillMaxHeight().padding(vertical = pad).width(thick)
            androidx.compose.foundation.Canvas(box.testTag("linear-divider")) {
                drawIntoCanvas { c ->
                    drawable.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                    drawable.draw(c.nativeCanvas)
                }
            }
            return
        }
    }
    val line = Modifier.background(androidx.compose.ui.graphics.Color(dv.argb))
    if (horizontalLine) {
        Box(Modifier.fillMaxWidth().padding(horizontal = dv.paddingDp.dp).height(dv.thicknessDp.dp).then(line).testTag("linear-divider"))
    } else {
        Box(Modifier.fillMaxHeight().padding(vertical = dv.paddingDp.dp).width(dv.thicknessDp.dp).then(line).testTag("linear-divider"))
    }
}

/**
 * A MaterialButtonToggleGroup: each button is checkable. In a single selection group a tap checks that button and
 * unchecks the rest (a tap on the checked one clears it unless `selectionRequired`); otherwise a tap toggles it. A
 * checked button takes the tonal secondary container colour. The action reports `index:checked`.
 */
@Composable
internal fun RenderToggleGroup(
    spec: NativeSpec.ToggleGroup,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    var checked by remember(spec) { androidx.compose.runtime.mutableStateOf(spec.checked) }
    val tonal = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
    val items: @Composable (Int, NativeSpec) -> Unit = { i, child ->
        val on = i in checked
        Box {
            val shown = if (on && child is NativeSpec.Button && child.containerArgb == null && child.containerRef == null) child.copy(containerArgb = tonal.toArgb()) else child
            RenderSpec(shown, Modifier, onAction)
            Box(
                Modifier.matchParentSize().testTag("toggle-$i").semantics { selected = on }.clickable {
                    val next = !on
                    if (!next && spec.selectionRequired && checked.size <= 1) return@clickable
                    checked = if (spec.singleSelection) (if (next) setOf(i) else emptySet()) else if (next) checked + i else checked - i
                    spec.action?.let { a -> onAction("$a:$i:$next") }
                },
            )
        }
    }
    if (spec.vertical) {
        Column(modifier, verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spec.spacingDp.dp)) { spec.buttons.forEachIndexed { i, c -> items(i, c) } }
    } else {
        Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spec.spacingDp.dp)) { spec.buttons.forEachIndexed { i, c -> items(i, opticalCentered(c)) } }
    }
}

/**
 * MaterialButton `opticalCenterEnabled` (vendor MaterialButton.OPTICAL_CENTER_RATIO = 0.11, applied only inside a
 * horizontal button group): the content shifts by 0.11 x ((left corner sizes) - (right corner sizes)) / 2, so an
 * asymmetric shape still reads centered. A per-corner size that is unset takes the uniform cornerRadius; with no
 * corners written at all the shape is symmetric and nothing shifts.
 */
private fun opticalCentered(child: NativeSpec): NativeSpec {
    val (button, style) = when (child) {
        is NativeSpec.Button -> child to null
        is NativeSpec.Styled -> (child.child as? NativeSpec.Button ?: return child) to child.style
        else -> return child
    }
    if (!button.opticalCenter) return child
    val corners = style?.cornerSizesDp.orEmpty()
    val base = style?.cornerDp ?: 0f
    if (corners.size < 4 && base <= 0f) return child
    fun c(i: Int) = corners.getOrElse(i) { -1f }.takeIf { it >= 0f } ?: base
    // cornerSizesDp order TL TR BR BL: (TL + BL - TR - BR) / 2 is the vendor's left-right corner difference.
    val diff = (c(0) + c(3) - c(1) - c(2)) / 2f
    val shift = (diff * 0.11f * 100f).toInt() / 100f
    if (shift == 0f) return child
    val shifted = button.copy(opticalCenterShiftDp = shift)
    return if (style != null) NativeSpec.Styled(shifted, style) else shifted
}

/**
 * The flex container laid out by hand, for what Compose's Row, Column and Flow layouts cannot do: wrap_reverse (lines
 * stack from the far cross edge) and layout_flexShrink (an overflowing line shrinks its children in proportion to
 * shrink x base size). The same pieces as the flex spec: basis, grow, justify, align items and self, align content,
 * layout_order (already in [order]) and the reverse directions.
 */
@Composable
private fun FlexLayoutBox(
    spec: NativeSpec.Flex,
    horizontal: Boolean,
    reversed: Boolean,
    order: List<Int>,
    modifier: Modifier,
    onAction: (String) -> Unit,
) {
    androidx.compose.ui.layout.Layout(
        content = { order.forEach { i -> RenderSpec(spec.children[i], Modifier, onAction) } },
        modifier = modifier,
    ) { measurables, constraints ->
        val plan = FlexMath.Input(
            horizontal = horizontal,
            reversed = reversed,
            wrap = spec.wrap != "nowrap",
            wrapReverse = spec.wrap == "wrap_reverse",
            justify = spec.justify,
            alignContent = spec.alignContent,
            mainMax = if (horizontal) (if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE) else (if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE),
            crossBounded = if (horizontal) constraints.hasBoundedHeight else constraints.hasBoundedWidth,
            crossMax = if (horizontal) (if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE) else (if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE),
            grows = order.map { spec.grows.getOrElse(it) { 0f } },
            shrinks = order.map { spec.shrinks.getOrElse(it) { -1f }.let { s -> if (s < 0f) 1f else s } },
            basisPercents = order.map { spec.basisPercents.getOrElse(it) { -1f } },
            aligns = order.map { (spec.alignSelfs.getOrElse(it) { "" }).takeIf { a -> a.isNotEmpty() && a != "auto" } ?: spec.alignItems },
        )
        // Compose measures each child once, so the planning pass reads base sizes through intrinsics
        // (the sanctioned pre-measure probe) and only then measures with the final flex sizes.
        val probe = 1_000_000
        val baseMain = measurables.map { m ->
            val cross = if (plan.crossMax != Int.MAX_VALUE) plan.crossMax else probe
            if (horizontal) m.maxIntrinsicWidth(cross) else m.maxIntrinsicHeight(cross)
        }
        val sized = FlexMath.layout(
            FlexMath.Input(plan.horizontal, plan.reversed, plan.wrap, plan.wrapReverse, plan.justify, plan.alignContent, plan.mainMax, plan.crossBounded, plan.crossMax, plan.grows, plan.shrinks, plan.basisPercents, plan.aligns, crossFill = if (horizontal) constraints.minHeight else constraints.minWidth),
            baseMain,
            baseMain.map { 0 },
        ) { i, mainSize ->
            val m = mainSize.coerceAtMost(probe)
            if (horizontal) measurables[i].minIntrinsicHeight(m) else measurables[i].minIntrinsicWidth(m)
        }
        val placeables = sized.items.mapIndexed { i, it ->
            val cf = it.crossFixed
            val c = if (horizontal) androidx.compose.ui.unit.Constraints(it.main, it.main, cf ?: 0, cf ?: plan.crossMax) else androidx.compose.ui.unit.Constraints(cf ?: 0, cf ?: plan.crossMax, it.main, it.main)
            measurables[i].measure(c)
        }
        val w = (if (horizontal) sized.mainExtent else sized.crossExtent).coerceIn(constraints.minWidth, constraints.maxWidth)
        val h = (if (horizontal) sized.crossExtent else sized.mainExtent).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(w, h) {
            sized.items.forEachIndexed { i, it ->
                if (horizontal) placeables[i].place(it.mainPos, it.crossPos) else placeables[i].place(it.crossPos, it.mainPos)
            }
        }
    }
}


/**
 * GridView.determineColumns for an auto_fit grid that is not stretching its columns: n = (available + spacing) / (column + spacing),
 * every column keeps the requested width, and [GridViewStretchArrangement] places the leftover room.
 */
internal class GridViewStretchCells(private val column: androidx.compose.ui.unit.Dp, @Suppress("unused") private val mode: String) : androidx.compose.foundation.lazy.grid.GridCells {
    override fun androidx.compose.ui.unit.Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val w = column.roundToPx()
        val n = ((availableSize + spacing) / (w + spacing).coerceAtLeast(1)).coerceAtLeast(1)
        return List(n) { w }
    }
}

/**
 * GridView stretchMode placement: none keeps the requested gap and leaves the leftover at the end; spacingWidth adds leftover / (n - 1)
 * to each gap between columns; spacingWidthUniform adds leftover / (n + 1) to every gap, the edges included.
 */
internal class GridViewStretchArrangement(override val spacing: androidx.compose.ui.unit.Dp, private val mode: String) : androidx.compose.foundation.layout.Arrangement.Horizontal {
    override fun androidx.compose.ui.unit.Density.arrange(
        totalSize: Int,
        sizes: IntArray,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        outPositions: IntArray,
    ) {
        val n = sizes.size
        val req = spacing.roundToPx()
        val left = totalSize - sizes.sum() - (n - 1).coerceAtLeast(0) * req
        val gap =
            when (mode) {
                "spacingWidth" -> if (n > 1) req + left / (n - 1) else req
                "spacingWidthUniform" -> req + left / (n + 1)
                else -> req
            }
        var x = if (mode == "spacingWidthUniform") gap else 0
        for (i in 0 until n) {
            outPositions[i] = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) x else totalSize - x - sizes[i]
            x += sizes[i] + gap
        }
    }
}


/**
 * LinearLayout measureWithLargestChild (horizontal). Vendor measureHorizontal: when the width is not exact, every child counts as the
 * widest child toward the total and weighted children are re-measured to exactly that width; with an exact width the flag changes nothing
 * and weights share the room left by the unweighted children.
 */
@Composable
private fun LargestChildRow(spec: NativeSpec.Row, modifier: Modifier, onAction: (String) -> Unit) {
    androidx.compose.ui.layout.Layout(
        content = { spec.children.forEach { c -> androidx.compose.foundation.layout.Box { RenderSpec(c, Modifier, onAction) } } },
        modifier = modifier,
    ) { ms, cons ->
        val weights = spec.children.map { weightOf(it) ?: 0f }
        val loose = androidx.compose.ui.unit.Constraints(0, if (cons.hasBoundedWidth) cons.maxWidth else androidx.compose.ui.unit.Constraints.Infinity, 0, if (cons.hasBoundedHeight) cons.maxHeight else androidx.compose.ui.unit.Constraints.Infinity)
        val placeables: List<androidx.compose.ui.layout.Placeable>
        val total: Int
        if (cons.hasFixedWidth) {
            val natural = ms.mapIndexed { i, m -> if (weights[i] > 0f) null else m.measure(loose) }
            val left = (cons.maxWidth - natural.sumOf { it?.width ?: 0 }).coerceAtLeast(0)
            val sum = weights.sum()
            var given = 0
            var seen = 0f
            val lastWeighted = weights.indexOfLast { it > 0f }
            placeables = ms.mapIndexed { i, m ->
                natural[i] ?: run {
                    seen += weights[i]
                    val w = if (i == lastWeighted) left - given else (left * seen / sum).toInt() - given
                    given += w
                    m.measure(androidx.compose.ui.unit.Constraints(w, w, 0, loose.maxHeight))
                }
            }
            total = cons.maxWidth
        } else {
            // Compose measures a child once, so the natural width comes from its intrinsic width.
            val largest = (ms.maxOfOrNull { it.maxIntrinsicWidth(loose.maxHeight) } ?: 0).coerceAtMost(loose.maxWidth)
            placeables = ms.mapIndexed { i, m -> if (weights[i] > 0f) m.measure(androidx.compose.ui.unit.Constraints(largest, largest, 0, loose.maxHeight)) else m.measure(loose) }
            total = largest * ms.size
        }
        val w = total.coerceIn(cons.minWidth, cons.maxWidth)
        val h = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(cons.minHeight, cons.maxHeight)
        val xs = IntArray(placeables.size)
        layout(w, h) {
            with(hArrangement(spec.gravity)) { arrange(w, IntArray(placeables.size) { placeables[it].width }, layoutDirection, xs) }
            val v = vAlign(spec.gravity)
            placeables.forEachIndexed { i, p -> p.placeRelative(xs[i], v.align(p.height, h)) }
        }
    }
}


/** LinearLayout measureWithLargestChild (vertical): mirror of [LargestChildRow] on the height axis (vendor measureVertical). */
@Composable
private fun LargestChildColumn(spec: NativeSpec.Column, modifier: Modifier, onAction: (String) -> Unit) {
    androidx.compose.ui.layout.Layout(
        content = { spec.children.forEach { c -> androidx.compose.foundation.layout.Box { RenderSpec(c, Modifier, onAction) } } },
        modifier = modifier,
    ) { ms, cons ->
        val weights = spec.children.map { weightOf(it) ?: 0f }
        val loose = androidx.compose.ui.unit.Constraints(0, if (cons.hasBoundedWidth) cons.maxWidth else androidx.compose.ui.unit.Constraints.Infinity, 0, if (cons.hasBoundedHeight) cons.maxHeight else androidx.compose.ui.unit.Constraints.Infinity)
        val placeables: List<androidx.compose.ui.layout.Placeable>
        val total: Int
        if (cons.hasFixedHeight) {
            val natural = ms.mapIndexed { i, m -> if (weights[i] > 0f) null else m.measure(loose) }
            val left = (cons.maxHeight - natural.sumOf { it?.height ?: 0 }).coerceAtLeast(0)
            val sum = weights.sum()
            var given = 0
            var seen = 0f
            val lastWeighted = weights.indexOfLast { it > 0f }
            placeables = ms.mapIndexed { i, m ->
                natural[i] ?: run {
                    seen += weights[i]
                    val h = if (i == lastWeighted) left - given else (left * seen / sum).toInt() - given
                    given += h
                    m.measure(androidx.compose.ui.unit.Constraints(0, loose.maxWidth, h, h))
                }
            }
            total = cons.maxHeight
        } else {
            val largest = (ms.maxOfOrNull { it.maxIntrinsicHeight(loose.maxWidth) } ?: 0).coerceAtMost(loose.maxHeight)
            placeables = ms.mapIndexed { i, m -> if (weights[i] > 0f) m.measure(androidx.compose.ui.unit.Constraints(0, loose.maxWidth, largest, largest)) else m.measure(loose) }
            total = largest * ms.size
        }
        val h = total.coerceIn(cons.minHeight, cons.maxHeight)
        val w = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(cons.minWidth, cons.maxWidth)
        val ys = IntArray(placeables.size)
        layout(w, h) {
            with(vArrangement(spec.gravity)) { arrange(h, IntArray(placeables.size) { placeables[it].height }, ys) }
            val a = hAlign(spec.gravity)
            placeables.forEachIndexed { i, p -> p.placeRelative(a.align(p.width, w, layoutDirection), ys[i]) }
        }
    }
}


/** A ViewStub made visible: inflate its layout resource where the stub sat. */
@Composable
internal fun RenderInflated(spec: NativeSpec.Inflated, modifier: Modifier = Modifier) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val layoutId = remember(spec.layout) { com.morpho.core.render.MorphoResources.idOf(ctx, spec.layout, "layout") }
    if (layoutId != 0) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { c -> android.view.LayoutInflater.from(c).inflate(layoutId, null) },
            modifier = modifier.testTag("stub-inflated"),
        )
    }
}
