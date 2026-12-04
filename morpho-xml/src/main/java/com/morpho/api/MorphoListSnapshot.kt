package com.morpho.api

import android.os.Bundle
import android.os.Parcelable
import androidx.recyclerview.widget.RecyclerView

/**
 * Remembers where a Morpho list was, so a restored screen shows the list at the same place instead
 * of jumping back to the top.
 *
 * What this carries is the layout manager's own saved state, which is the position plus the offset
 * of the first visible row, and works the same for a linear, grid or staggered manager. What it
 * cannot carry is the rows' content, because Morpho does not own the items: the app supplies the row
 * view and fills it. So the content comes back when the app supplies its data again, and until then
 * the list keeps its place.
 */
public object MorphoListSnapshot {
    /** Bundle key the snapshot travels under when it is packed into another bundle. */
    public const val KEY: String = "com.morpho.liststate"

    private const val LM_STATE = "lm"
    private const val ITEM_COUNT = "count"

    /** Captures where [list] is. Call from `onSaveInstanceState`, like [MorphoViewState.save]. */
    @JvmStatic
    public fun save(list: RecyclerView): Bundle {
        val out = Bundle()
        list.layoutManager?.onSaveInstanceState()?.let { out.putParcelable(LM_STATE, it) }
        out.putInt(ITEM_COUNT, list.adapter?.itemCount ?: 0)
        return out
    }

    /**
     * Puts [list] back where [state] says it was. Returns true when the layout manager accepted the
     * state, false when there is nothing to restore or the list has no layout manager yet.
     */
    @JvmStatic
    public fun restore(
        list: RecyclerView,
        state: Bundle?,
    ): Boolean {
        val saved = state?.getParcelable<Parcelable>(LM_STATE) ?: return false
        val lm = list.layoutManager ?: return false
        lm.onRestoreInstanceState(saved)
        return true
    }

    /** Packs [state] so it can travel inside another bundle, such as an activity's saved state. */
    @JvmStatic
    public fun pack(state: Bundle): Bundle = Bundle().apply { putBundle(KEY, state) }

    /** Unpacks what [pack] wrapped. */
    @JvmStatic
    public fun unpack(wrapper: Bundle?): Bundle? = wrapper?.getBundle(KEY)
}
