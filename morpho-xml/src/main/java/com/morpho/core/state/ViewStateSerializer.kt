package com.morpho.core.state

/**
 * Interface for strategies that know how to extract and restore state for specific Views.
 */
public interface ViewStateSerializer<T : android.view.View> {
    public fun serialize(view: T): ViewState?

    public fun deserialize(
        view: T,
        state: ViewState,
    )
}
