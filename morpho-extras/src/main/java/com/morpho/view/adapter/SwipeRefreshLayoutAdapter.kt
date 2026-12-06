package com.morpho.view.adapter

import android.content.Context
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr
import com.morpho.core.render.ResourceResolver

/**
 * SwipeRefreshLayout: `refreshing` (Boolean), `colorScheme` (list of colors),
 * `progressBackgroundColor` (color) and `distanceToTrigger` (px).
 */
@com.morpho.annot.MorphoInternalApi public class SwipeRefreshLayoutAdapter : ViewAdapter<SwipeRefreshLayout> {
    override fun createView(context: Context): SwipeRefreshLayout = SwipeRefreshLayout(context)

    override fun applyAttributes(
        view: SwipeRefreshLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        frame.intOrNull(Attr.SWIPE_DISTANCE_TO_TRIGGER)?.let { view.setDistanceToTriggerSync(it) }
        colorOf(frame.getAttr(Attr.SWIPE_PROGRESS_BACKGROUND))?.let { view.setProgressBackgroundColorSchemeColor(it) }
        colors(frame.getAttr(Attr.SWIPE_COLOR_SCHEME))?.let { view.setColorSchemeColors(*it) }
        // Last: showing the spinner needs the colors above already set.
        frame.flag(Attr.SWIPE_REFRESHING)?.let { if (view.isRefreshing != it) view.isRefreshing = it }
    }

    private fun colors(v: Any?): IntArray? {
        val list = (v as? List<*>)?.mapNotNull(::colorOf) ?: colorOf(v)?.let { listOf(it) } ?: return null
        return if (list.isEmpty()) null else list.toIntArray()
    }

    private fun colorOf(v: Any?): Int? =
        when (v) {
            is Int -> v
            is Long -> v.toInt()
            is String -> ResourceResolver.resolveColorLiteral(v)
            else -> null
        }

    override fun captureDefaults(view: SwipeRefreshLayout) {
        CreatedDefaults.capture(view, CreatedDefaults.Refreshing(view.isRefreshing))
    }

    /** A recycled refresh layout must not come back still spinning. */
    override fun resetForPool(view: SwipeRefreshLayout) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.Refreshing ?: return
        if (view.isRefreshing != created.value) view.isRefreshing = created.value
    }
}
