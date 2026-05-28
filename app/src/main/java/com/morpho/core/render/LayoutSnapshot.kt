package com.morpho.core.render

/**
 * Morpho Style: Pre-Calculated Layout Coordinates.
 * The Binary IR will now contain the absolute X, Y, Width, and Height for every node.
 * Inflation skips the expensive 'Measure' and 'Layout' passes entirely.
 */
data class LayoutSnapshot(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)
