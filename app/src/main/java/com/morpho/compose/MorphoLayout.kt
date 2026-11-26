package com.morpho.compose

import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.morpho.api.Morpho
import com.morpho.integration.MorphoDelegate
import java.io.ByteArrayInputStream

/** What a Morpho layout is doing right now. Immutable, so the UI can skip work when it did not change. */
@Immutable
sealed interface MorphoLayoutState {
    data object Loading : MorphoLayoutState
    data class Ready(val view: View) : MorphoLayoutState
    data class Failed(val error: Exception) : MorphoLayoutState
}

/**
 * Loads [json] off the main thread and returns its [MorphoLayoutState].
 * The layout is rebuilt when [json] or [cacheKey] changes and cleaned up when
 * this call leaves the composition.
 */
@Composable
fun rememberMorphoLayoutState(
    json: String,
    cacheKey: String = json.hashCode().toString()
): MorphoLayoutState {
    val context = LocalContext.current
    var state by remember(json, cacheKey) { mutableStateOf<MorphoLayoutState>(MorphoLayoutState.Loading) }
    val container = remember(json, cacheKey) { FrameLayout(context) }

    DisposableEffect(json, cacheKey) {
        // A fresh stream per load: a stream is single-use.
        Morpho.inflateAsync(
            container = container,
            inputStream = ByteArrayInputStream(json.toByteArray()),
            cacheKey = cacheKey,
            onError = { state = MorphoLayoutState.Failed(it) },
            onComplete = { state = MorphoLayoutState.Ready(container) }
        )
        onDispose { MorphoDelegate.cleanup(container) }
    }
    return state
}

/**
 * Stateless: draws whatever [state] says. Keep the state in your own screen state
 * (state hoisting) and pass it down; this composable holds nothing.
 */
@Composable
fun MorphoLayout(
    state: MorphoLayoutState,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = {},
    failed: @Composable (Exception) -> Unit = {}
) {
    when (state) {
        MorphoLayoutState.Loading -> loading()
        is MorphoLayoutState.Failed -> failed(state.error)
        is MorphoLayoutState.Ready -> AndroidView(modifier = modifier, factory = { state.view })
    }
}

/** Convenience: [rememberMorphoLayoutState] plus [MorphoLayout] in one call. */
@Composable
fun MorphoLayout(
    json: String,
    modifier: Modifier = Modifier,
    cacheKey: String = json.hashCode().toString(),
    loading: @Composable () -> Unit = {},
    failed: @Composable (Exception) -> Unit = {}
) {
    MorphoLayout(rememberMorphoLayoutState(json, cacheKey), modifier, loading, failed)
}
