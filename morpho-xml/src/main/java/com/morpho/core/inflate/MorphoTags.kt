package com.morpho.core.inflate

import android.view.View
import android.view.ViewGroup

/**
 * Utility class for storing metadata on Views using tags.
 * This allows associating custom data with views without interfering with their normal operation.
 */
@com.morpho.annot.MorphoInternalApi public object MorphoTags {
    /** Key used for storing interaction data */
    private const val KEY_INTERACTION_DATA = 0x87654321.toInt()

    /** Holds the additive event listeners InteractionController installed, so recycling can remove them. */
    @com.morpho.annot.MorphoInternalApi public const val KEY_INSTALLED_EVENTS: Int = 0x7A0B1C2E

    /**
     * The view type a view was inflated as, for `ViewPool.release`.
     *
     * One side map instead of a tag per view: the view's own id is its identity, so the only thing left to
     * remember is the type. Keyed by the view itself because a view with no id (`View.NO_ID`) would collide
     * with every other id-less view in a map keyed by id, and those views would be pooled under the wrong type.
     */
    private val viewTypes = java.util.concurrent.ConcurrentHashMap<View, String>()

    /** Records the type a view was inflated as, so recycling can return it to the right pool. */
    public fun setViewType(
        view: View?,
        type: String?,
    ) {
        if (view == null) return
        if (type == null) viewTypes.remove(view) else viewTypes[view] = type
    }

    /** The type a view was inflated as, or null when it never came through Morpho. */
    public fun getViewType(view: View?): String? = view?.let { viewTypes[it] }

    /**
     * Sets interaction data associated with a view.
     *
     * @param view The view to tag
     * @param data The interaction data to associate, or null to clear
     */
    public fun setInteractionData(
        view: View?,
        data: Any?,
    ) {
        view?.setTag(KEY_INTERACTION_DATA, data)
    }

    /**
     * Gets the interaction data associated with a view.
     *
     * @param view The view to query
     * @return The associated interaction data, or null if none
     */
    public fun getInteractionData(view: View?): Any? = view?.getTag(KEY_INTERACTION_DATA)

    /** Key used for the blueprint currently applied to the view (incremental reload). */
    private const val KEY_APPLIED_BLUEPRINT = 0x2468ACE0

    /** How many of a ViewGroup's children are its own (not inflated from a blueprint). */
    private const val KEY_CHILD_BASELINE = 0x0F1E2D3C

    /**
     * Number of leading children a ViewGroup keeps that Morpho did not inflate
     * (a picker's internal spinner, for example). Children past the baseline
     * are Morpho's and may be removed on re-inflate or recycling; the baseline
     * ones never are (full review F7: removeAllViews stripped pickers bare).
     */
    public fun setChildBaseline(
        view: View?,
        baseline: Int,
    ) {
        view?.setTag(KEY_CHILD_BASELINE, baseline)
    }

    public fun getChildBaseline(view: View?): Int? = view?.getTag(KEY_CHILD_BASELINE) as? Int

    /** Removes only the children Morpho inflated into [view], keeping its internal ones. */
    public fun removeMorphoChildren(view: ViewGroup) {
        val baseline = getChildBaseline(view) ?: return
        while (view.childCount > baseline) view.removeViewAt(view.childCount - 1)
    }

    public fun setAppliedBlueprint(
        view: View?,
        blueprint: Any?,
    ) {
        view?.setTag(KEY_APPLIED_BLUEPRINT, blueprint)
    }

    /** The same tag, as whatever kind of node built the view: a compiled blueprint or a node read from a plan. */
    public fun setAppliedFrame(
        view: View?,
        frame: Any?,
    ) {
        view?.setTag(KEY_APPLIED_BLUEPRINT, frame)
    }

    public fun getAppliedFrame(view: View?): com.morpho.core.parser.ViewFrame? =
        view?.getTag(KEY_APPLIED_BLUEPRINT) as? com.morpho.core.parser.ViewFrame

    public fun getAppliedBlueprint(view: View?): com.morpho.core.parser.ViewBlueprint? =
        view?.getTag(KEY_APPLIED_BLUEPRINT) as? com.morpho.core.parser.ViewBlueprint

    /**
     * Clears the identity tags from a recycled view. The child baseline and the installed-events tag are left:
     * the first describes the view's own children, which survive recycling, and the second is released by the
     * event controller that installed it.
     */
    public fun clear(view: View?) {
        view?.let {
            viewTypes.remove(it)
            it.setTag(KEY_INTERACTION_DATA, null)
            it.setTag(KEY_APPLIED_BLUEPRINT, null)
        }
    }
}
