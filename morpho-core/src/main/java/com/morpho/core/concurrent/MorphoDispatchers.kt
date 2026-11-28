package com.morpho.core.concurrent

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Single place that names the threads Morpho uses, so work can be moved off
 * the main thread in one spot and tests can swap in a test dispatcher.
 */
public interface MorphoDispatchers {
    public val main: CoroutineDispatcher
    public val default: CoroutineDispatcher
    public val io: CoroutineDispatcher
}

@com.morpho.annot.MorphoInternalApi public object DefaultMorphoDispatchers : MorphoDispatchers {
    override val main: CoroutineDispatcher get() = Dispatchers.Main
    override val default: CoroutineDispatcher get() = Dispatchers.Default
    override val io: CoroutineDispatcher get() = Dispatchers.IO
}
