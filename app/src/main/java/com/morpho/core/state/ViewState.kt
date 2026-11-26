package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
internal interface ViewState : Serializable

internal data class TextState(val text: String) : ViewState
internal data class CheckState(val isChecked: Boolean) : ViewState
internal data class ScrollState(val scrollX: Int, val scrollY: Int) : ViewState
internal data class ProgressState(val progress: Int) : ViewState

/**
 * Interface for strategies that know how to extract and restore state for specific Views.
 */
internal interface ViewStateSerializer<T : android.view.View> {
    fun serialize(view: T): ViewState?
    fun deserialize(view: T, state: ViewState)
}
