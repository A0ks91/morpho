package com.morpho.view.adapter

import android.content.Context
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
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

@com.morpho.annot.MorphoInternalApi public class RecyclerViewAdapter : ViewAdapter<RecyclerView>, TableDrivenAdapter {
    /**
     * Rows are per instance because the layout group calls this adapter's own helpers. One table
     * per adapter instance, built on first apply.
     */
    private val table: Array<AttrRow?> by lazy {
        AttrTable.build(
            // The five layout ids share one row; the group lead is the only one that does the work.
            Attr.RV_LAYOUT_MANAGER to AttrRow { v, bp -> if (isGroupLead(bp, Attr.RV_LAYOUT_MANAGER)) layoutGroup(v as RecyclerView, bp) },
            Attr.ORIENTATION to AttrRow { v, bp -> if (isGroupLead(bp, Attr.ORIENTATION)) layoutGroup(v as RecyclerView, bp) },
            Attr.RV_REVERSE_LAYOUT to AttrRow { v, bp -> if (isGroupLead(bp, Attr.RV_REVERSE_LAYOUT)) layoutGroup(v as RecyclerView, bp) },
            Attr.RV_SPAN_COUNT to AttrRow { v, bp -> if (isGroupLead(bp, Attr.RV_SPAN_COUNT)) layoutGroup(v as RecyclerView, bp) },
            Attr.RV_STACK_FROM_END to AttrRow { v, bp -> if (isGroupLead(bp, Attr.RV_STACK_FROM_END)) layoutGroup(v as RecyclerView, bp) },
            Attr.RV_FIXED_SIZE to AttrRow { v, bp -> bp.flag(Attr.RV_FIXED_SIZE)?.let { (v as RecyclerView).setHasFixedSize(it) } },
            Attr.RV_ITEM_ANIMATOR to AttrRow { v, bp ->
                if (bp.string(Attr.RV_ITEM_ANIMATOR)?.lowercase() == "none") (v as RecyclerView).itemAnimator = null
            },
            Attr.RV_SNAP to AttrRow { v, bp -> applySnap(v as RecyclerView, bp.string(Attr.RV_SNAP)) },
            Attr.RV_ITEM_SPACING to AttrRow { v, bp ->
                applySpacing(v as RecyclerView, bp.floatOrNull(Attr.RV_ITEM_SPACING)?.takeIf { it.isFinite() }?.toInt() ?: 0)
            },
            Attr.RV_ITEM_VIEW_CACHE_SIZE to AttrRow { v, bp ->
                bp.intOrNull(Attr.RV_ITEM_VIEW_CACHE_SIZE)?.let { (v as RecyclerView).setItemViewCacheSize(it.coerceAtLeast(0)) }
            },
        )
    }

    override fun createView(context: Context): RecyclerView = RecyclerView(context).apply { layoutManager = LinearLayoutManager(context) }

    override fun applyAttributes(
        view: RecyclerView,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        AttrTable.apply(table, view, frame)
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table)

    /**
     * The layout manager is not one attribute: kind, orientation, reverse, span count and
     * stack-from-end all feed a single creation call, and the custom registered-manager path
     * resolves against the manager already installed. All five ids point here, and [isGroupLead]
     * lets exactly one of them run it, so a node setting four of them still builds one manager.
     */
    private fun layoutGroup(
        view: RecyclerView,
        bp: ViewFrame,
    ) {
        val kind = ListLayout.parse(bp.string(Attr.RV_LAYOUT_MANAGER))
        val vertical =
            !(
                bp.string(Attr.ORIENTATION)?.lowercase() == "horizontal" ||
                    bp.intOrNull(Attr.ORIENTATION) == RecyclerView.HORIZONTAL
            )
        val orientation = if (vertical) RecyclerView.VERTICAL else RecyclerView.HORIZONTAL
        val reverse = bp.flag(Attr.RV_REVERSE_LAYOUT) ?: false
        val spans = (bp.intOrNull(Attr.RV_SPAN_COUNT) ?: 2).coerceAtLeast(1)
        val custom = bp.string(Attr.RV_LAYOUT_MANAGER)
        if (kind == null && ListLayoutManagers.isRegistered(custom)) {
            ListLayoutManagers.resolve(custom, view.context, orientation, reverse, spans, view.layoutManager)
                ?.let { if (it !== view.layoutManager) view.layoutManager = it }
        } else if (kind != null ||
            bp.hasAttr(Attr.ORIENTATION) ||
            bp.hasAttr(Attr.RV_REVERSE_LAYOUT) ||
            bp.hasAttr(Attr.RV_SPAN_COUNT)
        ) {
            view.layoutManager = createManager(view.context, kind ?: ListLayout.LINEAR, orientation, reverse, spans, view.layoutManager)
        }
        // Not its own row: stack-from-end has to land on the manager this group just installed.
        val fromEnd = bp.flag(Attr.RV_STACK_FROM_END)
        val lm = view.layoutManager
        if (lm is LinearLayoutManager && (fromEnd != null || lm.stackFromEnd)) lm.stackFromEnd = fromEnd ?: false
    }

    /**
     * True for the highest-priority present key of the layout group, so the group runs once: a key
     * steps aside only for a key above it, never for one below it.
     */
    private fun isGroupLead(
        bp: ViewFrame,
        key: Int,
    ): Boolean {
        val manager = bp.hasAttr(Attr.RV_LAYOUT_MANAGER)
        val orientation = bp.hasAttr(Attr.ORIENTATION)
        val reverse = bp.hasAttr(Attr.RV_REVERSE_LAYOUT)
        val spans = bp.hasAttr(Attr.RV_SPAN_COUNT)
        return when (key) {
            Attr.RV_LAYOUT_MANAGER -> true
            Attr.ORIENTATION -> !manager
            Attr.RV_REVERSE_LAYOUT -> !manager && !orientation
            Attr.RV_SPAN_COUNT -> !manager && !orientation && !reverse
            else -> !manager && !orientation && !reverse && !spans
        }
    }

    /** "linear" snaps to the nearest item edge, "pager" one page per fling; anything else (or none) detaches. */
    private fun applySnap(
        view: RecyclerView,
        value: String?,
    ) {
        val kind = value?.trim()?.lowercase()?.takeIf { it == "linear" || it == "pager" }
        val old = view.getTag(SNAP_TAG) as? androidx.recyclerview.widget.SnapHelper
        val oldKind = view.getTag(SNAP_KIND_TAG) as? String
        if (kind == oldKind) return
        old?.attachToRecyclerView(null)
        val helper: androidx.recyclerview.widget.SnapHelper? =
            when (kind) {
                "linear" -> androidx.recyclerview.widget.LinearSnapHelper()
                "pager" -> androidx.recyclerview.widget.PagerSnapHelper()
                else -> null
            }
        helper?.attachToRecyclerView(view)
        view.setTag(SNAP_TAG, helper)
        view.setTag(SNAP_KIND_TAG, kind)
    }

    private fun applySpacing(
        view: RecyclerView,
        px: Int,
    ) {
        val old = view.getTag(SPACING_TAG) as? SpacingDecoration
        if (old?.px == px.coerceAtLeast(0).takeIf { it > 0 }) return
        old?.let { view.removeItemDecoration(it) }
        val next = if (px > 0) SpacingDecoration(px) else null
        next?.let { view.addItemDecoration(it) }
        view.setTag(SPACING_TAG, next)
    }

    /** Equal space between items on both axes (half on each side, so grids stay even). */
    internal class SpacingDecoration(val px: Int) : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: android.graphics.Rect,
            view: android.view.View,
            parent: RecyclerView,
            state: RecyclerView.State,
        ) {
            val half = px / 2
            outRect.set(half, half, half, half)
        }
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

    /** Puts a RecyclerView back to its fresh state; the view pool calls it when a RecyclerView is recycled. */
    override fun reset(view: RecyclerView) {
        view.adapter = null
        applySnap(view, null)
        applySpacing(view, 0)
        view.setItemViewCacheSize(DEFAULT_CACHE)
        // itemAnimator="none" and a fixed size belong to the layout the view came from.
        if (view.itemAnimator == null) view.itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator()
        view.setHasFixedSize(false)
        (view.layoutManager as? LinearLayoutManager)?.stackFromEnd = false
    }

    private companion object {
        const val SNAP_TAG = 0x7A0B1C51
        const val SNAP_KIND_TAG = 0x7A0B1C52
        const val SPACING_TAG = 0x7A0B1C53
        const val DEFAULT_CACHE = 2
    }
}
