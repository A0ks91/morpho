package com.morpho.view.adapter

import android.content.Context
import android.widget.RatingBar
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class RatingBarAdapter : ViewAdapter<RatingBar> {
    override fun createView(context: Context): RatingBar = RatingBar(context)
    override fun applyAttributes(view: RatingBar, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyAll(view, blueprint, AttrHandler { v, attrId, value, _ ->
            val rb = v as RatingBar
            when (attrId) {
                Attr.RATING -> rb.rating = Float.fromBits(value)
                Attr.PROGRESS_MAX -> rb.numStars = value
            }
        })
    }
    override fun reset(view: RatingBar) {
        MorphoTags.setBlueprintId(view, null); MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0); view.rating = 0f
    }
}
