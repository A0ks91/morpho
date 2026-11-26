package com.morpho.integration

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.morpho.api.Morpho
import com.morpho.core.parser.ViewBlueprint
import java.io.ByteArrayInputStream
import java.io.InputStream

@Composable
public fun MorphoComposable(
    json: String,
    modifier: Modifier = Modifier,
    cacheKey: String? = null,
    onViewCreated: (View) -> Unit = {}
) {
    val context = LocalContext.current
    val inputStream = remember(json) { ByteArrayInputStream(json.toByteArray()) }
    MorphoComposableInternal(
        inputStream = inputStream,
        modifier = modifier,
        cacheKey = cacheKey,
        onViewCreated = onViewCreated
    )
}

@Composable
public fun MorphoComposable(
    inputStream: InputStream,
    modifier: Modifier = Modifier,
    cacheKey: String? = null,
    onViewCreated: (View) -> Unit = {}
) {
    MorphoComposableInternal(
        inputStream = inputStream,
        modifier = modifier,
        cacheKey = cacheKey,
        onViewCreated = onViewCreated
    )
}

@Composable
public fun MorphoComposable(
    blueprint: ViewBlueprint,
    modifier: Modifier = Modifier,
    onViewCreated: (View) -> Unit = {}
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MorphoDelegate.inflateBlueprint(ctx, blueprint).also { view ->
                onViewCreated(view)
            }
        }
    )
}

@Composable
private fun MorphoComposableInternal(
    inputStream: InputStream,
    modifier: Modifier,
    cacheKey: String?,
    onViewCreated: (View) -> Unit
) {
    val context = LocalContext.current
    val container = remember { android.widget.FrameLayout(context) }

    DisposableEffect(inputStream, cacheKey) {
        Morpho.inflateAsync(container, inputStream, cacheKey) { view ->
            container.removeAllViews()
            container.addView(view)
            onViewCreated(view)
        }
        onDispose {
            MorphoDelegate.cleanup(container)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { container }
    )
}

@Composable
public fun MorphoComposableLazy(
    json: String,
    modifier: Modifier = Modifier,
    cacheKey: String? = null,
    placeholder: @Composable (() -> Unit)? = null,
    onViewCreated: (View) -> Unit = {}
) {
    val context = LocalContext.current
    val inputStream = remember(json) { ByteArrayInputStream(json.toByteArray()) }
    // Placeholder shows only until the view is created; previously it was
    // composed unconditionally and never went away (deep review D14).
    var loaded by remember { mutableStateOf(false) }

    if (!loaded && placeholder != null) {
        placeholder()
    }

    MorphoComposableInternal(
        inputStream = inputStream,
        modifier = modifier,
        cacheKey = cacheKey,
        onViewCreated = { view ->
            loaded = true
            onViewCreated(view)
        }
    )
}
