package com.morpho.api

import android.os.Bundle
import android.os.Parcelable
import androidx.recyclerview.widget.RecyclerView

/**
 * Remembers where a Morpho list was, and, when the app opts in, what was in the rows it was showing.
 *
 * Morpho does not own list items: the app supplies the row view and fills it. So content comes back
 * only when the app hands it over. Two levels, both opt-in:
 *
 * - Position only (default): the layout manager's own state, which is the first visible row and its
 *   offset. A restored list keeps its place, but is empty until the app supplies data again.
 * - Rows too: [provideRows] registers, per screen and list, how to read the rows that are showing
 *   and how to put them back. Morpho calls the reader at save time, keeps at most [cap] rows (by
 *   default as many as the list is showing, so a long list cannot grow the state), and calls the
 *   replayer at restore so the list is populated in its first frame. The app still owns the data and
 *   replaces the copy as soon as fresh data arrives.
 */
public object MorphoListSnapshot {
    /** Bundle key the snapshot travels under when it is packed into another bundle. */
    public const val KEY: String = "com.morpho.liststate"

    private const val LM_STATE = "lm"

    /** How many lists keep their rows at once, so saved state cannot grow without bound. */
    private const val MAX_LISTS = 32

    /** A registered row provider: how to read the showing rows, and how to put them back. */
    private class Provider(
        val cap: Int,
        val snapshot: (RecyclerView) -> List<Any?>,
        val replay: (RecyclerView, List<Any?>) -> Unit,
    )

    private val providers = HashMap<String, Provider>()

    /** Rows kept per screen and list, ready for a restore. Never written to disk by this class. */
    private val savedRows =
        object : LinkedHashMap<String, List<Any?>>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Any?>>?) =
                size > MAX_LISTS
        }

    private val lock = Any()

    /**
     * Registers how to read and replay the rows of one list. [cap] is the most rows kept; the default
     * of -1 means "as many as the list is showing", which bounds the state by the screen rather than
     * by the list.
     */
    @JvmStatic
    public fun provideRows(
        screenKey: String,
        listId: String,
        cap: Int = -1,
        snapshot: (RecyclerView) -> List<Any?>,
        replay: (RecyclerView, List<Any?>) -> Unit,
    ) {
        synchronized(lock) { providers[key(screenKey, listId)] = Provider(cap, snapshot, replay) }
    }

    /** Forgets the provider for one list, or every provider when [screenKey] is null. */
    @JvmStatic
    public fun clearProviders(screenKey: String? = null) {
        synchronized(lock) {
            if (screenKey == null) {
                providers.clear()
                return
            }
            providers.keys.removeAll { it.startsWith("$screenKey|") }
        }
    }

    /** Captures where [list] is. Call from `onSaveInstanceState`, like [MorphoViewState.save]. */
    @JvmStatic
    public fun save(list: RecyclerView): Bundle {
        val out = Bundle()
        list.layoutManager?.onSaveInstanceState()?.let { out.putParcelable(LM_STATE, it) }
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

    /**
     * Reads the rows the list is showing through its provider and keeps them, capped. Returns how
     * many rows were kept, or 0 when no provider is registered for this list.
     */
    @JvmStatic
    public fun saveRows(
        screenKey: String,
        listId: String,
        list: RecyclerView,
    ): Int {
        val provider = synchronized(lock) { providers[key(screenKey, listId)] } ?: return 0
        val cap = if (provider.cap >= 0) provider.cap else list.childCount
        if (cap == 0) return 0
        val rows = try {
            provider.snapshot(list)
        } catch (e: Exception) {
            return 0
        }
        val kept = if (rows.size > cap) rows.subList(0, cap).toList() else rows
        synchronized(lock) { savedRows[key(screenKey, listId)] = kept }
        return kept.size
    }

    /**
     * Replays the rows kept for this list, so it is populated in its first frame. Returns true when
     * rows were replayed.
     */
    @JvmStatic
    public fun restoreRows(
        screenKey: String,
        listId: String,
        list: RecyclerView,
    ): Boolean {
        val rows = synchronized(lock) { savedRows[key(screenKey, listId)] } ?: return false
        val provider = synchronized(lock) { providers[key(screenKey, listId)] } ?: return false
        return try {
            provider.replay(list, rows)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** How many rows are held for this list right now. */
    @JvmStatic
    public fun savedRowCount(
        screenKey: String,
        listId: String,
    ): Int = synchronized(lock) { savedRows[key(screenKey, listId)]?.size ?: 0 }

    /** Drops the rows kept for one list, or for every list when [screenKey] is null. */
    @JvmStatic
    public fun clearRows(screenKey: String? = null) {
        synchronized(lock) {
            if (screenKey == null) {
                savedRows.clear()
                return
            }
            savedRows.keys.removeAll { it.startsWith("$screenKey|") }
        }
    }

    /** Packs [state] so it can travel inside another bundle, such as an activity's saved state. */
    @JvmStatic
    public fun pack(state: Bundle): Bundle = Bundle().apply { putBundle(KEY, state) }

    /** Unpacks what [pack] wrapped. */
    @JvmStatic
    public fun unpack(wrapper: Bundle?): Bundle? = wrapper?.getBundle(KEY)

    private fun key(
        screenKey: String,
        listId: String,
    ): String = "$screenKey|$listId"
}
