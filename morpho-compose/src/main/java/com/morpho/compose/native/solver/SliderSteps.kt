package com.morpho.compose.nativeui

/** Slider stops for a `stepSize`. Pure (no Compose), so it is unit-testable. */
public object SliderSteps {
    /** The number of stops strictly between [from] and [to] when the value moves in multiples of [step]; 0 for a continuous slider or a step that does not fit. */
    public fun between(
        from: Float,
        to: Float,
        step: Float,
    ): Int {
        if (step <= 0f || to <= from) return 0
        val parts = Math.round((to - from) / step)
        return (parts - 1).coerceIn(0, MAX_STEPS)
    }

    /** More stops than this would draw as a solid line; the slider stays continuous-looking but still snaps. */
    private const val MAX_STEPS = 1000
}
