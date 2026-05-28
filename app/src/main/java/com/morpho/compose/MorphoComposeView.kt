package com.morpho.compose

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.morpho.api.Morpho
import java.io.InputStream

/**
 * Morpho-Compose Bridge: Embed high-performance Morpho layouts into Compose.
 */
@Composable
fun MorphoComposeView(
    layoutSource: InputStream,
    cacheKey: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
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
            // Inflate into the container
            Morpho.inflateAsync(container, layoutSource, cacheKey)
        }
    )
}
