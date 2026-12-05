package com.morpho.core.inflate

import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import com.morpho.core.parser.LayoutParamsBlueprint

/**
 * Builds the LayoutParams a parent needs from a [LayoutParamsBlueprint]. Parent-specific
 * values (constraints, relative rules, grid cells) come from `extras`; names are matched
 * ignoring case, underscores, a `layout_` prefix and a trailing `Of`, so `constraintTop_toBottomOf`,
 * `constrainTopToBottom` and `topToBottom` all mean the same thing.
 */
@com.morpho.annot.MorphoInternalApi public object LayoutParamsFactory {
    public fun create(
        parent: ViewGroup,
        bp: LayoutParamsBlueprint,
        idOf: (String) -> Int,
    ): ViewGroup.LayoutParams {
        val extras = bp.extras?.entries?.associate { normalize(it.key) to it.value } ?: emptyMap()
        val lp: ViewGroup.LayoutParams =
            com.morpho.core.view.ViewHooks
                .layoutParams(parent, bp, extras, idOf) ?: when (parent) {
                is LinearLayout ->
                    LinearLayout.LayoutParams(bp.width, bp.height).also {
                        it.weight = bp.weight
                        it.gravity = bp.gravity
                    }
                is FrameLayout -> FrameLayout.LayoutParams(bp.width, bp.height).also { it.gravity = bp.gravity }
                is RelativeLayout -> RelativeLayout.LayoutParams(bp.width, bp.height).also { applyRelative(it, extras, idOf) }
                is GridLayout ->
                    GridLayout.LayoutParams(spec(extras, "row", "rowspan"), spec(extras, "column", "columnspan")).also {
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

    /**
     * The parent's own params type at the default shape, so `addView` keeps them instead of converting them into a
     * second allocation. Unknown parents get plain [ViewGroup.MarginLayoutParams], which their own conversion accepts.
     */
    public fun createDefault(parent: ViewGroup): ViewGroup.LayoutParams =
        when (parent) {
            is LinearLayout -> LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            is FrameLayout -> FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            is RelativeLayout -> RelativeLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            is GridLayout -> GridLayout.LayoutParams()
            else -> ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

    public const val NO_MARGIN: Int = Int.MIN_VALUE

    @com.morpho.annot.MorphoInternalApi public fun normalize(key: String): String =
        com.morpho.core.parser.LayoutKeys
            .normalize(key)

    @com.morpho.annot.MorphoInternalApi public fun targetId(
        value: Any?,
        idOf: (String) -> Int,
        parentId: Int,
    ): Int? {
        val name = value?.toString()?.substringAfterLast('/') ?: return null
        return if (name == "parent") parentId else idOf(name)
    }

    private fun flag(v: Any?): Boolean = v == true || v == "true"

    private fun applyRelative(
        lp: RelativeLayout.LayoutParams,
        e: Map<String, Any>,
        idOf: (String) -> Int,
    ) {
        val flags =
            mapOf(
                "alignparenttop" to RelativeLayout.ALIGN_PARENT_TOP,
                "alignparentbottom" to RelativeLayout.ALIGN_PARENT_BOTTOM,
                "alignparentleft" to RelativeLayout.ALIGN_PARENT_LEFT,
                "alignparentright" to RelativeLayout.ALIGN_PARENT_RIGHT,
                "alignparentstart" to RelativeLayout.ALIGN_PARENT_START,
                "alignparentend" to RelativeLayout.ALIGN_PARENT_END,
                "centerinparent" to RelativeLayout.CENTER_IN_PARENT,
                "centerhorizontal" to RelativeLayout.CENTER_HORIZONTAL,
                "centervertical" to RelativeLayout.CENTER_VERTICAL,
            )
        for ((k, rule) in flags) if (flag(e[k])) lp.addRule(rule)
        val targets =
            mapOf(
                "below" to RelativeLayout.BELOW,
                "above" to RelativeLayout.ABOVE,
                "toleft" to RelativeLayout.LEFT_OF,
                "toright" to RelativeLayout.RIGHT_OF,
                "tostart" to RelativeLayout.START_OF,
                "toend" to RelativeLayout.END_OF,
                "aligntop" to RelativeLayout.ALIGN_TOP,
                "alignbottom" to RelativeLayout.ALIGN_BOTTOM,
                "alignleft" to RelativeLayout.ALIGN_LEFT,
                "alignright" to RelativeLayout.ALIGN_RIGHT,
                "alignbaseline" to RelativeLayout.ALIGN_BASELINE,
            )
        for ((k, rule) in targets) targetId(e[k], idOf, 0)?.let { lp.addRule(rule, it) }
    }

    private fun spec(
        e: Map<String, Any>,
        start: String,
        span: String,
    ): GridLayout.Spec {
        val s = (e[start] as? Number)?.toInt() ?: GridLayout.UNDEFINED
        val n = (e[span] as? Number)?.toInt() ?: 1
        return GridLayout.spec(s, n)
    }
}
