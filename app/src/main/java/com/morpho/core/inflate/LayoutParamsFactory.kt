package com.morpho.core.inflate

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import com.google.android.flexbox.FlexboxLayout
import com.morpho.core.parser.LayoutParamsBlueprint
import com.morpho.view.adapter.FlexNames

/**
 * Builds the LayoutParams a parent needs from a [LayoutParamsBlueprint]. Parent-specific
 * values (constraints, relative rules, grid cells) come from `extras`; names are matched
 * ignoring case, underscores, a `layout_` prefix and a trailing `Of`, so `constraintTop_toBottomOf`,
 * `constrainTopToBottom` and `topToBottom` all mean the same thing.
 */
internal object LayoutParamsFactory {
    fun create(parent: ViewGroup, bp: LayoutParamsBlueprint, idOf: (String) -> Int): ViewGroup.LayoutParams {
        val extras = bp.extras?.entries?.associate { normalize(it.key) to it.value } ?: emptyMap()
        val lp: ViewGroup.LayoutParams = when (parent) {
            is LinearLayout -> LinearLayout.LayoutParams(bp.width, bp.height).also {
                it.weight = bp.weight
                it.gravity = bp.gravity
            }
            is FlexboxLayout -> FlexboxLayout.LayoutParams(bp.width, bp.height).also { applyFlex(it, extras) }
            is ConstraintLayout -> ConstraintLayout.LayoutParams(bp.width, bp.height).also { applyConstraints(it, extras, idOf) }
            is CoordinatorLayout -> CoordinatorLayout.LayoutParams(bp.width, bp.height).also { it.gravity = bp.gravity }
            is FrameLayout -> FrameLayout.LayoutParams(bp.width, bp.height).also { it.gravity = bp.gravity }
            is RelativeLayout -> RelativeLayout.LayoutParams(bp.width, bp.height).also { applyRelative(it, extras, idOf) }
            is GridLayout -> GridLayout.LayoutParams(spec(extras, "row", "rowspan"), spec(extras, "column", "columnspan")).also {
                it.width = bp.width
                it.height = bp.height
            }
            else -> ViewGroup.MarginLayoutParams(bp.width, bp.height)
        }
        (lp as? ViewGroup.MarginLayoutParams)?.let {
            it.setMargins(bp.margins.left, bp.margins.top, bp.margins.right, bp.margins.bottom)
            if (bp.margins.start != NO_MARGIN) it.marginStart = bp.margins.start
            if (bp.margins.end != NO_MARGIN) it.marginEnd = bp.margins.end
        }
        return lp
    }

    const val NO_MARGIN = Int.MIN_VALUE

    internal fun normalize(key: String): String {
        var k = key.lowercase().replace("_", "")
        if (k.startsWith("layout")) k = k.removePrefix("layout")
        if (k.startsWith("constraint")) k = k.removePrefix("constraint")
        else if (k.startsWith("constrain")) k = k.removePrefix("constrain")
        if (k.endsWith("of")) k = k.removeSuffix("of")
        return k
    }

    private fun targetId(value: Any?, idOf: (String) -> Int, parentId: Int): Int? {
        val name = value?.toString()?.substringAfterLast('/') ?: return null
        return if (name == "parent") parentId else idOf(name)
    }

    private fun applyFlex(lp: FlexboxLayout.LayoutParams, e: Map<String, Any>) {
        (e["order"] as? Number)?.let { lp.order = it.toInt() }
        (e["flexgrow"] as? Number)?.let { lp.flexGrow = it.toFloat() }
        (e["flexshrink"] as? Number)?.let { lp.flexShrink = it.toFloat() }
        (e["flexbasispercent"] as? Number)?.let { lp.flexBasisPercent = it.toFloat() }
        FlexNames.resolve(e["alignself"], FlexNames.ALIGN_SELF)?.let { lp.alignSelf = it }
    }

    private fun flag(v: Any?): Boolean = v == true || v == "true"

    private fun applyConstraints(lp: ConstraintLayout.LayoutParams, e: Map<String, Any>, idOf: (String) -> Int) {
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
        fun px(key: String): Int? = e[key]?.let { v -> (v as? Number)?.toInt() ?: com.morpho.core.render.ResourceResolver.resolveDimensionPx(v.toString()) }
        px("guidebegin")?.let { lp.guideBegin = it }
        px("guideend")?.let { lp.guideEnd = it }
        (e["guidepercent"] as? Number)?.let { lp.guidePercent = it.toFloat() }
        (e["guidepercent"] as? String)?.toFloatOrNull()?.let { lp.guidePercent = it }
        if ("guidebegin" in e || "guideend" in e || "guidepercent" in e) {
            lp.orientation = if (e["orientation"]?.toString()?.lowercase() == "horizontal") ConstraintLayout.LayoutParams.HORIZONTAL
                else ConstraintLayout.LayoutParams.VERTICAL
        }
        px("widthmin")?.let { lp.matchConstraintMinWidth = it }
        px("widthmax")?.let { lp.matchConstraintMaxWidth = it }
        px("heightmin")?.let { lp.matchConstraintMinHeight = it }
        px("heightmax")?.let { lp.matchConstraintMaxHeight = it }
        fun dflt(key: String): Int? = when (e[key]?.toString()) { "spread" -> 0; "wrap" -> 1; "percent" -> 2; else -> null }
        dflt("widthdefault")?.let { lp.matchConstraintDefaultWidth = it }
        dflt("heightdefault")?.let { lp.matchConstraintDefaultHeight = it }
        (e["horizontalweight"] as? Number)?.let { lp.horizontalWeight = it.toFloat() }
        (e["verticalweight"] as? Number)?.let { lp.verticalWeight = it.toFloat() }
        id("circle")?.let { lp.circleConstraint = it }
        px("circleradius")?.let { lp.circleRadius = it }
        (e["circleangle"] as? Number)?.let { lp.circleAngle = it.toFloat() }
        px("gonemargin")?.let { lp.goneLeftMargin = it; lp.goneTopMargin = it; lp.goneRightMargin = it; lp.goneBottomMargin = it }
        px("gonemarginstart")?.let { lp.goneStartMargin = it }
        px("gonemarginend")?.let { lp.goneEndMargin = it }
        px("gonemargintop")?.let { lp.goneTopMargin = it }
        px("gonemarginbottom")?.let { lp.goneBottomMargin = it }
        chain(e["horizontalchainstyle"])?.let { lp.horizontalChainStyle = it }
        chain(e["verticalchainstyle"])?.let { lp.verticalChainStyle = it }
    }

    private fun chain(v: Any?): Int? = when (v?.toString()) {
        null -> null
        "spread" -> ConstraintLayout.LayoutParams.CHAIN_SPREAD
        "spread_inside" -> ConstraintLayout.LayoutParams.CHAIN_SPREAD_INSIDE
        "packed" -> ConstraintLayout.LayoutParams.CHAIN_PACKED
        else -> v.toString().toIntOrNull()
    }

    private fun applyRelative(lp: RelativeLayout.LayoutParams, e: Map<String, Any>, idOf: (String) -> Int) {
        val flags = mapOf(
            "alignparenttop" to RelativeLayout.ALIGN_PARENT_TOP, "alignparentbottom" to RelativeLayout.ALIGN_PARENT_BOTTOM,
            "alignparentleft" to RelativeLayout.ALIGN_PARENT_LEFT, "alignparentright" to RelativeLayout.ALIGN_PARENT_RIGHT,
            "alignparentstart" to RelativeLayout.ALIGN_PARENT_START, "alignparentend" to RelativeLayout.ALIGN_PARENT_END,
            "centerinparent" to RelativeLayout.CENTER_IN_PARENT, "centerhorizontal" to RelativeLayout.CENTER_HORIZONTAL,
            "centervertical" to RelativeLayout.CENTER_VERTICAL
        )
        for ((k, rule) in flags) if (flag(e[k])) lp.addRule(rule)
        val targets = mapOf(
            "below" to RelativeLayout.BELOW, "above" to RelativeLayout.ABOVE,
            "toleft" to RelativeLayout.LEFT_OF, "toright" to RelativeLayout.RIGHT_OF,
            "tostart" to RelativeLayout.START_OF, "toend" to RelativeLayout.END_OF,
            "aligntop" to RelativeLayout.ALIGN_TOP, "alignbottom" to RelativeLayout.ALIGN_BOTTOM,
            "alignleft" to RelativeLayout.ALIGN_LEFT, "alignright" to RelativeLayout.ALIGN_RIGHT,
            "alignbaseline" to RelativeLayout.ALIGN_BASELINE
        )
        for ((k, rule) in targets) targetId(e[k], idOf, 0)?.let { lp.addRule(rule, it) }
    }

    private fun spec(e: Map<String, Any>, start: String, span: String): GridLayout.Spec {
        val s = (e[start] as? Number)?.toInt() ?: GridLayout.UNDEFINED
        val n = (e[span] as? Number)?.toInt() ?: 1
        return GridLayout.spec(s, n)
    }
}
