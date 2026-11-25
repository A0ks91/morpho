package com.morpho.core.inflate

import android.view.View

/**
 * Utility class for storing metadata on Views using tags.
 * This allows associating custom data with views without interfering with their normal operation.
 */
object MorphoTags {

    /** Key used for storing the blueprint ID */
    private const val KEY_BLUEPRINT_ID = 0x12345678.toInt()

    /** Key used for storing interaction data */
    private const val KEY_INTERACTION_DATA = 0x87654321.toInt()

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
    fun setBlueprintId(view: View?, blueprintId: String?) {
        view?.setTag(KEY_BLUEPRINT_ID, blueprintId)
    }

    /**
     * Gets the blueprint ID associated with a view.
     *
     * @param view The view to query
     * @return The associated blueprint ID, or null if none
     */
    fun getBlueprintId(view: View?): String? {
        return view?.getTag(KEY_BLUEPRINT_ID) as? String
    }

    /**
     * Sets interaction data associated with a view.
     *
     * @param view The view to tag
     * @param data The interaction data to associate, or null to clear
     */
    fun setInteractionData(view: View?, data: Any?) {
        view?.setTag(KEY_INTERACTION_DATA, data)
    }

    /**
     * Gets the interaction data associated with a view.
     *
     * @param view The view to query
     * @return The associated interaction data, or null if none
     */
    fun getInteractionData(view: View?): Any? {
        return view?.getTag(KEY_INTERACTION_DATA)
    }

    /**
     * Sets the state checksum associated with a view.
     *
     * @param view The view to tag
     * @param checksum The state checksum to associate, or 0 to clear
     */
    fun setStateChecksum(view: View?, checksum: Int) {
        view?.setTag(KEY_STATE_CHECKSUM, checksum)
    }

    /**
     * Gets the state checksum associated with a view.
     *
     * @param view The view to query
     * @return The associated state checksum, or 0 if none
     */
    fun getStateChecksum(view: View?): Int {
        return view?.getTag(KEY_STATE_CHECKSUM) as? Int ?: 0
    }

    fun setViewType(view: View?, type: String?) {
        view?.setTag(KEY_VIEW_TYPE, type)
    }

    fun getViewType(view: View?): String? {
        return view?.getTag(KEY_VIEW_TYPE) as? String
    }

    /**
     * Clears all MorphoTags metadata from a view.
     *
     * @param view The view to clear
     */
    fun clear(view: View?) {
        view?.let {
            it.setTag(KEY_BLUEPRINT_ID, null)
            it.setTag(KEY_INTERACTION_DATA, null)
            it.setTag(KEY_STATE_CHECKSUM, 0)
            it.setTag(KEY_VIEW_TYPE, null)
        }
    }
}