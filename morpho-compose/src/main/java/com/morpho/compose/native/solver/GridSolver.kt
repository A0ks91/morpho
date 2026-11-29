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

    /** Horizontal and vertical alignment of a cell child; [NONE] means no `layout_gravity` on that axis. */
    public const val NONE: Int = -1
    public const val LOW: Int = 0
    public const val CENTER: Int = 1
    public const val HIGH: Int = 2
    public const val FILL: Int = 3

    /**
     * Reads a `layout_gravity` value on one axis. Physical terms: [LOW] is left or top, [HIGH] is right or bottom.
     * `start` and `end` follow [rtl]. `center` and `fill` apply to both axes.
     */
    public fun align(
        gravity: String,
        horizontal: Boolean,
        rtl: Boolean,
    ): Int {
        var result = NONE
        for (raw in gravity.split('|')) {
            val g = raw.trim().lowercase()
            val r =
                if (horizontal) {
                    when (g) {
                        "left" -> LOW
                        "right" -> HIGH
                        "start" -> if (rtl) HIGH else LOW
                        "end" -> if (rtl) LOW else HIGH
                        "center_horizontal", "center" -> CENTER
                        "fill_horizontal", "fill" -> FILL
                        else -> NONE
                    }
                } else {
                    when (g) {
                        "top" -> LOW
                        "bottom" -> HIGH
                        "center_vertical", "center" -> CENTER
                        "fill_vertical", "fill" -> FILL
                        else -> NONE
                    }
                }
            if (r != NONE) result = r
        }
        return result
    }

    /**
     * A weight for each line (column or row): the largest weight among cells that sit in only that line. A cell that
     * spans several lines and has weight shares it equally among them when none of them has a weight of its own.
     * [cells] are (first line, span, weight).
     */
    public fun lineWeights(
        lines: Int,
        cells: List<Triple<Int, Int, Float>>,
    ): FloatArray {
        val w = FloatArray(lines)
        for ((c, s, weight) in cells) if (s == 1 && c in 0 until lines) w[c] = maxOf(w[c], weight)
        for ((c, s, weight) in cells) {
            if (s <= 1 || weight <= 0f) continue
            val end = minOf(lines, c + s)
            if (c !in 0 until end || (c until end).any { w[it] > 0f }) continue
            for (i in c until end) w[i] = weight / (end - c)
        }
        return w
    }

    /** Hands [available] minus the current total to the lines with a weight, in proportion; the last weighted line takes the rounding. */
    public fun spread(
        sizes: IntArray,
        weights: FloatArray,
        available: Int,
    ): IntArray {
        val out = sizes.copyOf()
        val extra = available - out.sum()
        val total = weights.sum()
        if (extra <= 0 || total <= 0f) return out
        var given = 0
        var last = -1
        for (i in out.indices) {
            if (weights[i] <= 0f) continue
            val share = (extra * (weights[i] / total)).toInt()
            out[i] += share
            given += share
            last = i
        }
        if (last >= 0) out[last] += extra - given
        return out
    }

    /** Where a child of [size] sits inside a cell of [room] for [alignment] (a [NONE] or [FILL] child starts at 0). */
    public fun offset(
        alignment: Int,
        room: Int,
        size: Int,
    ): Int =
        when (alignment) {
            CENTER -> (room - size) / 2
            HIGH -> room - size
            else -> 0
        }
}
