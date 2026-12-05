package com.morpho.view.adapter

import android.content.Context
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import kotlin.math.roundToInt

/** Range access shared by Slider and RangeSlider (their common base class is package-private). */
private class SliderOps(
    val from: () -> Float,
    val setFrom: (Float) -> Unit,
    val to: () -> Float,
    val setTo: (Float) -> Unit,
    val step: () -> Float,
    val setStep: (Float) -> Unit,
)

private fun ops(s: Slider) =
    SliderOps({ s.valueFrom }, { s.valueFrom = it }, { s.valueTo }, { s.valueTo = it }, { s.stepSize }, {
        s.stepSize =
            it
    })

private fun ops(s: RangeSlider) =
    SliderOps({ s.valueFrom }, { s.valueFrom = it }, { s.valueTo }, { s.valueTo = it }, { s.stepSize }, {
        s.stepSize =
            it
    })

/** Material throws on a value outside the range or off a step, so clamp and snap first. */
private object SliderRules {
    fun applyRange(
        o: SliderOps,
        bp: ViewBlueprint,
    ) {
        val from = bp.floatOrNull(Attr.SLIDER_VALUE_FROM)
        val to = bp.floatOrNull(Attr.SLIDER_VALUE_TO)
        if (from != null && to != null) {
            // Order the writes so the intermediate range is never inverted.
            if (from >= o.to()) {
                o.setTo(to)
                o.setFrom(from)
            } else {
                o.setFrom(from)
                o.setTo(to)
            }
        } else {
            from?.let { o.setFrom(it) }
            to?.let { o.setTo(it) }
        }
        bp.floatOrNull(Attr.SLIDER_STEP_SIZE)?.let { o.setStep(it) }
    }

    /** Clamps [v] into the slider's range and snaps it to the step grid. */
    fun fit(
        o: SliderOps,
        v: Float,
    ): Float {
        val from = o.from()
        val to = o.to()
        val c = v.coerceIn(from, to)
        val step = o.step()
        if (step <= 0f) return c
        return (from + ((c - from) / step).roundToInt() * step).coerceIn(from, to)
    }
}

/** The range, value, sizes and tints a slider was created with; each is set only when a layout names it. */
private class SliderDefaults(
    val from: Float,
    val to: Float,
    val step: Float,
    val values: List<Float>,
    val trackHeight: Int,
    val thumbRadius: Int,
    val activeTint: android.content.res.ColorStateList?,
    val inactiveTint: android.content.res.ColorStateList?,
    val thumbTint: android.content.res.ColorStateList?,
)

/** The range of a slider or a range slider; Material keeps their shared base class package private. */
private class RangeHandles(
    val from: () -> Float,
    val to: () -> Float,
    val step: () -> Float,
    val setFrom: (Float) -> Unit,
    val setTo: (Float) -> Unit,
    val setStep: (Float) -> Unit,
)

/**
 * Puts the range back the way Material allows it: every setter rejects a state where the value sits outside the range,
 * so the range first widens to cover both the current and the created bounds with the step off, the value moves, and
 * only then does the range narrow to the created bounds and the step go back on.
 */
private fun restoreRange(
    h: RangeHandles,
    from: Float,
    to: Float,
    step: Float,
    moveValue: () -> Unit,
) {
    if (h.step() != 0f) h.setStep(0f)
    val lo = minOf(h.from(), from)
    val hi = maxOf(h.to(), to)
    if (h.from() != lo) h.setFrom(lo)
    if (h.to() != hi) h.setTo(hi)
    moveValue()
    if (h.from() != from) h.setFrom(from)
    if (h.to() != to) h.setTo(to)
    if (step > 0f && h.step() != step) h.setStep(step)
}

@com.morpho.annot.MorphoInternalApi public class SliderAdapter : ViewAdapter<Slider> {
    override fun createView(context: Context): Slider = Slider(context)

    override fun captureDefaults(view: Slider) {
        CreatedDefaults.capture(
            view,
            SliderDefaults(
                view.valueFrom,
                view.valueTo,
                view.stepSize,
                listOf(view.value),
                view.trackHeight,
                view.thumbRadius,
                view.trackActiveTintList,
                view.trackInactiveTintList,
                view.thumbTintList,
            ),
        )
    }

    override fun resetForPool(view: Slider) {
        val created = CreatedDefaults.get(view) as? SliderDefaults ?: return
        restoreRange(
            RangeHandles({ view.valueFrom }, { view.valueTo }, { view.stepSize }, { view.valueFrom = it }, { view.valueTo = it }, { view.stepSize = it }),
            created.from,
            created.to,
            created.step,
        ) {
            if (view.value != created.values.first()) view.value = created.values.first()
        }
        if (view.trackHeight != created.trackHeight) view.trackHeight = created.trackHeight
        if (view.thumbRadius != created.thumbRadius) view.thumbRadius = created.thumbRadius
        created.activeTint?.takeIf { it !== view.trackActiveTintList }?.let { view.trackActiveTintList = it }
        created.inactiveTint?.takeIf { it !== view.trackInactiveTintList }?.let { view.trackInactiveTintList = it }
        created.thumbTint?.takeIf { it !== view.thumbTintList }?.let { view.thumbTintList = it }
    }

    override fun applyAttributes(
        view: Slider,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        val o = ops(view)
        SliderRules.applyRange(o, blueprint)
        blueprint.floatOrNull(Attr.SLIDER_VALUE)?.let { view.value = SliderRules.fit(o, it) }
        blueprint.floatOrNull(Attr.TRACK_HEIGHT)?.let { if (it > 0f) view.trackHeight = it.toInt() }
        blueprint.floatOrNull(Attr.THUMB_RADIUS)?.let { if (it >= 0f) view.thumbRadius = it.toInt() }
        blueprint.colorStateList(Attr.TRACK_COLOR_ACTIVE)?.let { view.trackActiveTintList = it }
        blueprint.colorStateList(Attr.TRACK_COLOR_INACTIVE)?.let { view.trackInactiveTintList = it }
        blueprint.colorStateList(Attr.THUMB_COLOR)?.let { view.thumbTintList = it }
    }
}

@com.morpho.annot.MorphoInternalApi public class RangeSliderAdapter : ViewAdapter<RangeSlider> {
    override fun captureDefaults(view: RangeSlider) {
        CreatedDefaults.capture(
            view,
            SliderDefaults(
                view.valueFrom,
                view.valueTo,
                view.stepSize,
                view.values,
                view.trackHeight,
                view.thumbRadius,
                view.trackActiveTintList,
                view.trackInactiveTintList,
                view.thumbTintList,
            ),
        )
    }

    override fun resetForPool(view: RangeSlider) {
        val created = CreatedDefaults.get(view) as? SliderDefaults ?: return
        restoreRange(
            RangeHandles({ view.valueFrom }, { view.valueTo }, { view.stepSize }, { view.valueFrom = it }, { view.valueTo = it }, { view.stepSize = it }),
            created.from,
            created.to,
            created.step,
        ) {
            if (view.values != created.values) view.values = created.values
        }
        if (view.trackHeight != created.trackHeight) view.trackHeight = created.trackHeight
        if (view.thumbRadius != created.thumbRadius) view.thumbRadius = created.thumbRadius
        created.activeTint?.takeIf { it !== view.trackActiveTintList }?.let { view.trackActiveTintList = it }
        created.inactiveTint?.takeIf { it !== view.trackInactiveTintList }?.let { view.trackInactiveTintList = it }
        created.thumbTint?.takeIf { it !== view.thumbTintList }?.let { view.thumbTintList = it }
    }

    override fun createView(context: Context): RangeSlider = RangeSlider(context)

    override fun applyAttributes(
        view: RangeSlider,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        val o = ops(view)
        SliderRules.applyRange(o, blueprint)
        val raw = blueprint.getAttr(Attr.SLIDER_VALUES) as? List<*>
        if (raw != null) {
            val fitted = raw.mapNotNull { (it as? Number)?.toFloat() }.map { SliderRules.fit(o, it) }
            if (fitted.isNotEmpty()) view.values = fitted
        }
        blueprint.floatOrNull(Attr.TRACK_HEIGHT)?.let { if (it > 0f) view.trackHeight = it.toInt() }
        blueprint.floatOrNull(Attr.THUMB_RADIUS)?.let { if (it >= 0f) view.thumbRadius = it.toInt() }
        blueprint.colorStateList(Attr.TRACK_COLOR_ACTIVE)?.let { view.trackActiveTintList = it }
        blueprint.colorStateList(Attr.TRACK_COLOR_INACTIVE)?.let { view.trackInactiveTintList = it }
        blueprint.colorStateList(Attr.THUMB_COLOR)?.let { view.thumbTintList = it }
    }
}
