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
     * Fits column [widths] to [available] the way Android's TableLayout does (`mutateColumnsWidth`): one pass, the
     * shortfall or spare room divided by the number of columns named (whole pixels, the remainder is dropped), each named
     * column that exists takes that share. Named columns that do not exist hand their share to the ones that do
     * (a quirk kept as is: a stretch share larger than a column's width zeroes it). A shrunk column never goes below
     * zero, and nothing is taken from other columns when one runs out. [stretch] and [shrink] are `stretchColumns` and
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
        val spec = if (available < total) shrink else if (available > total) stretch else return out
        if (spec.isBlank()) return out
        val set = columnSet(spec)
        val length = out.size
        val count = if (set == null) length else set.size
        if (count == 0) return out
        var extra = (available - total) / count
        if (set == null) {
            for (i in 0 until length) out[i] = maxOf(0, out[i] + extra)
            return out
        }
        var skipped = 0
        for (c in set) if (c < length) out[c] += extra else skipped++
        if (skipped > 0 && skipped < count) {
            extra = skipped * extra / (count - skipped)
            for (c in set) if (c < length) out[c] = if (extra > out[c]) 0 else out[c] + extra
        }
        for (i in out.indices) if (out[i] < 0) out[i] = 0
        return out
    }
}
