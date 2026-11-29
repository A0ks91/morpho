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

    /** "0,2" -> {0,2}; "*" -> every column (null); blank or junk -> empty. */
    public fun columnSet(spec: String): Set<Int>? {
        val s = spec.trim()
        if (s == "*" || s.split(',').any { it.trim() == "*" }) return null
        return s.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it >= 0 }.toSet()
    }

    /**
     * Fits column [widths] to [available]: spare room goes equally to the stretch columns, a shortfall is taken
     * equally from the shrink columns (never below zero). [stretch] and [shrink] are `stretchColumns` and
     * `shrinkColumns` strings.
     */
    public fun fit(
        widths: IntArray,
        available: Int,
        stretch: String,
        shrink: String,
    ): IntArray {
        val out = widths.copyOf()
        val total = out.sum()
        fun members(spec: String): List<Int> {
            if (spec.isBlank()) return emptyList()
            val set = columnSet(spec)
            return out.indices.filter { set == null || it in set }
        }
        if (available > total) {
            val cols = members(stretch)
            if (cols.isEmpty()) return out
            val extra = available - total
            for (c in cols) out[c] += extra / cols.size
            out[cols.last()] += extra % cols.size
        } else if (available < total) {
            var deficit = total - available
            var cols = members(shrink)
            while (deficit > 0 && cols.isNotEmpty()) {
                val share = maxOf(1, deficit / cols.size)
                for (c in cols) {
                    val take = minOf(share, out[c], deficit)
                    out[c] -= take
                    deficit -= take
                    if (deficit == 0) break
                }
                cols = cols.filter { out[it] > 0 }
            }
        }
        return out
    }
}
