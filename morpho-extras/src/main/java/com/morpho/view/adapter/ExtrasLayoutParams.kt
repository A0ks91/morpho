package com.morpho.view.adapter

import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import com.google.android.flexbox.FlexboxLayout
import com.morpho.core.inflate.LayoutParamsFactory
import com.morpho.core.parser.LayoutParamsBlueprint

/** LayoutParams for FlexboxLayout and ConstraintLayout parents, plugged into the core factory. */
@com.morpho.annot.MorphoInternalApi public object ExtrasLayoutParams {
    public fun create(
        parent: ViewGroup,
        bp: LayoutParamsBlueprint,
        extras: Map<String, Any>,
        idOf: (String) -> Int,
    ): ViewGroup.LayoutParams? =
        when (parent) {
            is FlexboxLayout -> FlexboxLayout.LayoutParams(bp.width, bp.height).also { applyFlex(it, extras) }
            is ConstraintLayout -> ConstraintLayout.LayoutParams(bp.width, bp.height).also { applyConstraints(it, extras, idOf) }
            is androidx.coordinatorlayout.widget.CoordinatorLayout ->
                androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams(bp.width, bp.height).also {
                    it.gravity =
                        bp.gravity
                }
            else -> null
        }

    private fun targetId(
        value: Any?,
        idOf: (String) -> Int,
        parentId: Int,
    ): Int? = LayoutParamsFactory.targetId(value, idOf, parentId)

    private fun applyFlex(
        lp: FlexboxLayout.LayoutParams,
        e: Map<String, Any>,
    ) {
        (e["order"] as? Number)?.let { lp.order = it.toInt() }
        (e["flexgrow"] as? Number)?.let { lp.flexGrow = it.toFloat() }
        (e["flexshrink"] as? Number)?.let { lp.flexShrink = it.toFloat() }
        (e["flexbasispercent"] as? Number)?.let { lp.flexBasisPercent = it.toFloat() }
        FlexNames.resolve(e["alignself"], FlexNames.ALIGN_SELF)?.let { lp.alignSelf = it }
    }

    private fun applyConstraints(
        lp: ConstraintLayout.LayoutParams,
        e: Map<String, Any>,
        idOf: (String) -> Int,
    ) {
        val parentId = ConstraintLayout.LayoutParams.PARENT_ID

        fun id(key: String) = targetId(e[key], idOf, parentId)
        id("lefttoleft")?.let { lp.leftToLeft = it }
        id("lefttoright")?.let { lp.leftToRight = it }
        id("righttoleft")?.let { lp.rightToLeft = it }
        id("righttoright")?.let { lp.rightToRight = it }
        id("toptotop")?.let { lp.topToTop = it }
        id("toptobottom")?.let { lp.topToBottom = it }
        id("bottomtotop")?.let { lp.bottomToTop = it }
        id("bottomtobottom")?.let { lp.bottomToBottom = it }
        id("starttostart")?.let { lp.startToStart = it }
        id("starttoend")?.let { lp.startToEnd = it }
        id("endtostart")?.let { lp.endToStart = it }
        id("endtoend")?.let { lp.endToEnd = it }
        id("baselinetobaseline")?.let { lp.baselineToBaseline = it }
        id("baselinetotop")?.let { lp.baselineToTop = it }
        id("baselinetobottom")?.let { lp.baselineToBottom = it }
        (e["horizontalbias"] as? Number)?.let { lp.horizontalBias = it.toFloat() }
        (e["verticalbias"] as? Number)?.let { lp.verticalBias = it.toFloat() }
        (e["widthpercent"] as? Number)?.let { lp.matchConstraintPercentWidth = it.toFloat() }
        (e["heightpercent"] as? Number)?.let { lp.matchConstraintPercentHeight = it.toFloat() }
        e["dimensionratio"]?.let { lp.dimensionRatio = it.toString() }

        fun px(key: String): Int? =
            e[key]?.let { v ->
                (v as? Number)?.toInt()
                    ?: com.morpho.core.render.ResourceResolver
                        .resolveDimensionPx(v.toString())
            }
        px("guidebegin")?.let { lp.guideBegin = it }
        px("guideend")?.let { lp.guideEnd = it }
        (e["guidepercent"] as? Number)?.let { lp.guidePercent = it.toFloat() }
        (e["guidepercent"] as? String)?.toFloatOrNull()?.let { lp.guidePercent = it }
        if ("guidebegin" in e || "guideend" in e || "guidepercent" in e) {
            lp.orientation =
                if (e["orientation"]?.toString()?.lowercase() == "horizontal") {
                    ConstraintLayout.LayoutParams.HORIZONTAL
                } else {
                    ConstraintLayout.LayoutParams.VERTICAL
                }
        }
        px("widthmin")?.let { lp.matchConstraintMinWidth = it }
        px("widthmax")?.let { lp.matchConstraintMaxWidth = it }
        px("heightmin")?.let { lp.matchConstraintMinHeight = it }
        px("heightmax")?.let { lp.matchConstraintMaxHeight = it }

        fun dflt(key: String): Int? =
            when (e[key]?.toString()) {
                "spread" -> 0
                "wrap" -> 1
                "percent" -> 2
                else -> null
            }
        dflt("widthdefault")?.let { lp.matchConstraintDefaultWidth = it }
        dflt("heightdefault")?.let { lp.matchConstraintDefaultHeight = it }
        (e["horizontalweight"] as? Number)?.let { lp.horizontalWeight = it.toFloat() }
        (e["verticalweight"] as? Number)?.let { lp.verticalWeight = it.toFloat() }
        id("circle")?.let { lp.circleConstraint = it }
        px("circleradius")?.let { lp.circleRadius = it }
        (e["circleangle"] as? Number)?.let { lp.circleAngle = it.toFloat() }
        px("gonemargin")?.let {
            lp.goneLeftMargin = it
            lp.goneTopMargin = it
            lp.goneRightMargin = it
            lp.goneBottomMargin = it
        }
        px("gonemarginstart")?.let { lp.goneStartMargin = it }
        px("gonemarginend")?.let { lp.goneEndMargin = it }
        px("gonemargintop")?.let { lp.goneTopMargin = it }
        px("gonemarginbottom")?.let { lp.goneBottomMargin = it }
        chain(e["horizontalchainstyle"])?.let { lp.horizontalChainStyle = it }
        chain(e["verticalchainstyle"])?.let { lp.verticalChainStyle = it }
    }

    private fun chain(v: Any?): Int? =
        when (v?.toString()) {
            null -> null
            "spread" -> ConstraintLayout.LayoutParams.CHAIN_SPREAD
            "spread_inside" -> ConstraintLayout.LayoutParams.CHAIN_SPREAD_INSIDE
            "packed" -> ConstraintLayout.LayoutParams.CHAIN_PACKED
            else -> v.toString().toIntOrNull()
        }
}
