package com.morpho.view.adapter

import android.content.Context
import androidx.cardview.widget.CardView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class CardViewAdapter : ViewAdapter<CardView> {
    /** What a card was created with: every attribute here is set only when a layout names it. */
    private class CardDefaults(
        val radius: Float,
        val elevation: Float,
        val maxElevation: Float,
        val background: Int,
        val preventOverlap: Boolean,
        val compatPadding: Boolean,
        val left: Int,
        val top: Int,
        val right: Int,
        val bottom: Int,
    )

    override fun createView(context: Context): CardView = CardView(context)

    override fun captureDefaults(view: CardView) {
        CreatedDefaults.capture(
            view,
            CardDefaults(
                radius = view.radius,
                elevation = view.cardElevation,
                maxElevation = view.maxCardElevation,
                background = view.cardBackgroundColor.defaultColor,
                preventOverlap = view.preventCornerOverlap,
                compatPadding = view.useCompatPadding,
                left = view.contentPaddingLeft,
                top = view.contentPaddingTop,
                right = view.contentPaddingRight,
                bottom = view.contentPaddingBottom,
            ),
        )
    }

    override fun resetForPool(view: CardView) {
        val created = CreatedDefaults.get(view) as? CardDefaults ?: return
        if (view.radius != created.radius) view.radius = created.radius
        if (view.cardElevation != created.elevation) view.cardElevation = created.elevation
        if (view.maxCardElevation != created.maxElevation) view.maxCardElevation = created.maxElevation
        if (view.cardBackgroundColor.defaultColor != created.background) view.setCardBackgroundColor(created.background)
        if (view.preventCornerOverlap != created.preventOverlap) view.preventCornerOverlap = created.preventOverlap
        if (view.useCompatPadding != created.compatPadding) view.useCompatPadding = created.compatPadding
        val paddingKept =
            view.contentPaddingLeft == created.left &&
                view.contentPaddingTop == created.top &&
                view.contentPaddingRight == created.right &&
                view.contentPaddingBottom == created.bottom
        if (!paddingKept) view.setContentPadding(created.left, created.top, created.right, created.bottom)
    }

    override fun applyAttributes(
        view: CardView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val cv = v as CardView
                when (attrId) {
                    Attr.CARD_CORNER_RADIUS -> cv.radius = Float.fromBits(value)
                    Attr.CARD_ELEVATION -> cv.cardElevation = Float.fromBits(value)
                    Attr.CARD_BACKGROUND_COLOR -> cv.setCardBackgroundColor(value)
                    Attr.CARD_PREVENT_CORNER_OVERLAP -> cv.preventCornerOverlap = value == 1
                    Attr.CARD_USE_COMPAT_PADDING -> cv.useCompatPadding = value == 1
                    Attr.CARD_MAX_ELEVATION -> cv.maxCardElevation = Float.fromBits(value)
                }
            },
        )
        applyPadding(view, blueprint)
    }

    /**
     * The uniform padding is the base and a side overrides only itself, so `contentPadding` plus one side
     * no longer drops the uniform value from the other three sides, whichever order the attributes arrive in.
     */
    private fun applyPadding(
        view: CardView,
        blueprint: ViewBlueprint,
    ) {
        val uniform = blueprint.getIntAttr(Attr.CONTENT_PADDING, UNSET)
        val left = side(blueprint, Attr.CONTENT_PADDING_LEFT, Attr.CONTENT_PADDING_START)
        val top = side(blueprint, Attr.CONTENT_PADDING_TOP, Attr.CONTENT_PADDING_TOP)
        val right = side(blueprint, Attr.CONTENT_PADDING_RIGHT, Attr.CONTENT_PADDING_END)
        val bottom = side(blueprint, Attr.CONTENT_PADDING_BOTTOM, Attr.CONTENT_PADDING_BOTTOM)
        if (uniform == UNSET && left == UNSET && top == UNSET && right == UNSET && bottom == UNSET) return
        val base = if (uniform == UNSET) 0 else uniform
        view.setContentPadding(
            if (left == UNSET) base else left,
            if (top == UNSET) base else top,
            if (right == UNSET) base else right,
            if (bottom == UNSET) base else bottom,
        )
    }

    /** The first of two attribute ids that the blueprint sets; start and end are the same side as left and right. */
    private fun side(
        blueprint: ViewBlueprint,
        first: Int,
        second: Int,
    ): Int {
        val value = blueprint.getIntAttr(first, UNSET)
        return if (value != UNSET) value else blueprint.getIntAttr(second, UNSET)
    }

    private companion object {
        /** [ViewBlueprint.getIntAttr] needs a default that no padding value can take. */
        const val UNSET = Int.MIN_VALUE
    }
}
