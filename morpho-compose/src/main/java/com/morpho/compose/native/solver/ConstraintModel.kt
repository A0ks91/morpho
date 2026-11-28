package com.morpho.compose.nativeui

/** Which edge of a view a constraint attaches to or from, in absolute (left/right) terms. */
public enum class Edge { LEFT, RIGHT, TOP, BOTTOM }

public const val PARENT: String = "parent"

/** One constraint: this view's edge is pinned to [edge] of [target] ("parent" or a sibling id). */
public data class Anchor(
    val target: String,
    val edge: Edge,
)

/**
 * Constraints of one child. start/end are converted to left/right before solving ([ConstraintRules.resolve]),
 * so the solver itself is direction-free. A null [width] or [height] means match_constraint (0dp).
 */
public data class ConstraintRule(
    val id: String,
    val left: Anchor? = null,
    val right: Anchor? = null,
    val top: Anchor? = null,
    val bottom: Anchor? = null,
    val hBias: Float = 0.5f,
    val vBias: Float = 0.5f,
    val matchWidth: Boolean = false,
    val matchHeight: Boolean = false,
    /** Fraction of the parent for a match-constraint size (0 = unused). */
    val widthPercent: Float = 0f,
    val heightPercent: Float = 0f,
    /** width / height. [ratioBy] 'H' derives the height from the width, 'W' the width from the height, ' ' picks by which side is match-constraint. */
    val ratio: Float = 0f,
    val ratioBy: Char = ' ',
    /** Chain style on each axis: 0 spread, 1 spread_inside, 2 packed. Read from the first member of a chain. */
    val hStyle: Int = 0,
    val vStyle: Int = 0,
    /** Weights for match-constraint members of a chain (0 = equal share). */
    val hWeight: Float = 0f,
    val vWeight: Float = 0f,
    val guide: Guide? = null,
    val barrier: BarrierSpec? = null,
    /** Id of the view whose text baseline this one aligns to (baselineToBaseline). */
    val baseline: String? = null,
)

/** An invisible guideline. Positions are in px; exactly one of [begin], [end], [percent] is used, in that order. */
public data class Guide(
    val vertical: Boolean,
    val begin: Int? = null,
    val end: Int? = null,
    val percent: Float? = null,
)

/** An invisible barrier at the [side] edge of the farthest of [refs]. [side] is absolute. */
public data class BarrierSpec(
    val side: Edge,
    val refs: List<String>,
)

public data class Placed(
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
)
