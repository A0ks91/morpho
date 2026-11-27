package com.morpho.view.adapter

import android.content.Context
import androidx.cardview.widget.CardView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

internal class CardViewAdapter : ViewAdapter<CardView> {
    override fun createView(context: Context): CardView = CardView(context)

    override fun applyAttributes(view: CardView, blueprint: ViewBlueprint) {
        if (view is com.google.android.material.card.MaterialCardView) {
            blueprint.colorStateList(Attr.CARD_RIPPLE_COLOR)?.let { view.rippleColor = it }
            blueprint.colorStateList(Attr.CARD_STROKE_COLOR)?.let { view.setStrokeColor(it) }
            blueprint.floatOrNull(Attr.CARD_STROKE_WIDTH)?.let { view.strokeWidth = it.toInt() }
            blueprint.flag(Attr.CARD_CHECKABLE)?.let { view.isCheckable = it }
            blueprint.flag(Attr.CHECKED)?.let { if (view.isCheckable) view.isChecked = it }
        }
        var cp = 0; var cpL = 0; var cpT = 0; var cpR = 0; var cpB = 0; var hasCpSides = false
        ViewPropertyApplier.applyAll(view, blueprint, AttrHandler { v, attrId, value, _ ->
            val cv = v as CardView
            when (attrId) {
                Attr.CARD_CORNER_RADIUS -> cv.radius = Float.fromBits(value)
                Attr.CARD_ELEVATION -> cv.cardElevation = Float.fromBits(value)
                Attr.CARD_BACKGROUND_COLOR -> cv.setCardBackgroundColor(value)
                Attr.CARD_PREVENT_CORNER_OVERLAP -> cv.preventCornerOverlap = value == 1
                Attr.CARD_USE_COMPAT_PADDING -> cv.useCompatPadding = value == 1
                Attr.CONTENT_PADDING -> cp = value
                Attr.CARD_MAX_ELEVATION -> cv.maxCardElevation = Float.fromBits(value)
                Attr.CONTENT_PADDING_LEFT, Attr.CONTENT_PADDING_START -> { cpL = value; hasCpSides = true }
                Attr.CONTENT_PADDING_TOP -> { cpT = value; hasCpSides = true }
                Attr.CONTENT_PADDING_RIGHT, Attr.CONTENT_PADDING_END -> { cpR = value; hasCpSides = true }
                Attr.CONTENT_PADDING_BOTTOM -> { cpB = value; hasCpSides = true }
            }
        })
        if (hasCpSides || cp != 0) {
            view.setContentPadding(
                if (hasCpSides) cpL else cp, if (hasCpSides) cpT else cp,
                if (hasCpSides) cpR else cp, if (hasCpSides) cpB else cp
            )
        }
    }
    override fun reset(view: CardView) {
        MorphoTags.setBlueprintId(view, null); MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.radius = 0f; view.cardElevation = 0f
        view.setContentPadding(0, 0, 0, 0); view.removeAllViews()
    }
}
