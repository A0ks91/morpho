package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.morpho.core.render.WebUrls

@Composable
internal fun RenderWebView(
    spec: NativeSpec.WebView,
    m: Modifier,
) {
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                webUrlToLoad(null, spec.url)?.let {
                    setTag(WEB_LOADED_TAG, it)
                    loadUrl(it)
                }
            }
        },
        // Compare with what this view was asked to load, not with WebView.url: after a redirect the two differ and
        // every update would load the page again.
        update = { w ->
            webUrlToLoad(w.getTag(WEB_LOADED_TAG) as? String, spec.url)?.let {
                w.setTag(WEB_LOADED_TAG, it)
                w.loadUrl(it)
            }
        },
        onRelease = { it.destroy() },
        modifier = m,
    )
}

private const val WEB_LOADED_TAG = 0x7A0B1C66

/** The url to load, or null when it is not allowed or is the one already requested. */
@com.morpho.annot.MorphoInternalApi
public fun webUrlToLoad(
    lastRequested: String?,
    wanted: String,
): String? {
    if (!WebUrls.isAllowed(wanted)) return null
    val u = wanted.trim()
    return if (u == lastRequested) null else u
}

@Composable
internal fun RenderProgress(
    spec: NativeSpec.Progress,
    m: Modifier,
) {
    if (spec.indeterminate) {
        androidx.compose.material3.CircularProgressIndicator(modifier = m)
    } else {
        androidx.compose.material3.LinearProgressIndicator(progress = { spec.fraction }, modifier = m)
    }
}

@Composable
internal fun RenderAppBar(
    spec: NativeSpec.AppBar,
    m: Modifier,
    onAction: (String) -> Unit,
) {
    androidx.compose.material3.Surface(m, tonalElevation = if (spec.bottom) 3.dp else 0.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (spec.title.isNotEmpty()) Text(spec.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
                spec.subtitle?.let { Text(it, style = androidx.compose.material3.MaterialTheme.typography.bodySmall) }
            }
            spec.items.forEach { item ->
                androidx.compose.material3.TextButton(onClick = { spec.action?.let { a -> onAction("$a:$item") } }) { Text(item) }
            }
        }
    }
}

@Composable
internal fun RenderText(
    spec: NativeSpec.Text,
    m: Modifier,
) {
    Text(
        text = if (spec.allCaps) spec.text.uppercase() else spec.text,
        modifier = m,
        letterSpacing = if (spec.letterSpacing != 0f) spec.letterSpacing.em else androidx.compose.ui.unit.TextUnit.Unspecified,
        overflow = if (spec.ellipsize) androidx.compose.ui.text.style.TextOverflow.Ellipsis else androidx.compose.ui.text.style.TextOverflow.Clip,
        color = spec.colorArgb?.let { Color(it) } ?: Color.Unspecified,
        fontSize = spec.sizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        fontWeight = if (spec.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
        fontStyle = if (spec.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
        maxLines = if (spec.maxLines > 0) spec.maxLines else Int.MAX_VALUE,
        minLines = if (spec.minLines > 0) minOf(spec.minLines, if (spec.maxLines > 0) spec.maxLines else spec.minLines) else 1,
        textAlign = textAlignFor(spec.gravity),
    )
}

@Composable
internal fun RenderSpacer(
    spec: NativeSpec.Spacer,
    modifier: Modifier,
) {
    androidx.compose.foundation.layout.Spacer(
        modifier.size(spec.widthDp.dp, spec.heightDp.dp),
    )
}

@Composable
internal fun RenderImage(
    spec: NativeSpec.Image,
    m: Modifier,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // getIdentifier is a Resources lookup; do it once per spec, not per recomposition.
    val resId =
        remember(spec.drawableName) {
            spec.drawableName.toDrawableRef().let { ref ->
                com.morpho.core.render.MorphoResources
                    .idOf(ctx, ref, "drawable")
                    .takeIf { it != 0 } ?: com.morpho.core.render.MorphoResources.idOf(ctx, ref, "mipmap")
            }
        }
    if (resId != 0) {
        androidx.compose.foundation.Image(
            painter =
                androidx.compose.ui.res
                    .painterResource(resId),
            contentDescription = spec.contentDescription,
            colorFilter =
                remember(spec.tintArgb, spec.tintRef, spec.tintMode) {
                    (spec.tintArgb ?: spec.tintRef?.let { ColorRefs.resolve(ctx, it) })?.let {
                        androidx.compose.ui.graphics.ColorFilter.tint(Color(it), ColorRefs.blendMode(spec.tintMode) ?: androidx.compose.ui.graphics.BlendMode.SrcIn)
                    }
                },
            modifier = if (spec.widthDp > 0f || spec.heightDp > 0f) m.size(spec.widthDp.dp, spec.heightDp.dp) else m,
        )
    }
}

/** The mapper strips `@drawable/` from app references; a package-qualified or `@mipmap/` value keeps its prefix. */
private fun String.toDrawableRef(): String = if (startsWith("@")) this else "@drawable/$this"
