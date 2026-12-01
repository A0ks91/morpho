package com.morpho.compose.nativeui

/**
 * The flexbox line math, kept free of Compose so it can be tested with plain numbers: line breaking, grow and shrink,
 * justify, align items, align content and the wrap_reverse / reverse mirrors.
 */
internal object FlexMath {
    class Input(
        val horizontal: Boolean,
        val reversed: Boolean,
        val wrap: Boolean,
        val wrapReverse: Boolean,
        val justify: String,
        val alignContent: String,
        /** Main axis space in px, [Int.MAX_VALUE] when unbounded. */
        val mainMax: Int,
        val crossBounded: Boolean,
        val crossMax: Int,
        val grows: List<Float>,
        val shrinks: List<Float>,
        val basisPercents: List<Float>,
        val aligns: List<String>,
        /** The cross size the container is asked to fill at least (0 = none); spare room feeds align content. */
        val crossFill: Int = 0,
    )

    class Item(val main: Int, val crossFixed: Int?, val mainPos: Int, val crossPos: Int)

    class Result(val items: List<Item>, val mainExtent: Int, val crossExtent: Int, val lines: List<List<Int>>)

    fun layout(
        plan: Input,
        baseMain: List<Int>,
        baseCross: List<Int>,
        measureCross: (index: Int, main: Int) -> Int,
    ): Result {
        val n = baseMain.size
        val finite = plan.mainMax != Int.MAX_VALUE
        val base = IntArray(n) { i -> if (plan.basisPercents[i] >= 0f && finite) (plan.mainMax * plan.basisPercents[i]).toInt() else baseMain[i] }
        val lines = mutableListOf<MutableList<Int>>()
        var cur = mutableListOf<Int>()
        var sum = 0
        for (i in 0 until n) {
            if (plan.wrap && finite && cur.isNotEmpty() && sum + base[i] > plan.mainMax) {
                lines += cur
                cur = mutableListOf()
                sum = 0
            }
            cur += i
            sum += base[i]
        }
        if (cur.isNotEmpty()) lines += cur
        val main = IntArray(n) { base[it] }
        var anyGrow = false
        for (line in lines) {
            if (!finite) continue
            val used = line.sumOf { base[it] }
            val free = plan.mainMax - used
            if (free > 0) {
                val totalGrow = line.sumOf { plan.grows[it].toDouble() }
                if (totalGrow > 0.0) {
                    anyGrow = true
                    line.forEach { main[it] = base[it] + (free * plan.grows[it] / totalGrow).toInt() }
                }
            } else if (free < 0) {
                val weights = line.map { plan.shrinks[it].toDouble() * base[it] }
                val total = weights.sum()
                if (total > 0.0) line.forEachIndexed { k, it -> main[it] = (base[it] + free * weights[k] / total).toInt().coerceAtLeast(0) }
            }
        }
        val cross = IntArray(n) { measureCross(it, main[it]) }
        val lineCross = lines.map { l -> l.maxOf { cross[it] } }
        val lineUsed = lines.map { l -> l.sumOf { main[it] } }
        val totalCross = lineCross.sum()
        val containerCross = maxOf(totalCross, plan.crossFill)
        val mainExtent =
            if (finite && (plan.justify != "flex_start" || anyGrow)) plan.mainMax else lineUsed.maxOrNull() ?: 0
        // Align content: spare cross room among the lines.
        val spare = containerCross - totalCross
        val count = lines.size
        var lineStart = 0f
        var lineGap = 0f
        when (plan.alignContent) {
            "flex_end" -> lineStart = spare.toFloat()
            "center" -> lineStart = spare / 2f
            "space_between" -> if (count > 1) lineGap = spare.toFloat() / (count - 1)
            "space_around" -> if (count > 0) { lineGap = spare.toFloat() / count; lineStart = lineGap / 2f }
            "space_evenly" -> if (count > 0) { lineGap = spare.toFloat() / (count + 1); lineStart = lineGap }
        }
        val out = arrayOfNulls<Item>(n)
        var crossCursor = lineStart
        lines.forEachIndexed { li, line ->
            val free2 = (mainExtent - lineUsed[li]).coerceAtLeast(0)
            var start = 0f
            var gap = 0f
            val k = line.size
            when (plan.justify) {
                "flex_end" -> start = free2.toFloat()
                "center" -> start = free2 / 2f
                "space_between" -> if (k > 1) gap = free2.toFloat() / (k - 1)
                "space_around" -> { gap = free2.toFloat() / k; start = gap / 2f }
                "space_evenly" -> { gap = free2.toFloat() / (k + 1); start = gap }
            }
            var cursor = start
            line.forEach { i ->
                val stretch = plan.aligns[i] == "stretch"
                val size = if (stretch) lineCross[li] else cross[i]
                var cp =
                    when (plan.aligns[i]) {
                        "flex_end" -> crossCursor + (lineCross[li] - size)
                        "center" -> crossCursor + (lineCross[li] - size) / 2f
                        else -> crossCursor
                    }
                if (plan.wrapReverse) cp = containerCross - cp - size
                var mp = cursor
                if (plan.reversed) mp = mainExtent - mp - main[i]
                out[i] = Item(main[i], if (stretch) lineCross[li] else null, mp.toInt(), cp.toInt())
                cursor += main[i] + gap
            }
            crossCursor += lineCross[li] + lineGap
        }
        return Result(out.map { it!! }, mainExtent, containerCross, lines)
    }
}
