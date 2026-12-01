package com.morpho.compose.nativeui

/**
 * The drawer settle and shadow math, kept free of Compose so the swipe feel can be tested with plain numbers.
 * Mirrors DrawerLayout: a fling at or past the minimum velocity decides the settle on its own, a slower release
 * settles to the nearer side, and the elevation shadow grows with the slide.
 */
internal object DrawerMath {
    /**
     * Where a released drawer goes. [openProgress] is how far the drawer is out (0 shut, 1 open) and
     * [velocityTowardOpenPxPerSec] is the release velocity toward the open side (negative toward shut).
     */
    fun settle(openProgress: Float, velocityTowardOpenPxPerSec: Float, minFlingPxPerSec: Float): Boolean =
        when {
            velocityTowardOpenPxPerSec >= minFlingPxPerSec -> true
            velocityTowardOpenPxPerSec <= -minFlingPxPerSec -> false
            else -> openProgress >= 0.5f
        }

    /** The elevation shadow strip scales with the slide: full width when open, gone when shut. */
    fun shadowFraction(openProgress: Float): Float = openProgress.coerceIn(0f, 1f)
}
