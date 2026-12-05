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

/** The sizes and tints a slider was created with; each is set only when a layout names it. */
private class SliderDefaults(
    val trackHeight: Int,
    val thumbRadius: Int,
    val activeTint: android.content.res.ColorStateList?,
    val inactiveTint: android.content.res.ColorStateList?,
    val thumbTint: android.content.res.ColorStateList?,
)

@com.morpho.annot.MorphoInternalApi public class SliderAdapter : ViewAdapter<Slider> {
    override fun createView(context: Context): Slider = Slider(context)

    override fun captureDefaults(view: Slider) {
        CreatedDefaults.capture(
            view,
            SliderDefaults(view.trackHeight, view.thumbRadius, view.trackActiveTintList, view.trackInactiveTintList, view.thumbTintList),
        )
    }

    override fun resetForPool(view: Slider) {
        val created = CreatedDefaults.get(view) as? SliderDefaults ?: return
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
            SliderDefaults(view.trackHeight, view.thumbRadius, view.trackActiveTintList, view.trackInactiveTintList, view.thumbTintList),
        )
    }

    override fun resetForPool(view: RangeSlider) {
        val created = CreatedDefaults.get(view) as? SliderDefaults ?: return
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
