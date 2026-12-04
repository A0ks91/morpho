package com.morpho.view.adapter

import android.content.Context
import android.widget.RatingBar
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class RatingBarAdapter : ViewAdapter<RatingBar>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    // A rating is stored as an integer progress against the step size, so setting
                    // rating before the step size truncates it. Each row applies its prerequisites
                    // first, the way the layout-manager group does, and firing order stops mattering.
                    Attr.RATING to AttrRow { v, bp ->
                        val rb = v as RatingBar
                        applyStarsAndStep(rb, bp)
                        bp.floatOrNull(Attr.RATING)?.let { rb.rating = it }
                    },
                    Attr.NUM_STARS to AttrRow { v, bp -> bp.intOrNull(Attr.NUM_STARS)?.let { if (it > 0) (v as RatingBar).numStars = it } },
                    Attr.SLIDER_STEP_SIZE to AttrRow { v, bp ->
                        val rb = v as RatingBar
                        bp.intOrNull(Attr.NUM_STARS)?.let { if (it > 0) rb.numStars = it }
                        bp.floatOrNull(Attr.SLIDER_STEP_SIZE)?.let { if (it > 0f) rb.stepSize = it }
                    },
                    Attr.IS_INDICATOR to AttrRow { v, bp -> bp.flag(Attr.IS_INDICATOR)?.let { (v as RatingBar).setIsIndicator(it) } },
                )
            table = t
            return t
        }

        private fun applyStarsAndStep(
            rb: RatingBar,
            bp: ViewBlueprint,
        ) {
            bp.intOrNull(Attr.NUM_STARS)?.let { if (it > 0) rb.numStars = it }
            bp.floatOrNull(Attr.SLIDER_STEP_SIZE)?.let { if (it > 0f) rb.stepSize = it }
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): RatingBar = RatingBar(context)

    override fun applyAttributes(
        view: RatingBar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: RatingBar) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.rating = 0f
    }
}
