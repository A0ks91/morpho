package com.morpho.core.inflate

import android.view.View
import android.view.ViewGroup

/**
 * Utility class for storing metadata on Views using tags.
 * This allows associating custom data with views without interfering with their normal operation.
 */
@com.morpho.annot.MorphoInternalApi public object MorphoTags {
    /** Key used for storing the blueprint ID */
    private const val KEY_BLUEPRINT_ID = 0x12345678.toInt()

    /** Key used for storing interaction data */
    private const val KEY_INTERACTION_DATA = 0x87654321.toInt()

    /** Holds the additive event listeners InteractionController installed, so recycling can remove them. */
    @com.morpho.annot.MorphoInternalApi public const val KEY_INSTALLED_EVENTS: Int = 0x7A0B1C2E

    /** Key used for storing state checksum */
    private const val KEY_STATE_CHECKSUM = 0xABCDEF01.toInt()

    /** Key used for storing the blueprint view type (needed by ViewPool.release) */
    private const val KEY_VIEW_TYPE = 0x13579BDF.toInt()

    /**
     * Sets the blueprint ID associated with a view.
     *
     * @param view The view to tag
     * @param blueprintId The blueprint ID to associate, or null to clear
     */
    public fun setBlueprintId(
        view: View?,
        blueprintId: String?,
    ) {
        view?.setTag(KEY_BLUEPRINT_ID, blueprintId)
    }

    /**
     * Gets the blueprint ID associated with a view.
     *
     * @param view The view to query
     * @return The associated blueprint ID, or null if none
     */
    public fun getBlueprintId(view: View?): String? = view?.getTag(KEY_BLUEPRINT_ID) as? String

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

    /**
     * Sets the state checksum associated with a view.
     *
     * @param view The view to tag
     * @param checksum The state checksum to associate, or 0 to clear
     */
    public fun setStateChecksum(
        view: View?,
        checksum: Int,
    ) {
        view?.setTag(KEY_STATE_CHECKSUM, checksum)
    }

    /**
     * Gets the state checksum associated with a view.
     *
     * @param view The view to query
     * @return The associated state checksum, or 0 if none
     */
    public fun getStateChecksum(view: View?): Int = view?.getTag(KEY_STATE_CHECKSUM) as? Int ?: 0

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

    public fun getAppliedBlueprint(view: View?): com.morpho.core.parser.ViewBlueprint? =
        view?.getTag(KEY_APPLIED_BLUEPRINT) as? com.morpho.core.parser.ViewBlueprint

    public fun setViewType(
        view: View?,
        type: String?,
    ) {
        view?.setTag(KEY_VIEW_TYPE, type)
    }

    public fun getViewType(view: View?): String? = view?.getTag(KEY_VIEW_TYPE) as? String

    /**
     * Clears all MorphoTags metadata from a view.
     *
     * @param view The view to clear
     */
    public fun clear(view: View?) {
        view?.let {
            it.setTag(KEY_BLUEPRINT_ID, null)
            it.setTag(KEY_INTERACTION_DATA, null)
            it.setTag(KEY_STATE_CHECKSUM, 0)
            it.setTag(KEY_VIEW_TYPE, null)
            it.setTag(KEY_APPLIED_BLUEPRINT, null)
        }
    }
}
