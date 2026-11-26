package com.morpho.compose

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.morpho.api.Morpho
import java.io.InputStream

/**
 * Morpho-Compose Bridge: Embed high-performance Morpho layouts into Compose.
 *
 * Inflates once per [cacheKey]; an [InputStream] is single-use, so a new
 * [cacheKey] must come with a fresh [layoutSource].
 */
@Composable
public fun MorphoComposeView(
    layoutSource: InputStream,
    cacheKey: String,
    modifier: Modifier = Modifier
) {
    // Inflated keys this composition has already loaded; update{} runs on
    // every recomposition and must not re-inflate (deep review D12).
    var inflatedKey by remember { mutableStateOf<String?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            FrameLayout(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            if (inflatedKey != cacheKey) {
                inflatedKey = cacheKey
                Morpho.inflateAsync(container, layoutSource, cacheKey)
            }
        }
    )
}
