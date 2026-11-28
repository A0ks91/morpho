package com.morpho.view.adapter

import android.content.Context
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Layout manager kinds a layout can request by name. */
@com.morpho.annot.MorphoInternalApi public enum class ListLayout {
    LINEAR,
    GRID,
    STAGGERED,
    ;

    public companion object {
        public fun parse(v: String?): ListLayout? =
            when (v?.lowercase()?.replace("_", "")?.replace("-", "")) {
                "linear", "list" -> LINEAR
                "grid" -> GRID
                "staggered", "staggeredgrid" -> STAGGERED
                else -> null
            }
    }
}

@com.morpho.annot.MorphoInternalApi public class RecyclerViewAdapter : ViewAdapter<RecyclerView> {
    override fun createView(context: Context): RecyclerView = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }

    override fun applyAttributes(
        view: RecyclerView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        val kind = ListLayout.parse(blueprint.string(Attr.RV_LAYOUT_MANAGER))
        val vertical =
            !(
                blueprint.string(Attr.ORIENTATION)?.lowercase() == "horizontal" ||
                    blueprint.intOrNull(Attr.ORIENTATION) == RecyclerView.HORIZONTAL
            )
        val orientation = if (vertical) RecyclerView.VERTICAL else RecyclerView.HORIZONTAL
        val reverse = blueprint.flag(Attr.RV_REVERSE_LAYOUT) ?: false
        val spans = (blueprint.intOrNull(Attr.RV_SPAN_COUNT) ?: 2).coerceAtLeast(1)
        val custom = blueprint.string(Attr.RV_LAYOUT_MANAGER)
        if (kind == null && ListLayoutManagers.isRegistered(custom)) {
            ListLayoutManagers.resolve(custom, view.context, orientation, reverse, spans, view.layoutManager)
                ?.let { if (it !== view.layoutManager) view.layoutManager = it }
        } else if (kind != null ||
            blueprint.hasAttr(Attr.ORIENTATION) ||
            blueprint.hasAttr(Attr.RV_REVERSE_LAYOUT) ||
            blueprint.hasAttr(Attr.RV_SPAN_COUNT)
        ) {
            view.layoutManager = createManager(view.context, kind ?: ListLayout.LINEAR, orientation, reverse, spans, view.layoutManager)
        }
        blueprint.flag(Attr.RV_FIXED_SIZE)?.let { view.setHasFixedSize(it) }
        if (blueprint.string(Attr.RV_ITEM_ANIMATOR)?.lowercase() == "none") view.itemAnimator = null
    }

    /** Reuses [current] when it already matches, so a patch does not reset scroll state. */
    private fun createManager(
        context: Context,
        kind: ListLayout,
        orientation: Int,
        reverse: Boolean,
        spans: Int,
        current: RecyclerView.LayoutManager?,
    ): RecyclerView.LayoutManager =
        when (kind) {
            ListLayout.LINEAR ->
                (current as? LinearLayoutManager)?.takeIf {
                    it.javaClass == LinearLayoutManager::class.java && it.orientation == orientation && it.reverseLayout == reverse
                } ?: LinearLayoutManager(context, orientation, reverse)
            ListLayout.GRID ->
                (current as? GridLayoutManager)?.takeIf {
                    it.orientation == orientation && it.reverseLayout == reverse && it.spanCount == spans
                } ?: GridLayoutManager(context, spans, orientation, reverse)
            ListLayout.STAGGERED ->
                (current as? StaggeredGridLayoutManager)?.takeIf {
                    it.orientation == orientation && it.reverseLayout == reverse && it.spanCount == spans
                } ?: StaggeredGridLayoutManager(spans, orientation).also { it.reverseLayout = reverse }
        }

    override fun reset(view: RecyclerView) {
        view.adapter = null
    }
}
