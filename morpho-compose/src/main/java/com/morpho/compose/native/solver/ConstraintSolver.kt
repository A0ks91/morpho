package com.morpho.compose.nativeui

/** Places children by their constraints. Pure (no Compose), so it is unit-testable. */
public object ConstraintSolver {
    /**
     * Handles anchors, bias, match-constraint spans, percent sizes, dimension ratio, spread / spread_inside / packed
     * chains with weights, guidelines and barriers. Baseline alignment aligns to a target's baseline when both report one. Unresolvable or cyclic targets
     * fall back to the parent, so bad input never hangs or throws.
     *
     * @param measure size of a child given an exact width/height (null means wrap), as (w, h).
     */
    public fun solve(
        rules: List<ConstraintRule>,
        parentW: Int,
        parentH: Int,
        baselineOf: (index: Int) -> Int = { -1 },
        measure: (index: Int, exactW: Int?, exactH: Int?) -> Pair<Int, Int>,
    ): List<Placed> {
        val byId = rules.withIndex().associate { it.value.id to it.index }
        val out = arrayOfNulls<Placed>(rules.size)

        fun fallback(e: Edge) =
            when (e) {
                Edge.LEFT, Edge.TOP -> 0
                Edge.RIGHT -> parentW
                Edge.BOTTOM -> parentH
            }

        fun edge(a: Anchor): Int? {
            if (a.target == PARENT) return fallback(a.edge)
            val p = out[byId[a.target] ?: return fallback(a.edge)] ?: return null
            return when (a.edge) {
                Edge.LEFT -> p.x
                Edge.RIGHT -> p.x + p.w
                Edge.TOP -> p.y
                Edge.BOTTOM -> p.y + p.h
            }
        }

        fun lo(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.left else r.top

        fun hi(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.right else r.bottom

        fun isMatch(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.matchWidth else r.matchHeight

        fun style(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.hStyle else r.vStyle

        fun weight(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.hWeight else r.vWeight

        fun bias(
            r: ConstraintRule,
            ax: Int,
        ) = if (ax == 0) r.hBias else r.vBias

        fun parentSize(ax: Int) = if (ax == 0) parentW else parentH

        // Chains: a mutual pair of anchors (a.hi -> b.lo and b.lo -> a.hi) links two views on an axis.
        val chainNext = Array(2) { IntArray(rules.size) { -1 } }
        val chainPrev = Array(2) { IntArray(rules.size) { -1 } }
        for (ax in 0..1) {
            for ((i, r) in rules.withIndex()) {
                val h = hi(r, ax) ?: continue
                val j = byId[h.target] ?: continue
                val l = lo(rules[j], ax) ?: continue
                val wantLo = if (ax == 0) Edge.LEFT else Edge.TOP
                val wantHi = if (ax == 0) Edge.RIGHT else Edge.BOTTOM
                if (j != i &&
                    h.edge == wantLo &&
                    l.target == r.id &&
                    l.edge == wantHi &&
                    chainNext[ax][i] == -1 &&
                    chainPrev[ax][j] == -1
                ) {
                    chainNext[ax][i] = j
                    chainPrev[ax][j] = i
                }
            }
        }
        val chains =
            Array(2) { ax ->
                val seen = HashSet<Int>()
                rules.indices.filter { chainPrev[ax][it] == -1 && chainNext[ax][it] != -1 }.map { head ->
                    val m = ArrayList<Int>()
                    var k = head
                    while (k != -1 && seen.add(k)) {
                        m += k
                        k = chainNext[ax][k]
                    }
                    m
                }
            }
        val memberOf = Array(2) { IntArray(rules.size) { -1 } } // chain index per axis
        for (ax in 0..1) chains[ax].forEachIndexed { ci, m -> m.forEach { memberOf[ax][it] = ci } }
        val chainPos = Array(2) { arrayOfNulls<Pair<Int, Int>>(rules.size) } // (position, size)

        fun tryChain(
            ax: Int,
            ci: Int,
        ): Boolean {
            val m = chains[ax][ci]
            if (m.any { chainPos[ax][it] != null }) return true
            val a = lo(rules[m.first()], ax)?.let { edge(it) } ?: return false
            val b = hi(rules[m.last()], ax)?.let { edge(it) } ?: return false
            val avail = b - a
            val sizes =
                IntArray(m.size) { k ->
                    val r = rules[m[k]]
                    val wrap = measure(m[k], null, null)
                    if (isMatch(r, ax)) {
                        -1
                    } else if (ax == 0) {
                        wrap.first
                    } else {
                        wrap.second
                    }
                }
            val weights =
                FloatArray(m.size) { k ->
                    if (sizes[k] ==
                        -1
                    ) {
                        rules[m[k]].let { r -> weight(r, ax).takeIf { it > 0f } ?: 1f }
                    } else {
                        0f
                    }
                }
            val fixed = sizes.filter { it >= 0 }.sum()
            val wsum = weights.sum()
            for (k in sizes.indices) if (sizes[k] == -1) sizes[k] = (((avail - fixed).coerceAtLeast(0)) * weights[k] / wsum).toInt()
            val free = (avail - sizes.sum()).coerceAtLeast(0)
            val head = rules[m.first()]
            val gap: Float
            var cursor: Float
            when (style(head, ax)) {
                1 -> {
                    gap =
                        if (m.size >
                            1
                        ) {
                            free.toFloat() / (m.size - 1)
                        } else {
                            0f
                        }
                    ; cursor = if (m.size > 1) a.toFloat() else a + free * bias(head, ax)
                }
                2 -> {
                    gap = 0f
                    cursor = a + free * bias(head, ax)
                }
                else -> {
                    gap = free.toFloat() / (m.size + 1)
                    cursor = a + gap
                }
            }
            for (k in m.indices) {
                chainPos[ax][m[k]] = cursor.toInt() to sizes[k]
                cursor += sizes[k] + gap
            }
            return true
        }

        /** (position, exact size or null) for one axis, or null while a target is unresolved. */
        fun axis(
            r: ConstraintRule,
            ax: Int,
            i: Int,
            wrapSize: Int,
        ): Pair<Int, Int?>? {
            chainPos[ax][i]?.let { return it.first to it.second }
            if (memberOf[ax][i] >= 0) return null
            val match = isMatch(r, ax)
            val percent = if (ax == 0) r.widthPercent else r.heightPercent
            val a = lo(r, ax)?.let { edge(it) ?: return null }
            val b = hi(r, ax)?.let { edge(it) ?: return null }
            if (match && percent > 0f) {
                val size = (parentSize(ax) * percent).toInt()
                val pos =
                    when {
                        a != null && b != null -> a + (((b - a) - size) * bias(r, ax)).toInt()
                        a != null -> a
                        b != null -> b - size
                        else -> 0
                    }
                return pos to size
            }
            return when {
                a != null && b != null ->
                    if (match) a to (b - a).coerceAtLeast(0) else (a + (((b - a) - wrapSize) * bias(r, ax)).toInt()) to null
                a != null -> a to null
                b != null -> (b - wrapSize) to null
                else -> 0 to null
            }
        }

        fun placeGuide(
            i: Int,
            g: Guide,
        ) {
            val total = if (g.vertical) parentW else parentH
            val pos = g.begin ?: g.end?.let { total - it } ?: ((g.percent ?: 0f) * total).toInt()
            out[i] = if (g.vertical) Placed(pos, 0, 0, parentH) else Placed(0, pos, parentW, 0)
        }

        var remaining = rules.indices.toMutableList()
        var guard = rules.size * 2 + 4
        while (remaining.isNotEmpty() && guard-- > 0) {
            for (ax in 0..1) for (ci in chains[ax].indices) tryChain(ax, ci)
            val next = mutableListOf<Int>()
            for (i in remaining) {
                val r = rules[i]
                r.guide?.let {
                    placeGuide(i, it)
                    continue
                }
                r.barrier?.let { b ->
                    val refs = b.refs.mapNotNull { byId[it] }
                    if (refs.any { out[it] == null }) {
                        next += i
                        continue
                    }
                    val ps = refs.map { out[it]!! }
                    val pos =
                        if (ps.isEmpty()) {
                            fallback(b.side)
                        } else {
                            when (b.side) {
                                Edge.LEFT -> ps.minOf { it.x }
                                Edge.RIGHT -> ps.maxOf { it.x + it.w }
                                Edge.TOP -> ps.minOf { it.y }
                                Edge.BOTTOM -> ps.maxOf { it.y + it.h }
                            }
                        }
                    out[i] = if (b.side == Edge.LEFT || b.side == Edge.RIGHT) Placed(pos, 0, 0, parentH) else Placed(0, pos, parentW, 0)
                    continue
                }
                val wrap = measure(i, null, null)
                val h1 = axis(r, 0, i, wrap.first)
                val v1 = axis(r, 1, i, wrap.second)
                if (h1 == null || v1 == null) {
                    next += i
                    continue
                }
                var exactW = h1.second
                var exactH = v1.second
                if (r.ratio > 0f) {
                    val by =
                        when {
                            r.ratioBy == 'W' || r.ratioBy == 'H' -> r.ratioBy
                            r.matchWidth && !r.matchHeight -> 'W'
                            else -> 'H'
                        }
                    if (by ==
                        'H'
                    ) {
                        val w =
                            exactW ?: wrap.first
                        exactW = exactW ?: if (r.matchWidth) w else null
                        exactH = (w / r.ratio).toInt()
                    } else {
                        val h =
                            exactH ?: wrap.second
                        exactH = exactH ?: if (r.matchHeight) h else null
                        exactW = (h * r.ratio).toInt()
                    }
                }
                val (w, h) = if (exactW != null || exactH != null) measure(i, exactW, exactH) else wrap
                val hx = if (h1.second != null) h1.first else axis(r, 0, i, w)!!.first
                val vy = if (v1.second != null) v1.first else axis(r, 1, i, h)!!.first
                out[i] = Placed(hx, vy, w, h)
            }
            if (next.size == remaining.size) {
                // Cycle or missing dependency: pin the first one to the parent and continue.
                val i = next.first()
                val rr = rules[i]
                if (rr.barrier != null || rr.guide != null) {
                    out[i] = Placed(0, 0, 0, 0)
                } else {
                    val wh = measure(i, null, null)
                    out[i] = Placed(0, 0, wh.first, wh.second)
                }
                for (ax in 0..1) {
                    val ci = memberOf[ax][i]
                    if (ci >=
                        0
                    ) {
                        chains[ax][ci].forEach { chainPos[ax][it] = chainPos[ax][it] ?: (0 to 0) }
                    }
                }
                next.remove(i)
            }
            remaining = next
        }
        // Baseline alignment: shift the view so its baseline matches the target's. Repeat so baseline-of-baseline chains settle.
        if (rules.any { it.baseline != null }) repeat(rules.size) {
            for (i in rules.indices) {
                val t = rules[i].baseline?.let { byId[it] } ?: continue
                if (t == i) continue
                val me = out[i] ?: continue
                val other = out[t] ?: continue
                val mb = baselineOf(i)
                val tb = baselineOf(t)
                if (mb < 0 || tb < 0) continue
                out[i] = me.copy(y = other.y + tb - mb)
            }
        }
        return out.map { it ?: Placed(0, 0, 0, 0) }
    }
}
