package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
interface ViewState : Serializable

data class TextState(val text: String) : ViewState
data class CheckState(val isChecked: Boolean) : ViewState
data class ScrollState(val scrollX: Int, val scrollY: Int) : ViewState
data class ProgressState(val progress: Int) : ViewState

/**
 * Interface for strategies that know how to extract and restore state for specific Views.
 */
interface ViewStateSerializer<T : android.view.View> {
    fun serialize(view: T): ViewState?
    fun deserialize(view: T, state: ViewState)
}
