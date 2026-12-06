package com.morpho.view.adapter

import android.content.Context
import androidx.cardview.widget.CardView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/** CardView attrs plus the ripple, stroke and checkable attrs that Material's card adds. */
@com.morpho.annot.MorphoInternalApi public class MaterialCardViewAdapter : ViewAdapter<CardView> {
    private val base = CardViewAdapter()

    override fun createView(context: Context): CardView = base.createView(context)

    override fun applyAttributes(
        view: CardView,
        frame: ViewFrame,
    ) {
        if (view is com.google.android.material.card.MaterialCardView) {
            frame.colorStateList(Attr.CARD_RIPPLE_COLOR)?.let { view.rippleColor = it }
            frame.colorStateList(Attr.CARD_STROKE_COLOR)?.let { view.setStrokeColor(it) }
            frame.floatOrNull(Attr.CARD_STROKE_WIDTH)?.let { view.strokeWidth = it.toInt() }
            frame.flag(Attr.CARD_CHECKABLE)?.let { view.isCheckable = it }
            frame.flag(Attr.CHECKED)?.let { if (view.isCheckable) view.isChecked = it }
        }
        base.applyAttributes(view, frame)
    }

    /** The card defaults are the CardView adapter's; without this a Material card kept the previous screen's. */
    override fun captureDefaults(view: CardView) {
        base.captureDefaults(view)
    }

    override fun resetForPool(view: CardView) {
        base.resetForPool(view)
    }
}
