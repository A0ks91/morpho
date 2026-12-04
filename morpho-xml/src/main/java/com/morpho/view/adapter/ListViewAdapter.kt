package com.morpho.view.adapter

import android.content.Context
import android.widget.ListView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Adapter for ListView: divider height, choice mode, fast scroll, stack from bottom. */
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
    override fun createView(context: Context): ListView = ListView(context)

    override fun applyAttributes(
        view: ListView,
        blueprint: ViewBlueprint,
    ) {
        // Shared view properties first.
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: ListView) {
        // Clear the previous binding.
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        // No stale children.
        view.removeAllViews()
    }
}
