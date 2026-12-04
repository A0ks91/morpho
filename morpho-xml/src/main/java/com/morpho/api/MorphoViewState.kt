package com.morpho.api

import android.os.Bundle
import android.os.Parcelable
import android.util.SparseArray
import android.view.ViewGroup

/**
 * Saves and restores the state of the views Morpho built, so a recreation (rotation, theme or
 * density change) keeps scroll positions, typed text and checked states.
 *
 * The tree itself is rebuilt from the compiled plan, which is cheap and correct: views hold their
 * context, so an old hierarchy cannot be moved into a new activity. What the plan cannot carry is
 * live state, so that is what this saves, keyed by the view ids the layout already declares.
 *
 * Only views with an id take part: View.saveHierarchyState skips the rest, exactly as it does for
 * any other hierarchy.
 */
public object MorphoViewState {
    /** Bundle key used by [save]; the whole state travels as one bundle. */
    public const val KEY: String = "com.morpho.viewstate"

    /**
     * Captures the hierarchy state of [container]. Call from onSaveInstanceState, before the
     * activity is destroyed.
     */
    @JvmStatic
    public fun save(container: ViewGroup): Bundle {
        val state = SparseArray<Parcelable>()
        container.saveHierarchyState(state)
        return Bundle().apply { putSparseParcelableArray(KEY, state) }
    }

    /**
     * Applies state captured by [save] to [container]. Call after the tree is built and attached,
     * so the views exist and carry their ids. A null or empty state does nothing.
     */
    @JvmStatic
    public fun restore(
        container: ViewGroup,
        state: Bundle?,
    ) {
        val saved = state?.getSparseParcelableArray<Parcelable>(KEY) ?: return
        if (saved.size() == 0) return
        container.restoreHierarchyState(saved)
    }
}
