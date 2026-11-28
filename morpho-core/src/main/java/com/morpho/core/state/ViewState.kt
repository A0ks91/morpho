package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
public interface ViewState : Serializable

public data class TextState(
    val text: String,
) : ViewState

public data class CheckState(
    val isChecked: Boolean,
) : ViewState

public data class ScrollState(
    val scrollX: Int,
    val scrollY: Int,
) : ViewState

public data class ProgressState(
    val progress: Int,
) : ViewState
