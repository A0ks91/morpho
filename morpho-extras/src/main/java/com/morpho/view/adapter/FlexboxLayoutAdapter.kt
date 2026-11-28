package com.morpho.view.adapter

import android.content.Context
import com.google.android.flexbox.AlignContent
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.JustifyContent
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Name tables for Flexbox values; layouts may use these names or the raw int. */
@com.morpho.annot.MorphoInternalApi public object FlexNames {
    public val DIRECTION: Map<String, Int> =
        mapOf(
            "row" to FlexDirection.ROW,
            "rowreverse" to FlexDirection.ROW_REVERSE,
            "column" to FlexDirection.COLUMN,
            "columnreverse" to FlexDirection.COLUMN_REVERSE,
        )
    public val WRAP: Map<String, Int> = mapOf("nowrap" to FlexWrap.NOWRAP, "wrap" to FlexWrap.WRAP, "wrapreverse" to FlexWrap.WRAP_REVERSE)
    public val JUSTIFY: Map<String, Int> =
        mapOf(
            "flexstart" to JustifyContent.FLEX_START,
            "flexend" to JustifyContent.FLEX_END,
            "center" to JustifyContent.CENTER,
            "spacebetween" to JustifyContent.SPACE_BETWEEN,
            "spacearound" to JustifyContent.SPACE_AROUND,
            "spaceevenly" to JustifyContent.SPACE_EVENLY,
        )
    public val ALIGN_ITEMS: Map<String, Int> =
        mapOf(
            "flexstart" to AlignItems.FLEX_START,
            "flexend" to AlignItems.FLEX_END,
            "center" to AlignItems.CENTER,
            "baseline" to AlignItems.BASELINE,
            "stretch" to AlignItems.STRETCH,
        )
    public val ALIGN_CONTENT: Map<String, Int> =
        mapOf(
            "flexstart" to AlignContent.FLEX_START,
            "flexend" to AlignContent.FLEX_END,
            "center" to AlignContent.CENTER,
            "spacebetween" to AlignContent.SPACE_BETWEEN,
            "spacearound" to AlignContent.SPACE_AROUND,
            "stretch" to AlignContent.STRETCH,
        )

    /** AlignSelf shares AlignItems values and adds auto (-1). */
    public val ALIGN_SELF: Map<String, Int> = ALIGN_ITEMS + ("auto" to -1)

    /** Resolves a name (case, `_` and `-` ignored) or a number to its int value. */
    public fun resolve(
        value: Any?,
        table: Map<String, Int>,
    ): Int? =
        when (value) {
            is Number -> value.toInt()
            is String -> table[value.lowercase().replace("_", "").replace("-", "")] ?: value.toIntOrNull()
            else -> null
        }
}

@com.morpho.annot.MorphoInternalApi public class FlexboxLayoutAdapter : ViewAdapter<FlexboxLayout> {
    override fun createView(context: Context): FlexboxLayout = FlexboxLayout(context)

    override fun applyAttributes(
        view: FlexboxLayout,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        FlexNames.resolve(blueprint.getAttr(Attr.FLEX_DIRECTION), FlexNames.DIRECTION)?.let { view.flexDirection = it }
        FlexNames.resolve(blueprint.getAttr(Attr.FLEX_WRAP), FlexNames.WRAP)?.let { view.flexWrap = it }
        FlexNames.resolve(blueprint.getAttr(Attr.JUSTIFY_CONTENT), FlexNames.JUSTIFY)?.let { view.justifyContent = it }
        FlexNames.resolve(blueprint.getAttr(Attr.ALIGN_ITEMS), FlexNames.ALIGN_ITEMS)?.let { view.alignItems = it }
        FlexNames.resolve(blueprint.getAttr(Attr.ALIGN_CONTENT), FlexNames.ALIGN_CONTENT)?.let { view.alignContent = it }
    }

    override fun reset(view: FlexboxLayout) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        view.removeAllViews()
    }
}
