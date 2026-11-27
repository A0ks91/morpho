package com.morpho.compose

import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.morpho.api.Morpho
import com.morpho.core.state.StateManager
import com.morpho.integration.MorphoDelegate
import java.io.ByteArrayInputStream

/** What a Morpho layout is doing right now. Immutable, so the UI can skip work when it did not change. */
@Immutable
public sealed interface MorphoLayoutState {
    public data object Loading : MorphoLayoutState
    public data class Ready(val view: View) : MorphoLayoutState
    public data class Failed(val error: Exception) : MorphoLayoutState
}

/**
 * Loads [json] off the main thread and returns its [MorphoLayoutState].
 * The layout is rebuilt when [json] or [cacheKey] changes and cleaned up when
 * this call leaves the composition. View state (text, checked, scroll and so on, for views that
 * have an id) is saved when the call leaves the composition and restored once the layout is
 * inflated again with the same [cacheKey], so it survives navigation and configuration changes.
 */
@Composable
public fun rememberMorphoLayoutState(
    json: String,
    cacheKey: String = json.hashCode().toString()
): MorphoLayoutState {
    val context = LocalContext.current
    var state by remember(json, cacheKey) { mutableStateOf<MorphoLayoutState>(MorphoLayoutState.Loading) }
    val container = remember(json, cacheKey) { FrameLayout(context) }

    val scope = "compose:$cacheKey"
    DisposableEffect(json, cacheKey) {
        // A fresh stream per load: a stream is single-use.
        Morpho.inflateAsync(
            container = container,
            inputStream = ByteArrayInputStream(json.toByteArray()),
            cacheKey = cacheKey,
            onError = { state = MorphoLayoutState.Failed(it) },
            onComplete = {
                StateManager.restoreState(context, scope, container)
                state = MorphoLayoutState.Ready(container)
            }
        )
        onDispose {
            if (state is MorphoLayoutState.Ready) StateManager.saveState(context, scope, container)
            MorphoDelegate.cleanup(container)
        }
    }
    return state
}

/**
 * Stateless: draws whatever [state] says. Keep the state in your own screen state
 * (state hoisting) and pass it down; this composable holds nothing.
 */
@Composable
public fun MorphoLayout(
    state: MorphoLayoutState,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = {},
    failed: @Composable (Exception) -> Unit = {}
) {
    when (state) {
        MorphoLayoutState.Loading -> loading()
        is MorphoLayoutState.Failed -> failed(state.error)
        // Key on the view: AndroidView's factory runs once per position, so without
        // this a state swap would keep drawing the OLD view (full review #3).
        is MorphoLayoutState.Ready -> key(state.view) {
            AndroidView(modifier = modifier, factory = { state.view })
        }
    }
}

/**
 * [MorphoLayout] bound to a [MorphoViewModel]: `@{prop}` reads and `@={prop}` writes
 * [MorphoViewModel.setValue], and later [MorphoViewModel] changes re-render the views.
 * Inflation runs off the main thread; bindings attach when inflation completes.
 */
@Composable
public fun MorphoLayout(
    json: String,
    viewModel: com.morpho.core.vm.MorphoViewModel,
    modifier: Modifier = Modifier,
    cacheKey: String = json.hashCode().toString(),
    loading: @Composable () -> Unit = {},
    failed: @Composable (Exception) -> Unit = {}
) {
    val context = LocalContext.current
    var state by remember(json, cacheKey, viewModel) { mutableStateOf<MorphoLayoutState>(MorphoLayoutState.Loading) }
    val container = remember(json, cacheKey) { FrameLayout(context) }
    DisposableEffect(json, cacheKey, viewModel) {
        com.morpho.api.Morpho.inflateAsync(
            container = container,
            inputStream = ByteArrayInputStream(json.toByteArray()),
            cacheKey = cacheKey,
            viewModel = viewModel,
            onError = { state = MorphoLayoutState.Failed(it) },
            onComplete = {
                StateManager.restoreState(context, "compose:$cacheKey", container)
                state = MorphoLayoutState.Ready(container)
            }
        )
        onDispose {
            if (state is MorphoLayoutState.Ready) StateManager.saveState(context, "compose:$cacheKey", container)
            MorphoDelegate.cleanup(container)
        }
    }
    MorphoLayout(state, modifier, loading, failed)
}

/** Convenience: [rememberMorphoLayoutState] plus [MorphoLayout] in one call. */
@Composable
public fun MorphoLayout(
    json: String,
    modifier: Modifier = Modifier,
    cacheKey: String = json.hashCode().toString(),
    loading: @Composable () -> Unit = {},
    failed: @Composable (Exception) -> Unit = {}
) {
    MorphoLayout(rememberMorphoLayoutState(json, cacheKey), modifier, loading, failed)
}
