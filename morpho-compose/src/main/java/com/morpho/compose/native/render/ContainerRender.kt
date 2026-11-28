package com.morpho.compose.nativeui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
internal fun RenderColumn(
    spec: NativeSpec.Column,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Column(
        m,
        verticalArrangement = vArrangement(spec.gravity),
        horizontalAlignment = hAlign(spec.gravity),
    ) {
        spec.children.forEach { c -> RenderSpec(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
    }
}

@Composable
internal fun RenderRow(
    spec: NativeSpec.Row,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Row(
        m,
        horizontalArrangement = hArrangement(spec.gravity),
        verticalAlignment = vAlign(spec.gravity),
    ) {
        spec.children.forEach { c -> RenderSpec(c, weightOf(c)?.let { Modifier.weight(it) } ?: Modifier, onAction) }
    }
}

@Composable
internal fun RenderConstraintBox(
    spec: NativeSpec.ConstraintBox,
    m: Modifier,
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
        modifier = m,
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

@Composable
internal fun RenderItemList(
    spec: NativeSpec.ItemList,
    m: Modifier,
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
    val data = if (spec.reverse) items.asReversed() else items
    val keyOf = remember(data) { stableItemKeys(data) }
    when {
        spec.kind == NativeSpec.ListKind.GRID && spec.vertical ->
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns =
                    androidx.compose.foundation.lazy.grid.GridCells
                        .Fixed(spec.spans),
                modifier = m,
            ) { items(data.size, key = keyOf) { itemContent(data[it]) } }
        spec.kind == NativeSpec.ListKind.GRID ->
            androidx.compose.foundation.lazy.grid.LazyHorizontalGrid(
                rows =
                    androidx.compose.foundation.lazy.grid.GridCells
                        .Fixed(spec.spans),
                modifier = m,
            ) { items(data.size, key = keyOf) { itemContent(data[it]) } }
        spec.vertical ->
            androidx.compose.foundation.lazy
                .LazyColumn(m) { items(data.size, key = keyOf) { itemContent(data[it]) } }
        else ->
            androidx.compose.foundation.lazy
                .LazyRow(m) { items(data.size, key = keyOf) { itemContent(data[it]) } }
    }
}

@Composable
internal fun RenderHScroll(
    spec: NativeSpec.HScroll,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Box(m.horizontalScroll(rememberScrollState())) { RenderSpec(spec.child, Modifier, onAction) }
}

@Composable
internal fun RenderBox(
    spec: NativeSpec.Box,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Box(m, contentAlignment = boxAlign(spec.gravity)) { spec.children.forEach { RenderSpec(it, Modifier, onAction) } }
}

@Composable
internal fun RenderScroll(
    spec: NativeSpec.Scroll,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    Box(m.verticalScroll(rememberScrollState())) { RenderSpec(spec.child, Modifier, onAction) }
}

@Composable
internal fun RenderPager(
    spec: NativeSpec.Pager,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    if (spec.pages.isEmpty()) return
    val state = androidx.compose.foundation.pager.rememberPagerState { spec.pages.size }
    androidx.compose.foundation.pager.HorizontalPager(
        state = state,
        modifier = m,
        userScrollEnabled = spec.swipeEnabled,
    ) { page -> RenderSpec(spec.pages[page], Modifier, onAction) }
}
