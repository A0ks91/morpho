package com.morpho.view.adapter

import android.content.Context
import android.widget.FrameLayout
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * View adapter for [android.widget.FrameLayout] that maps server-driven blueprint attributes
 * to native FrameLayout properties.
 *
 * This adapter handles only common view properties (visibility, alpha, background, padding)
 * via [ViewPropertyApplier.applyCommonAttributes]. FrameLayout-specific attributes (layout gravity,
 * layout margins) are handled by the layout params system rather than this adapter.
 *
 * This adapter is registered in the morpho view factory under the "FrameLayout" type key and is
 * used whenever the server-driven UI tree contains a frame layout container node.
 *
 * @see ViewAdapter
 * @see ViewPropertyApplier
 */
@com.morpho.annot.MorphoInternalApi public class FrameLayoutAdapter : ViewAdapter<FrameLayout>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t = AttrTable.build(Attr.MEASURE_ALL_CHILDREN to AttrRow { v, bp -> bp.flag(Attr.MEASURE_ALL_CHILDREN)?.let { (v as FrameLayout).measureAllChildren = it } })
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    /**
     * Creates a new [FrameLayout] instance with the given context.
     *
     * @param context The Android [Context] used to instantiate the FrameLayout.
     * @return A new, uninitialized [FrameLayout].
     */
    override fun createView(context: Context): FrameLayout = FrameLayout(context)

    /**
     * Applies blueprint attributes to the [FrameLayout].
     *
     * Delegates entirely to [ViewPropertyApplier.applyCommonAttributes] to handle shared view
     * properties (visibility, alpha, background, padding). FrameLayout-specific attributes
     * can be added here as needed.
     *
     * @param view The [FrameLayout] to configure.
     * @param blueprint The blueprint containing attribute values to apply.
     */
    override fun applyAttributes(
        view: FrameLayout,
        blueprint: ViewBlueprint,
    ) {
        /** Apply shared view properties: visibility, alpha, background, padding. */
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    /**
     * Resets the [FrameLayout] to its default state for safe reuse from a view pool.
     *
     * Clears morpho tags (blueprint ID, interaction data, state checksum) and removes all
     * child views to prevent stale children from previous bindings.
     *
     * @param view The [FrameLayout] to reset.
     */
    override fun reset(view: FrameLayout) {
        /** Clear morpho tags (blueprint ID, interaction data, state checksum) from the previous binding. */
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        /** Remove all child views to prevent stale children. */
        view.removeAllViews()
    }
}
