package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
@com.morpho.annot.MorphoInternalApi public interface ViewState : Serializable

@com.morpho.annot.MorphoInternalApi public data class TextState(val text: String) : ViewState
@com.morpho.annot.MorphoInternalApi public data class CheckState(val isChecked: Boolean) : ViewState
@com.morpho.annot.MorphoInternalApi public data class ScrollState(val scrollX: Int, val scrollY: Int) : ViewState
@com.morpho.annot.MorphoInternalApi public data class ProgressState(val progress: Int) : ViewState

/**
 * Interface for strategies that know how to extract and restore state for specific Views.
 */
@com.morpho.annot.MorphoInternalApi public interface ViewStateSerializer<T : android.view.View> {
    public fun serialize(view: T): ViewState?
    public fun deserialize(view: T, state: ViewState)
}
