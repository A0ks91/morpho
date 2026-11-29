package com.morpho.compose.nativeui

/** Column widths for a TableLayout: a column is as wide as its widest single cell, and a spanning cell widens its columns only if they are too narrow together. */
public object TableSolver {
    /** [cells] are (first column, span, wanted width). Returns one width per column. */
    public fun columnWidths(
        columns: Int,
        cells: List<Triple<Int, Int, Int>>,
    ): IntArray {
        val w = IntArray(columns)
        for ((c, s, width) in cells) if (s == 1 && c in 0 until columns) w[c] = maxOf(w[c], width)
        for ((c, s, width) in cells.filter { it.second > 1 }.sortedBy { it.second }) {
            val end = minOf(columns, c + s)
            if (c !in 0 until end) continue
            val have = (c until end).sumOf { w[it] }
            val extra = width - have
            if (extra <= 0) continue
            val n = end - c
            for (i in c until end) w[i] += extra / n
            w[end - 1] += extra % n
        }
        return w
    }
}
