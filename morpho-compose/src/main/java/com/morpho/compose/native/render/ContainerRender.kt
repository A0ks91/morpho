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

@Composable
internal fun RenderTable(
    spec: NativeSpec.Table,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val columns = remember(spec) { spec.rows.maxOfOrNull { r -> r.maxOf { it.column + it.span } } ?: 0 }
    androidx.compose.ui.layout.Layout(
        content = { spec.rows.forEach { row -> row.forEach { RenderSpec(it.spec, Modifier, onAction) } } },
        modifier = m,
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
    m: Modifier,
    onAction: (String) -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    androidx.compose.ui.layout.Layout(
        content = { spec.children.forEach { RenderSpec(it.spec, Modifier, onAction) } },
        modifier = m,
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
    m: Modifier,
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
        Box(m, contentAlignment = align) { RenderSpec(spec.children[index], Modifier, onAction) }
    } else {
        val slide = spec.animation == "slide"
        androidx.compose.animation.AnimatedContent(
            targetState = index,
            modifier = m,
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
    m: Modifier,
    onAction: (String) -> Unit,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val columns = remember(spec) { spec.cells.maxOfOrNull { it.column + it.columnSpan } ?: 0 }
    val rows = remember(spec) { spec.cells.maxOfOrNull { it.row + it.rowSpan } ?: 0 }
    androidx.compose.ui.layout.Layout(
        content = { spec.cells.forEach { RenderSpec(it.spec, Modifier, onAction) } },
        modifier = m,
    ) { measurables, constraints ->
        val wanted = measurables.map { it.maxIntrinsicWidth(constraints.maxHeight.coerceAtMost(INTRINSIC_HEIGHT)) }
        val widths = TableSolver.columnWidths(columns, spec.cells.mapIndexed { i, c -> Triple(c.column, c.columnSpan, wanted[i]) })
        val xs = IntArray(columns + 1).also { for (i in 0 until columns) it[i + 1] = it[i] + widths[i] }
        val placeables =
            spec.cells.mapIndexed { i, c ->
                val cw = xs[minOf(columns, c.column + c.columnSpan)] - xs[c.column]
                measurables[i].measure(androidx.compose.ui.unit.Constraints(minWidth = cw, maxWidth = cw))
            }
        val heights = TableSolver.columnWidths(rows, spec.cells.mapIndexed { i, c -> Triple(c.row, c.rowSpan, placeables[i].height) })
        val ys = IntArray(rows + 1).also { for (i in 0 until rows) it[i + 1] = it[i] + heights[i] }
        val width = xs[columns].coerceIn(constraints.minWidth, maxOf(if (constraints.hasBoundedWidth) constraints.maxWidth else xs[columns], constraints.minWidth))
        val height = ys[rows].coerceIn(constraints.minHeight, maxOf(if (constraints.hasBoundedHeight) constraints.maxHeight else ys[rows], constraints.minHeight))
        layout(width, height) {
            spec.cells.forEachIndexed { i, c ->
                val cw = xs[minOf(columns, c.column + c.columnSpan)] - xs[c.column]
                placeables[i].place(if (rtl) xs[columns] - xs[c.column] - cw else xs[c.column], ys[c.row])
            }
        }
    }
}
