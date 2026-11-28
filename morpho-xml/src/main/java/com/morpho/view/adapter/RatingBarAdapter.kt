package com.morpho.view.adapter

import android.content.Context
import android.widget.RatingBar
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class RatingBarAdapter : ViewAdapter<RatingBar> {
    override fun createView(context: Context): RatingBar = RatingBar(context)

    override fun applyAttributes(
        view: RatingBar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val rb = v as RatingBar
                when (attrId) {
                    Attr.RATING -> rb.rating = Float.fromBits(value)
                }
            },
        )
        blueprint.intOrNull(Attr.NUM_STARS)?.let { if (it > 0) view.numStars = it }
        blueprint.floatOrNull(Attr.SLIDER_STEP_SIZE)?.let { if (it > 0f) view.stepSize = it }
        blueprint.flag(Attr.IS_INDICATOR)?.let { view.setIsIndicator(it) }
        blueprint.floatOrNull(Attr.RATING)?.let { view.rating = it }
    }

    override fun reset(view: RatingBar) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.rating = 0f
    }
}
