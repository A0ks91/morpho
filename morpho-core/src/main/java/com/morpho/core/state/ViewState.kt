package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
public interface ViewState : Serializable

public data class TextState(val text: String) : ViewState
public data class CheckState(val isChecked: Boolean) : ViewState
public data class ScrollState(val scrollX: Int, val scrollY: Int) : ViewState
public data class ProgressState(val progress: Int) : ViewState

/**
 * Interface for strategies that know how to extract and restore state for specific Views.
 */
public interface ViewStateSerializer<T : android.view.View> {
    public fun serialize(view: T): ViewState?
    public fun deserialize(view: T, state: ViewState)
}
