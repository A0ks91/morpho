package com.morpho.compose.nativeui

/** Where each GridLayout child goes. Pure (no Compose), so it is unit-testable. */
public object GridSolver {
    /** A child's wishes: [row] and [column] when `layout_row` or `layout_column` is set (null = automatic), plus its spans. */
    public data class Item(
        val row: Int?,
        val column: Int?,
        val rowSpan: Int = 1,
        val columnSpan: Int = 1,
    )

    public data class Cell(
        val row: Int,
        val column: Int,
        val rowSpan: Int,
        val columnSpan: Int,
    )

    /**
     * Android's auto placement. A horizontal grid fills left to right and wraps after [columnCount] columns; a vertical
     * one fills top to bottom and wraps after [rowCount] rows. A count of 0 means unlimited. An explicit row or column
     * pins that axis, and a cell that would overlap or overflow moves on to the next free spot.
     */
    public fun place(
        items: List<Item>,
        columnCount: Int,
        rowCount: Int,
        vertical: Boolean,
    ): List<Cell> {
        // Work in "lines": a horizontal grid has rows as lines, a vertical one has columns as lines.
        val limit = if (vertical) rowCount else columnCount
        val lineLimit = if (limit > 0) limit else Int.MAX_VALUE
        val used = HashSet<Long>()

        fun key(line: Int, pos: Int) = line.toLong() * 1_000_003L + pos

        fun free(line: Int, pos: Int, lineSpan: Int, posSpan: Int): Boolean {
            if (pos + posSpan > lineLimit) return false
            for (l in line until line + lineSpan) for (q in pos until pos + posSpan) if (key(l, q) in used) return false
            return true
        }
        var line = 0
        var pos = 0
        return items.map { item ->
            val lineSpan = (if (vertical) item.columnSpan else item.rowSpan).coerceAtLeast(1)
            val posSpan = (if (vertical) item.rowSpan else item.columnSpan).coerceAtLeast(1).coerceAtMost(lineLimit)
            val wantLine = if (vertical) item.column else item.row
            val wantPos = if (vertical) item.row else item.column
            var l = wantLine ?: line
            var q = wantPos ?: pos
            if (wantLine != null && wantPos == null && l != line) q = 0
            var guard = 0
            while (!free(l, q, lineSpan, posSpan) && guard++ < 100_000) {
                if (wantPos != null) {
                    l++
                } else {
                    q++
                    if (q + posSpan > lineLimit) {
                        q = 0
                        if (wantLine == null) l++ else l++
                    }
                }
            }
            for (a in l until l + lineSpan) for (b in q until q + posSpan) used += key(a, b)
            line = l
            pos = q + posSpan
            if (pos >= lineLimit) {
                pos = 0
                line = l + 1
            }
            if (vertical) Cell(row = q, column = l, rowSpan = posSpan, columnSpan = lineSpan) else Cell(row = l, column = q, rowSpan = lineSpan, columnSpan = posSpan)
        }
    }
}
