package com.morpho.view.adapter

import android.content.Context
import android.widget.ListView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * View adapter for [android.widget.ListView] that maps server-driven blueprint attributes
 * to native ListView properties.
 *
 * This adapter handles only common view properties (visibility, alpha, background, padding)
 * via [ViewPropertyApplier.applyCommonAttributes]. ListView-specific attributes (divider, choice mode,
 * etc.) can be added as the server-driven UI schema evolves.
 *
 * This adapter is registered in the morpho view factory under the "ListView" type key and is
 * used whenever the server-driven UI tree contains a list container node.
 *
 * @see ViewAdapter
 * @see ViewPropertyApplier
 */
@com.morpho.annot.MorphoInternalApi public class ListViewAdapter : ViewAdapter<ListView>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.LIST_DIVIDER_HEIGHT to AttrRow { v, bp -> bp.intOrNull(Attr.LIST_DIVIDER_HEIGHT)?.let { (v as ListView).dividerHeight = it } },
                    Attr.LIST_CHOICE_MODE to AttrRow { v, bp ->
                        val view = v as ListView
                        bp.string(Attr.LIST_CHOICE_MODE)?.let { name ->
                            view.choiceMode =
                                when (name.lowercase().replace("_", "")) {
                                    "single" -> ListView.CHOICE_MODE_SINGLE
                                    "multiple" -> ListView.CHOICE_MODE_MULTIPLE
                                    "multiplemodal" -> ListView.CHOICE_MODE_MULTIPLE_MODAL
                                    "none" -> ListView.CHOICE_MODE_NONE
                                    else -> name.toIntOrNull() ?: view.choiceMode
                                }
                        }
                    },
                    Attr.LIST_FAST_SCROLL to AttrRow { v, bp -> bp.flag(Attr.LIST_FAST_SCROLL)?.let { (v as ListView).isFastScrollEnabled = it } },
                    Attr.LIST_STACK_FROM_BOTTOM to AttrRow { v, bp -> bp.flag(Attr.LIST_STACK_FROM_BOTTOM)?.let { (v as ListView).isStackFromBottom = it } },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    /**
     * Creates a new [ListView] instance with the given context.
     *
     * @param context The Android [Context] used to instantiate the ListView.
     * @return A new, uninitialized [ListView].
     */
    override fun createView(context: Context): ListView = ListView(context)

    /**
     * Applies blueprint attributes to the [ListView].
     *
     * Delegates entirely to [ViewPropertyApplier.applyCommonAttributes] to handle shared view
     * properties (visibility, alpha, background, padding). ListView-specific attributes
     * can be added here as needed.
     *
     * @param view The [ListView] to configure.
     * @param blueprint The blueprint containing attribute values to apply.
     */
    override fun applyAttributes(
        view: ListView,
        blueprint: ViewBlueprint,
    ) {
        /** Apply shared view properties: visibility, alpha, background, padding. */
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    /**
     * Resets the [ListView] to its default state for safe reuse from a view pool.
     *
     * Clears morpho tags (blueprint ID, interaction data, state checksum) and removes all
     * child views to prevent stale children from previous bindings.
     *
     * @param view The [ListView] to reset.
     */
    override fun reset(view: ListView) {
        /** Clear morpho tags (blueprint ID, interaction data, state checksum) from the previous binding. */
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        /** Remove all child views to prevent stale children. */
        view.removeAllViews()
    }
}
