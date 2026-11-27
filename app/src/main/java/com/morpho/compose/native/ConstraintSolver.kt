package com.morpho.compose.nativeui

/** Which edge of a view a constraint attaches to or from, in absolute (left/right) terms. */
public enum class Edge { LEFT, RIGHT, TOP, BOTTOM }

public const val PARENT: String = "parent"

/** One constraint: this view's edge is pinned to [edge] of [target] ("parent" or a sibling id). */
public data class Anchor(val target: String, val edge: Edge)

/**
 * Constraints of one child. start/end are converted to left/right before solving ([ConstraintRules.resolve]),
 * so the solver itself is direction-free. A null [width] or [height] means match_constraint (0dp).
 */
public data class ConstraintRule(
    val id: String,
    val left: Anchor? = null, val right: Anchor? = null, val top: Anchor? = null, val bottom: Anchor? = null,
    val hBias: Float = 0.5f, val vBias: Float = 0.5f,
    val matchWidth: Boolean = false, val matchHeight: Boolean = false
)

public data class Placed(val x: Int, val y: Int, val w: Int, val h: Int)

public object ConstraintRules {
    /**
     * Turns the normalized constraint map of a child ("starttoend" -> "title", "toptotop" -> "parent", ...)
     * into a [ConstraintRule]. Start/end become left/right according to [rtl].
     */
    public fun resolve(id: String, c: Map<String, Any?>, rtl: Boolean, matchWidth: Boolean, matchHeight: Boolean): ConstraintRule {
        fun target(k: String): String? = c[k]?.toString()?.substringAfterLast('/')
        fun edgeOf(s: String, rtlFlip: Boolean): Edge = when (s) {
            "left" -> Edge.LEFT; "right" -> Edge.RIGHT; "top" -> Edge.TOP; "bottom" -> Edge.BOTTOM
            "start" -> if (rtlFlip) Edge.RIGHT else Edge.LEFT
            else -> if (rtlFlip) Edge.LEFT else Edge.RIGHT // "end"
        }
        var left: Anchor? = null; var right: Anchor? = null; var top: Anchor? = null; var bottom: Anchor? = null
        for ((key, v) in c) {
            if (v == null) continue
            val m = Regex("""^(left|right|start|end|top|bottom)to(left|right|start|end|top|bottom)$""").find(key) ?: continue
            val t = target(key) ?: continue
            val from = edgeOf(m.groupValues[1], rtl)
            val to = edgeOf(m.groupValues[2], rtl)
            when (from) {
                Edge.LEFT -> left = Anchor(t, to); Edge.RIGHT -> right = Anchor(t, to)
                Edge.TOP -> top = Anchor(t, to); Edge.BOTTOM -> bottom = Anchor(t, to)
            }
        }
        fun f(k: String, d: Float) = (c[k] as? Number)?.toFloat() ?: (c[k] as? String)?.toFloatOrNull() ?: d
        // Bias runs from the start side; in RTL the start side is the right, so the bias mirrors.
        val hb = f("horizontalbias", 0.5f).let { if (rtl) 1f - it else it }
        return ConstraintRule(id, left, right, top, bottom, hb, f("verticalbias", 0.5f), matchWidth, matchHeight)
    }
}

/** Places children by their constraints. Pure (no Compose), so it is unit-testable. */
public object ConstraintSolver {
    /**
     * @param measure size of a child given an exact width/height (null means wrap), as (w, h).
     * Chains, ratios and percent sizes are not handled; unresolvable or cyclic targets fall back to the parent.
     */
    public fun solve(
        rules: List<ConstraintRule>, parentW: Int, parentH: Int,
        measure: (index: Int, exactW: Int?, exactH: Int?) -> Pair<Int, Int>
    ): List<Placed> {
        val byId = rules.withIndex().associate { it.value.id to it.index }
        val out = arrayOfNulls<Placed>(rules.size)

        fun edge(a: Anchor): Int? {
            if (a.target == PARENT) return when (a.edge) {
                Edge.LEFT, Edge.TOP -> 0; Edge.RIGHT -> parentW; Edge.BOTTOM -> parentH
            }
            val p = out[byId[a.target] ?: return when (a.edge) { Edge.LEFT, Edge.TOP -> 0; Edge.RIGHT -> parentW; Edge.BOTTOM -> parentH }] ?: return null
            return when (a.edge) { Edge.LEFT -> p.x; Edge.RIGHT -> p.x + p.w; Edge.TOP -> p.y; Edge.BOTTOM -> p.y + p.h }
        }

        fun axis(lo: Anchor?, hi: Anchor?, bias: Float, match: Boolean, size: Int?): Triple<Int, Int?, Boolean>? {
            // returns (position, exactSize or null, ok); null when a target is not resolved yet.
            val a = lo?.let { edge(it) ?: return null }
            val b = hi?.let { edge(it) ?: return null }
            return when {
                a != null && b != null ->
                    if (match) Triple(a, (b - a).coerceAtLeast(0), true)
                    else Triple(a + (((b - a) - (size ?: 0)) * bias).toInt(), null, true)
                a != null -> Triple(a, null, true)
                b != null -> Triple(b - (size ?: 0), null, true)
                else -> Triple(0, null, true)
            }
        }

        var remaining = rules.indices.toMutableList()
        var guard = rules.size + 2
        while (remaining.isNotEmpty() && guard-- > 0) {
            val next = mutableListOf<Int>()
            for (i in remaining) {
                val r = rules[i]
                // Probe both axes with a provisional size: wrap size first, exact span after the edges are known.
                val wrap = measure(i, null, null)
                val h1 = axis(r.left, r.right, r.hBias, r.matchWidth, wrap.first)
                val v1 = axis(r.top, r.bottom, r.vBias, r.matchHeight, wrap.second)
                if (h1 == null || v1 == null) { next += i; continue }
                val exactW = h1.second; val exactH = v1.second
                val (w, h) = if (exactW != null || exactH != null) measure(i, exactW, exactH) else wrap
                val hx = if (exactW != null) h1.first else axis(r.left, r.right, r.hBias, false, w)!!.first
                val vy = if (exactH != null) v1.first else axis(r.top, r.bottom, r.vBias, false, h)!!.first
                out[i] = Placed(hx, vy, w, h)
            }
            if (next.size == remaining.size) {
                // Cycle or missing dependency: pin the first one to the parent and continue.
                val i = next.first()
                val wh = measure(i, null, null)
                out[i] = Placed(0, 0, wh.first, wh.second)
                next.remove(i)
            }
            remaining = next
        }
        return out.map { it ?: Placed(0, 0, 0, 0) }
    }
}
