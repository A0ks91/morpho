package com.morpho.core.lifecycle

/**
 * Defines the persistence strategy for an inflated view.
 */
public enum class PersistenceMode {
    /**
     * View remains available and active across activity lifecycle events 
     * and application restarts.
     */
    PERSISTENT,

    /**
     * View is automatically discarded upon activity exit or application termination.
     */
    TRANSIENT
}
