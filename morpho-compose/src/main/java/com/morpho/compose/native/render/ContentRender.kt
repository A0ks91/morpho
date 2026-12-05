package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.morpho.core.render.WebUrls

@Composable
internal fun RenderWebView(
    spec: NativeSpec.WebView,
    modifier: Modifier = Modifier,
) {
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { ctx ->
            android.webkit.WebView(ctx).apply {
                applyMorphoWebSettings(spec)
                webContentToLoad(null, spec)?.let {
                    setTag(WEB_LOADED_TAG, it)
                    loadMorphoWebContent(it)
                }
            }
        },
        // Compare with what this view was asked to load, not with WebView.url: after a redirect the two differ and
        // every update would load the page again.
        update = { w ->
            w.applyMorphoWebSettings(spec)
            webContentToLoad(w.getTag(WEB_LOADED_TAG) as? String, spec)?.let {
                w.setTag(WEB_LOADED_TAG, it)
                w.loadMorphoWebContent(it)
            }
        },
        onRelease = { it.destroy() },
        modifier = modifier,
    )
}

private const val WEB_LOADED_TAG = 0x7A0B1C66

/** Prefix for a markup payload, so a loaded page can never match a url that was requested before it. */
private const val WEB_HTML_PREFIX = "html:"

/**
 * What to load next, or null when the view already has it: the `html` markup when the layout carries one (it wins over
 * the url, like the view side's `loadDataWithBaseURL`), otherwise the allowed url.
 */
@com.morpho.annot.MorphoInternalApi
public fun webContentToLoad(
    lastRequested: String?,
    spec: NativeSpec.WebView,
): String? =
    if (spec.html.isNotEmpty()) {
        (WEB_HTML_PREFIX + webBaseUrl(spec) + "\n" + spec.html).takeIf { it != lastRequested }
    } else {
        webUrlToLoad(lastRequested, spec.url)
    }

/**
 * The base url the markup loads against: the `baseUrl` attribute, else the `url` when the layout carries both, so
 * relative links and images inside the markup resolve. Empty means no base, like `loadDataWithBaseURL(null, ...)`, and a
 * base that is not an allowed url is ignored rather than handed to the web view.
 *
 * The base is also the url the document is loaded as, so the markup takes that origin: with `javaScriptEnabled` on, its
 * scripts run as the base's origin and can read what that origin serves. That is why only app-authored layouts should set
 * it, and why JavaScript stays off unless the layout asks for it (the view's settings default it to false).
 */
private fun webBaseUrl(spec: NativeSpec.WebView): String {
    val wanted = spec.baseUrl.trim().ifEmpty { spec.url.trim() }
    return if (wanted.isEmpty() || !WebUrls.isAllowed(wanted)) "" else wanted
}

/** `html` goes through `loadDataWithBaseURL` (UTF-8, against its base url), a url through `loadUrl`. */
private fun android.webkit.WebView.loadMorphoWebContent(key: String) {
    if (key.startsWith(WEB_HTML_PREFIX)) {
        // The key is "html:<base url>\n<markup>": the base is part of what was loaded, so a new base reloads the page.
        val payload = key.removePrefix(WEB_HTML_PREFIX)
        val split = payload.indexOf('\n')
        val base = payload.substring(0, split)
        loadDataWithBaseURL(base.ifEmpty { null }, payload.substring(split + 1), "text/html", "UTF-8", null)
    } else {
        loadUrl(key)
    }
}

/** The layout's WebView settings attrs, applied on create and on every spec update so a refresh restates them. */
private fun android.webkit.WebView.applyMorphoWebSettings(spec: NativeSpec.WebView) {
    settings.javaScriptEnabled = spec.javaScriptEnabled
    settings.domStorageEnabled = spec.domStorageEnabled
    settings.setSupportZoom(spec.supportZoom)
    if (spec.userAgent.isNotEmpty()) settings.userAgentString = spec.userAgent
}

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

/** The vendor grow behaviours: show grows the bar, hide shrinks it. Shared sets, so a recomposition allocates nothing. */
private val SHOW_GROW = setOf("outward", "inward")
private val HIDE_GROW = setOf("outward", "inward", "escape")

@Composable
internal fun RenderProgress(
    spec: NativeSpec.Progress,
    modifier: Modifier = Modifier,
) {
    val showAnim = spec.showAnimationBehavior in SHOW_GROW
    val hideAnim = spec.hideAnimationBehavior in HIDE_GROW
    if (spec.showDelayMs <= 0 && spec.minHideDelayMs <= 0 && !showAnim && !hideAnim) {
        RenderProgressBody(spec, modifier)
        return
    }
    // Material keeps showDelay and minHideDelay private, so the timing is done here: the bar appears showDelay ms after it
    // is first shown (a gone update before that means it never appears) and a gone update waits until it has been up minHideDelay ms.
    var visible by remember { mutableStateOf(spec.showDelayMs <= 0 && !spec.gone) }
    // Vendor show/hide: the grow fraction runs 0->1 on show and 1->0 on hide over 500ms, fast-out-slow-in
    // (DrawableWithAnimatedVisibilityChange.GROW_DURATION), and the drawing scales by it.
    val grow = remember { androidx.compose.animation.core.Animatable(if (showAnim && !spec.gone) 0f else 1f) }
    var held by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(spec.gone) {
        if (!spec.gone && !started) {
            started = true
            try {
                if (!visible) {
                    kotlinx.coroutines.delay(spec.showDelayMs.toLong())
                    visible = true
                }
                held = true
                kotlinx.coroutines.delay(spec.minHideDelayMs.toLong())
                held = false
            } finally {
                if (!visible) started = false
            }
        }
    }
    val shown = visible && (!spec.gone || held)
    val target = if (shown) 1f else 0f
    androidx.compose.runtime.LaunchedEffect(target) {
        if ((target == 1f && showAnim) || (target == 0f && hideAnim)) {
            grow.animateTo(target, androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        } else {
            grow.snapTo(target)
        }
    }
    val growValue = grow.value
    when {
        shown -> RenderProgressBody(spec, modifier.progressGrow(spec, growValue), growValue)
        !spec.gone -> {
            // Waiting for showDelay: keep the indicator's space so nothing jumps when it appears.
            androidx.compose.foundation.layout.Box(modifier.alpha(0f)) { RenderProgressBody(spec, Modifier) }
        }
        hideAnim && growValue > 0f -> RenderProgressBody(spec, modifier.progressGrow(spec, growValue), growValue)
    }
}

/** Scales the indicator by the vendor grow fraction: linear bars grow in thickness (anchored to the edge the vendor
 * formula anchors to: bottom for show outward and hide inward, top for show inward and hide outward, and hide escape
 * shrinks the length from the end edge); the circular indicator grows about its center (Compose exposes no track
 * thickness, so the outer edge is not held fixed the way the vendor ring holds it). */
private fun Modifier.progressGrow(
    spec: NativeSpec.Progress,
    grow: Float,
): Modifier {
    if (grow >= 1f) return this
    return this.graphicsLayer {
        scaleX = 1f
        scaleY = 1f
        if (spec.indeterminate) {
            // The ring is drawn by RenderProgressBody with a grown stroke so the vendor edge stays fixed.
        } else if (spec.gone && spec.hideAnimationBehavior == "escape") {
            scaleX = grow
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
        } else {
            scaleY = grow
            val anchorTop = (!spec.gone && spec.showAnimationBehavior == "inward") || (spec.gone && spec.hideAnimationBehavior == "outward")
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (anchorTop) 0f else 1f)
        }
    }
}

@Composable
private fun RenderProgressBody(
    spec: NativeSpec.Progress,
    modifierIn: Modifier = Modifier,
    ringGrow: Float = 1f,
) {
    val modifier = (if (spec.reverse) modifierIn.graphicsLayer { scaleX = -1f } else modifierIn).testTag("progress-indicator")
    val t = rememberTints(spec.tints)
    val main = t["indicator"] ?: androidx.compose.material3.MaterialTheme.colorScheme.primary
    if (spec.indeterminate) {
        // indicatorInset (vendor CircularDrawingDelegate): the view is indicatorSize + 2 x inset wide, the ring sits inside it.
        val ring = if (spec.indicatorSizeDp > 0f) Modifier.size(spec.indicatorSizeDp.dp) else Modifier
        val withInset = if (spec.indicatorInsetDp >= 0f) modifier.padding(spec.indicatorInsetDp.dp) else modifier
        val trackColor = t["track"] ?: androidx.compose.ui.graphics.Color.Transparent
        if (ringGrow >= 1f) {
            androidx.compose.material3.CircularProgressIndicator(modifier = withInset.then(ring), color = main, trackColor = trackColor)
        } else {
            // Vendor CircularDrawingDelegate: the thickness scales with the grow fraction and the ring radius is shifted by
            // (1 - grow) x thickness / 2, so show outward / hide inward hold the INNER edge fixed and show inward / hide
            // outward hold the OUTER edge fixed. Compose's ring is 4dp thick (the vendor default trackThickness) and
            // outer-sized to its box, so the same effect is a ring of stroke 4dp x grow inside the original box.
            val thick = 4f
            val full = if (spec.indicatorSizeDp > 0f) spec.indicatorSizeDp else 40f
            val holdOuter = (!spec.gone && spec.showAnimationBehavior == "inward") || (spec.gone && spec.hideAnimationBehavior == "outward")
            val g = ringGrow.coerceAtLeast(0.001f)
            val outerRadius = if (holdOuter) full / 2f else (full / 2f - thick) + thick * g
            androidx.compose.foundation.layout.Box(withInset.then(ring), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size((outerRadius * 2f).dp),
                    color = main,
                    strokeWidth = (thick * g).dp,
                    trackColor = trackColor,
                )
            }
        }
    } else if (spec.trackInnerCornerRadiusDp >= 0f && spec.secondaryFraction < 0f) {
        // trackInnerCornerRadius: Compose's indicator exposes no junction corner, so the bar is drawn by hand -
        // outer ends fully rounded, the corners where the active bar meets the track take this radius, and the
        // gap between the parts matches what Compose's own indicator leaves.
        val track = t["track"] ?: androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
        val f = spec.fraction.coerceIn(0f, 1f)
        androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(4.dp)) {
            val hPx = size.height
            val wPx = size.width
            val outer = hPx / 2f
            val inner = spec.trackInnerCornerRadiusDp.dp.toPx().coerceIn(0f, outer)
            val gap = if (f > 0f && f < 1f) 4.dp.toPx() else 0f
            val activeEnd = f * wPx - gap / 2f
            val trackStart = f * wPx + gap / 2f
            if (activeEnd > 0f) {
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                androidx.compose.ui.geometry.Rect(0f, 0f, activeEnd, hPx),
                                topLeft = androidx.compose.ui.geometry.CornerRadius(outer),
                                bottomLeft = androidx.compose.ui.geometry.CornerRadius(outer),
                                topRight = androidx.compose.ui.geometry.CornerRadius(if (f >= 1f) outer else inner),
                                bottomRight = androidx.compose.ui.geometry.CornerRadius(if (f >= 1f) outer else inner),
                            )
                        )
                    },
                    main,
                )
            }
            if (trackStart < wPx) {
                drawPath(
                    androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                androidx.compose.ui.geometry.Rect(trackStart, 0f, wPx, hPx),
                                topLeft = androidx.compose.ui.geometry.CornerRadius(if (f <= 0f) outer else inner),
                                bottomLeft = androidx.compose.ui.geometry.CornerRadius(if (f <= 0f) outer else inner),
                                topRight = androidx.compose.ui.geometry.CornerRadius(outer),
                                bottomRight = androidx.compose.ui.geometry.CornerRadius(outer),
                            )
                        )
                    },
                    track,
                )
            }
        }
    } else if (spec.secondaryFraction >= 0f) {
        // Material's secondaryProgress: a second bar under the main one. Compose has one bar, so two are stacked.
        val track = t["track"] ?: androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
        androidx.compose.foundation.layout.Box(modifier) {
            androidx.compose.material3.LinearProgressIndicator(
                progress = { spec.secondaryFraction },
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                color = t["secondary"] ?: main.copy(alpha = 0.5f),
                trackColor = track,
            )
            androidx.compose.material3.LinearProgressIndicator(
                progress = { spec.fraction },
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                color = main,
                trackColor = androidx.compose.ui.graphics.Color.Transparent,
            )
        }
    } else {
        androidx.compose.material3.LinearProgressIndicator(
            progress = { spec.fraction },
            modifier = modifier,
            color = main,
            trackColor = t["track"] ?: androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

@Composable
internal fun RenderAppBar(
    spec: NativeSpec.AppBar,
    modifier: Modifier = Modifier,
    onAction: (String) -> Unit,
) {
    val t = rememberTints(spec.tints)
    val inset = spec.contentInsetDp
    val tm = spec.titleMarginDp
    fun v(x: Float, d: Float) = (if (x >= 0f) x else d).dp
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val notch = spec.bottom && spec.fabAlignment.isNotEmpty() && spec.fabAnchorMode != "embed"
    val barShape: androidx.compose.ui.graphics.Shape =
        if (!notch) {
            androidx.compose.ui.graphics.RectangleShape
        } else {
            val d = androidx.compose.ui.platform.LocalDensity.current
            // Material: the cradle is the 56dp FAB's circle plus fabCradleMargin (5dp), centred on the top edge unless fabCradleVerticalOffset moves it.
            val radius = with(d) { (28f + (if (spec.fabCradleMarginDp >= 0f) spec.fabCradleMarginDp else 5f)).dp.toPx() }
            val endMargin = with(d) { (if (spec.fabEndMarginDp >= 0f) spec.fabEndMarginDp else 16f).dp.toPx() }
            val offset = with(d) { spec.fabCradleVerticalOffsetDp.dp.toPx() }
            val corner = with(d) { (if (spec.fabCradleCornerDp >= 0f) spec.fabCradleCornerDp else 0f).dp.toPx() }
            // fabAnimationMode: "slide" eases the cradle to a new alignment, "scale" shrinks it away and back.
            // The state object is kept, not its value: the shape reads it while it builds the outline, so a slide frame
            // redraws the bar instead of recomposing it.
            val slideState = androidx.compose.animation.core.animateFloatAsState(if (spec.fabAlignment == "end") 1f else 0f, label = "fabSlide")
            val scale = remember { androidx.compose.animation.core.Animatable(1f) }
            androidx.compose.runtime.LaunchedEffect(spec.fabAlignment) {
                if (spec.fabAnimationMode == "scale") {
                    scale.snapTo(0f)
                    scale.animateTo(1f, androidx.compose.animation.core.tween(150))
                }
            }
            // One shape per bar: a new instance on every recomposition made the Surface remeasure the bar.
            remember(spec, d, rtl) {
                androidx.compose.foundation.shape.GenericShape { size, _ ->
                    val slide = slideState.value
                val cxEnd = if (rtl) endMargin + with(d) { 28.dp.toPx() } else size.width - endMargin - with(d) { 28.dp.toPx() }
                    val cxStill = if (spec.fabAlignment == "end") cxEnd else size.width / 2f
                    val cx = if (spec.fabAnimationMode == "slide") size.width / 2f + (cxEnd - size.width / 2f) * slide else cxStill
                val r = if (spec.fabAnimationMode == "scale") radius * scale.value else radius
                val rect = androidx.compose.ui.graphics.Path().apply { addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height)) }
                val hole =
                    if (corner <= 0f || r <= 0f) {
                        androidx.compose.ui.graphics.Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx - r, offset - r, cx + r, offset + r)) }
                    } else {
                        // Rounded shoulders: a fillet circle of the corner radius, tangent to the top edge and the cradle circle.
                        val c = corner.coerceAtMost(r)
                        val half = kotlin.math.sqrt((r + c) * (r + c) - (c - offset) * (c - offset))
                        val fxL = cx - half
                        val fxR = cx + half
                        val aL = Math.toDegrees(kotlin.math.atan2((c - offset).toDouble(), (fxL - cx).toDouble())).toFloat()
                        val aR = Math.toDegrees(kotlin.math.atan2((c - offset).toDouble(), (fxR - cx).toDouble())).toFloat()
                        androidx.compose.ui.graphics.Path().apply {
                            moveTo(fxL, 0f)
                            arcTo(androidx.compose.ui.geometry.Rect(fxL - c, 0f, fxL + c, 2f * c), 270f, 90f - aR, false)
                            arcTo(androidx.compose.ui.geometry.Rect(cx - r, offset - r, cx + r, offset + r), aL, aR - aL, false)
                            arcTo(androidx.compose.ui.geometry.Rect(fxR - c, 0f, fxR + c, 2f * c), 180f + aR, 90f - aR, false)
                            close()
                        }
                    }
                    addPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, rect, hole))
                }
            }
        }
    val hide = if (spec.hideOnScroll) LocalHideOnScroll.current else null
    val hideTarget = if (hide?.hidden == true) 1f else 0f
    val hideFraction by androidx.compose.animation.core.animateFloatAsState(hideTarget, label = "hideOnScroll")
    val barModifier =
        if (hide != null) {
            modifier.graphicsLayer { translationY = hideFraction * size.height }
        } else {
            modifier
        }
    // liftOnScroll (AppBarLayout): while the scrolling child is off its top the bar takes liftOnScrollColor (M3 default
    // colorSurfaceContainer), faded over app_bar_elevation_anim_duration (150ms).
    val lifted = spec.liftOnScroll && (LocalHideOnScroll.current?.scrolledPx ?: 0f) > 0f
    val restColor = androidx.compose.material3.MaterialTheme.colorScheme.surface
    val liftColor = t["lift"] ?: androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainer
    val barColor by androidx.compose.animation.animateColorAsState(if (lifted) liftColor else restColor, androidx.compose.animation.core.tween(150), label = "liftOnScroll")
    androidx.compose.material3.Surface(barModifier, shape = barShape, color = barColor, tonalElevation = if (spec.bottom) 3.dp else 0.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = v(inset.start, 16f), end = v(inset.end, 16f), top = 12.dp, bottom = 12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            var expanded by remember(spec) { mutableStateOf<String?>(null) }
            val navTint = spec.navigationTint.takeIf { it.isNotEmpty() }
            @Composable
            fun startButton(icon: String, description: String, onClick: (() -> Unit)?) {
                val tag = if (expanded != null) "appbar-collapse" else "appbar-navigation"
                val m = Modifier.testTag(tag).semantics { if (description.isNotEmpty()) contentDescription = description }
                androidx.compose.material3.IconButton(onClick = { onClick?.invoke() }, modifier = m) {
                    if (icon.isNotEmpty()) {
                        RenderImage(NativeSpec.Image(drawableName = icon, widthDp = 24f, heightDp = 24f, tintArgb = NativeMapper.color(navTint), tintRef = NativeMapper.ref(navTint)), Modifier)
                    } else {
                        Text("\u2190")
                    }
                }
            }
            val open = expanded
            if (open != null) {
                startButton(spec.collapseIcon, spec.collapseContentDescription) {
                    spec.action?.let { a -> onAction("$a:$open:collapse") }
                    expanded = null
                }
                var query by remember(open) { mutableStateOf("") }
                androidx.compose.material3.OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        spec.action?.let { a -> onAction("$a:$open:query:$it") }
                    },
                    modifier = Modifier.weight(1f).testTag("appbar-actionview"),
                    singleLine = true,
                    placeholder = { Text(open) },
                )
                return@Row
            }
            if (spec.navigationIcon.isNotEmpty()) startButton(spec.navigationIcon, spec.navigationContentDescription, null)
            if (spec.logo.isNotEmpty()) {
                // The logo sits between the navigation icon and the title, like a Toolbar; maxImageSize caps it.
                val logoMod =
                    if (spec.maxImageSizeDp > 0f) {
                        Modifier.sizeIn(maxWidth = spec.maxImageSizeDp.dp, maxHeight = spec.maxImageSizeDp.dp).testTag("appbar-logo")
                    } else {
                        Modifier.testTag("appbar-logo")
                    }
                RenderImage(
                    NativeSpec.Image(
                        drawableName = spec.logo,
                        contentDescription = spec.logoDescription.takeIf { it.isNotEmpty() },
                        scaleType = spec.logoScaleType,
                    ),
                    logoMod,
                )
            }
            // Vendor BottomAppBar.getActionMenuViewTranslationX: the menu moves to the start (right after the navigation icon)
            // when menuAlignmentMode is start, or when the FAB is end-aligned; otherwise it stays at the end.
            val menuAtStart = spec.bottom && (spec.menuAlignment == "start" || spec.fabAlignment == "end")
            @Composable
            fun menuItems() {
                // overflowButtonIcon: appcompat's ActionBarPolicy.getMaxActionButtons (2, 3 at 360dp, 4 at 500dp, 5 above 600dp);
                // with more items than that the overflow button takes one slot and the rest go into its popup.
                val cfg = androidx.compose.ui.platform.LocalConfiguration.current
                val w = cfg.screenWidthDp
                val h = cfg.screenHeightDp
                val maxAction =
                    if (cfg.smallestScreenWidthDp > 600 || w > 600 || (w > 960 && h > 720) || (w > 720 && h > 960)) 5
                    else if (w >= 500 || (w > 640 && h > 480) || (w > 480 && h > 640)) 4
                    else if (w >= 360) 3 else 2
                val overflow = if (spec.overflowIcon.isNotEmpty() && spec.items.size > maxAction) spec.items.drop(maxAction - 1) else emptyList()
                spec.items.take(spec.items.size - overflow.size).forEach { item ->
                    androidx.compose.material3.TextButton(
                        onClick = {
                            if (item in spec.actionViewItems) {
                                expanded = item
                                spec.action?.let { a -> onAction("$a:$item:expand") }
                            } else {
                                spec.action?.let { a -> onAction("$a:$item") }
                            }
                        },
                        modifier = Modifier.testTag("appbar-item-$item"),
                    ) { Text(item) }
                }
                if (overflow.isNotEmpty()) {
                    var open by remember { mutableStateOf(false) }
                    androidx.compose.foundation.layout.Box {
                        androidx.compose.material3.IconButton(onClick = { open = true }, modifier = Modifier.testTag("appbar-overflow")) {
                            RenderImage(NativeSpec.Image(drawableName = spec.overflowIcon, contentDescription = "More options"), Modifier)
                        }
                        androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                            overflow.forEach { item ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = { open = false; spec.action?.let { a -> onAction("$a:$item") } },
                                    modifier = Modifier.testTag("appbar-overflow-item-$item"),
                                )
                            }
                        }
                    }
                }
            }
            if (menuAtStart) menuItems()
            Column(
                Modifier.weight(1f).padding(start = v(tm.start, 0f), end = v(tm.end, 0f), top = v(tm.top, 0f), bottom = v(tm.bottom, 0f)),
                horizontalAlignment = if (spec.titleCentered) androidx.compose.ui.Alignment.CenterHorizontally else androidx.compose.ui.Alignment.Start,
            ) {
                val unset = androidx.compose.ui.graphics.Color.Unspecified
                if (spec.title.isNotEmpty()) {
                    AppearText(spec.title, spec.appearances["title"], Modifier.testTag("appbar-title"), color = t["title"] ?: unset, base = androidx.compose.material3.MaterialTheme.typography.titleLarge, maxLines = if (spec.titleMaxLines > 0) spec.titleMaxLines else Int.MAX_VALUE)
                }
                spec.subtitle?.let {
                    AppearText(
                        it,
                        spec.appearances["subtitle"],
                        if (spec.subtitleCentered && !spec.titleCentered) Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally) else Modifier,
                        t["subtitle"] ?: unset,
                        base = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (!menuAtStart) menuItems()
        }
    }
}

@Composable
internal fun RenderText(
    specIn: NativeSpec.Text,
    modifier: Modifier = Modifier,
) {
    val spec = withAppearance(specIn)
    if (spec.drawableStart.isEmpty() && spec.drawableEnd.isEmpty() && spec.drawableTop.isEmpty() && spec.drawableBottom.isEmpty()) {
        TextCore(spec, modifier)
        return
    }
    val gap = spec.drawablePaddingDp.dp
    val center = androidx.compose.ui.Alignment.CenterVertically
    val horizontal = androidx.compose.ui.Alignment.CenterHorizontally
    @Composable
    fun icon(name: String) {
        if (name.isNotEmpty()) RenderImage(NativeSpec.Image(drawableName = name, tintArgb = spec.drawableTintArgb, tintRef = spec.drawableTintRef, tintMode = spec.drawableTintMode), Modifier)
    }
    @Composable
    fun gapSpacer(name: String, vertical: Boolean) {
        if (name.isNotEmpty() && spec.drawablePaddingDp > 0f) {
            androidx.compose.foundation.layout.Spacer(if (vertical) Modifier.height(gap) else Modifier.width(gap))
        }
    }
    androidx.compose.foundation.layout.Column(modifier, horizontalAlignment = horizontal) {
        icon(spec.drawableTop)
        gapSpacer(spec.drawableTop, true)
        androidx.compose.foundation.layout.Row(verticalAlignment = center) {
            icon(spec.drawableStart)
            gapSpacer(spec.drawableStart, false)
            TextCore(spec, Modifier)
            gapSpacer(spec.drawableEnd, false)
            icon(spec.drawableEnd)
        }
        gapSpacer(spec.drawableBottom, true)
        icon(spec.drawableBottom)
    }
}

@Composable
private fun TextCore(
    spec: NativeSpec.Text,
    modifier: Modifier = Modifier,
) {
    if (spec.selectable) {
        androidx.compose.foundation.text.selection.SelectionContainer { TextCoreBody(spec, modifier) }
    } else {
        TextCoreBody(spec, modifier)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TextCoreBody(
    spec: NativeSpec.Text,
    modifier: Modifier = Modifier,
) {
    if (!spec.autoSize) {
        TextCoreContent(spec, modifier, null)
        return
    }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val family = remember(spec.fontFamily) { fontFamilyFor(ctx, spec.fontFamily) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val base = androidx.compose.material3.LocalTextStyle.current
        val shown = remember(spec.text, spec.allCaps, spec.autoLink) { linkified(if (spec.allCaps) spec.text.uppercase() else spec.text, spec.autoLink) }
        val sizeSp =
            remember(spec, constraints.maxWidth, constraints.maxHeight, density, base, family) {
                val minPx = with(density) { (if (spec.autoSizeMinSp > 0f) spec.autoSizeMinSp else 12f).sp.toPx() }
                val maxPx = with(density) { (if (spec.autoSizeMaxSp > 0f) spec.autoSizeMaxSp else 112f).sp.toPx() }
                val stepPx = if (spec.autoSizeStepSp > 0f) with(density) { spec.autoSizeStepSp.sp.toPx() } else 1f
                val sizes = uniformAutoSizes(minPx, maxPx, stepPx)
                val pick =
                    largestFittingIndex(sizes.size) { i ->
                        val st = base.copy(fontSize = with(density) { sizes[i].toSp() }, fontFamily = family, fontWeight = if (spec.bold) androidx.compose.ui.text.font.FontWeight.Bold else base.fontWeight)
                        val r = measurer.measure(shown, st, maxLines = if (spec.maxLines > 0) spec.maxLines else Int.MAX_VALUE, constraints = androidx.compose.ui.unit.Constraints(maxWidth = constraints.maxWidth))
                        r.size.height <= constraints.maxHeight && !r.didOverflowWidth
                    }
                with(density) { sizes[pick].toSp().value }
            }
        TextCoreContent(spec, Modifier, sizeSp)
    }
}

/** Candidate sizes of a TextView's uniform autosize, in px: `min + i * step` rounded, for `floor((max - min) / step) + 1` steps, sorted and distinct. */
@com.morpho.annot.MorphoInternalApi public fun uniformAutoSizes(
    minPx: Float,
    maxPx: Float,
    stepPx: Float,
): IntArray {
    val step = if (stepPx > 0f) stepPx else 1f
    val n = kotlin.math.floor((maxPx - minPx) / step).toInt() + 1
    return IntArray(n.coerceAtLeast(1)) { Math.round(minPx + it * step) }.distinct().sorted().toIntArray()
}

/** Index of the largest candidate that [fits] (binary search, like TextView's); the smallest when none does. */
@com.morpho.annot.MorphoInternalApi public fun largestFittingIndex(
    count: Int,
    fits: (Int) -> Boolean,
): Int {
    var lo = 0
    var hi = count - 1
    var best = 0
    while (lo <= hi) {
        val mid = (lo + hi) / 2
        if (fits(mid)) {
            best = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}

@Composable
private fun TextCoreContent(
    spec: NativeSpec.Text,
    modifier: Modifier = Modifier,
    chosenSp: Float?,
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // One lookup: the family is derived from the typeface, so a font resource is resolved once per text node.
    val typeface = remember(spec.fontFamily) { typefaceFor(ctx, spec.fontFamily) }
    val family = remember(spec.fontFamily, typeface) { fontFamilyOf(spec.fontFamily, typeface) }
    Text(
        text = remember(spec.text, spec.allCaps, spec.autoLink) { linkified(if (spec.allCaps) spec.text.uppercase() else spec.text, spec.autoLink) },
        modifier =
            modifier
                .let { m ->
                    if (spec.firstBaselineToTopHeightDp > 0f || spec.lastBaselineToBottomHeightDp > 0f) {
                        m.paddingFromBaseline(
                            top = if (spec.firstBaselineToTopHeightDp > 0f) spec.firstBaselineToTopHeightDp.dp else androidx.compose.ui.unit.Dp.Unspecified,
                            bottom = if (spec.lastBaselineToBottomHeightDp > 0f) spec.lastBaselineToBottomHeightDp.dp else androidx.compose.ui.unit.Dp.Unspecified,
                        )
                    } else {
                        m
                    }
                }
                .let { m -> if (spec.minEms > 0 || spec.maxEms > 0) m.emWidth(spec) else m },
        letterSpacing = if (spec.letterSpacing != 0f) spec.letterSpacing.em else androidx.compose.ui.unit.TextUnit.Unspecified,
        overflow = if (spec.ellipsize) androidx.compose.ui.text.style.TextOverflow.Ellipsis else androidx.compose.ui.text.style.TextOverflow.Clip,
        color = spec.colorArgb?.let { Color(it) } ?: Color.Unspecified,
        fontSize = chosenSp?.sp ?: spec.sizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        fontWeight = if (spec.bold) androidx.compose.ui.text.font.FontWeight.Bold else null,
        fontStyle = if (spec.italic) androidx.compose.ui.text.font.FontStyle.Italic else null,
        maxLines = if (spec.maxLines > 0) spec.maxLines else Int.MAX_VALUE,
        minLines = if (spec.minLines > 0) minOf(spec.minLines, if (spec.maxLines > 0) spec.maxLines else spec.minLines) else 1,
        textAlign = textAlignmentFor(spec.textAlignment) ?: if (spec.justify && spec.gravity.isEmpty()) androidx.compose.ui.text.style.TextAlign.Justify else textAlignFor(spec.gravity),
        fontFamily = family,
        lineHeight = if (spec.lineHeightSp > 0f) spec.lineHeightSp.sp else lineHeightFor(spec, typeface, androidx.compose.material3.LocalTextStyle.current.fontSize),
        style =
            if (spec.shadowArgb != null && spec.shadowRadius > 0f) {
                androidx.compose.ui.text.TextStyle(
                    shadow = androidx.compose.ui.graphics.Shadow(Color(spec.shadowArgb), androidx.compose.ui.geometry.Offset(spec.shadowDx, spec.shadowDy), spec.shadowRadius),
                )
            } else {
                androidx.compose.ui.text.TextStyle.Default
            }.let { base ->
                if (spec.textScaleX != 1f) base.copy(textGeometricTransform = androidx.compose.ui.text.style.TextGeometricTransform(scaleX = spec.textScaleX)) else base
            }.let { base ->
                val dir =
                    when (spec.textDirection) {
                        "ltr" -> androidx.compose.ui.text.style.TextDirection.Ltr
                        "rtl" -> androidx.compose.ui.text.style.TextDirection.Rtl
                        "locale" -> androidx.compose.ui.text.style.TextDirection.Content
                        "firststrong", "firststrongltr", "firststrongrtl" -> androidx.compose.ui.text.style.TextDirection.Content
                        else -> null
                    }
                val withDir = if (dir != null) base.copy(textDirection = dir) else base
                if (spec.textLocale.isNotEmpty()) withDir.copy(localeList = androidx.compose.ui.text.intl.LocaleList(spec.textLocale)) else withDir
            },
    )
}

/** `minEms` and `maxEms`: one em is the text size, so the limits follow the size the text is drawn at. */
@Composable
private fun Modifier.emWidth(spec: NativeSpec.Text): Modifier {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val size = spec.sizeSp?.sp ?: androidx.compose.material3.LocalTextStyle.current.fontSize
    val em = with(density) { if (size.isSpecified) size.toDp() else 14.dp }
    return widthIn(
        min = if (spec.minEms > 0) em * spec.minEms else androidx.compose.ui.unit.Dp.Unspecified,
        max = if (spec.maxEms > 0) em * spec.maxEms else androidx.compose.ui.unit.Dp.Unspecified,
    )
}

/**
 * The text with tappable links for the `autoLink` kinds (`web`, `email`, `phone`, `map`, `all`, joined by `|`). It uses Android's
 * own Linkify, the same code the View path runs for `autoLinkMask`, so the same text gets the same links: web and email and phone
 * as before, and `map` street addresses become `geo:0,0?q=` links that open the maps app. (`map` and `all` use Linkify's address
 * finder, which Android has deprecated since API 28 but still ships; there is no flag-based replacement for a layout attribute.)
 */
@Suppress("DEPRECATION")
@com.morpho.annot.MorphoInternalApi public fun linkified(
    text: String,
    autoLink: String,
): androidx.compose.ui.text.AnnotatedString {
    if (autoLink.isEmpty() || autoLink == "none") return androidx.compose.ui.text.AnnotatedString(text)
    var mask = 0
    for (kind in autoLink.split('|')) {
        mask =
            mask or
            when (kind.trim()) {
                "web" -> android.text.util.Linkify.WEB_URLS
                "email" -> android.text.util.Linkify.EMAIL_ADDRESSES
                "phone" -> android.text.util.Linkify.PHONE_NUMBERS
                "map" -> android.text.util.Linkify.MAP_ADDRESSES
                "all" -> android.text.util.Linkify.ALL
                else -> 0
            }
    }
    if (mask == 0) return androidx.compose.ui.text.AnnotatedString(text)
    val spannable = android.text.SpannableString(text)
    if (!android.text.util.Linkify.addLinks(spannable, mask)) return androidx.compose.ui.text.AnnotatedString(text)
    val spans = spannable.getSpans(0, spannable.length, android.text.style.URLSpan::class.java)
    if (spans.isEmpty()) return androidx.compose.ui.text.AnnotatedString(text)
    val link = androidx.compose.ui.text.TextLinkStyles(androidx.compose.ui.text.SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        for (span in spans) {
            addLink(androidx.compose.ui.text.LinkAnnotation.Url(span.url, link), spannable.getSpanStart(span), spannable.getSpanEnd(span))
        }
    }
}

/** `textAlignment` names; null for empty or `gravity` so the `gravity` attribute decides. */
internal fun textAlignmentFor(name: String): androidx.compose.ui.text.style.TextAlign? =
    when (name) {
        "center" -> androidx.compose.ui.text.style.TextAlign.Center
        "viewstart", "textstart" -> androidx.compose.ui.text.style.TextAlign.Start
        "viewend", "textend" -> androidx.compose.ui.text.style.TextAlign.End
        else -> null
    }

/**
 * The font for a `fontFamily` value. The four basic families map straight to Compose's. Any other name goes to Android:
 * `@font/name` (a font file or an XML font family in res/font) is loaded through ResourcesCompat, and system names such as
 * `sans-serif-medium`, `sans-serif-light` or `sans-serif-condensed` through Typeface.create, so the real weight is kept.
 * Null when the font cannot be found (the default font stays).
 */
@com.morpho.annot.MorphoInternalApi public fun fontFamilyFor(
    ctx: android.content.Context,
    name: String,
): androidx.compose.ui.text.font.FontFamily? = fontFamilyOf(name, typefaceFor(ctx, name))

/** The Compose family for a `fontFamily` value and its already-resolved [typeface]: the four basic families map to Compose's own, any other name wraps the typeface. */
internal fun fontFamilyOf(
    name: String,
    typeface: android.graphics.Typeface?,
): androidx.compose.ui.text.font.FontFamily? {
    if (name.isEmpty()) return null
    when (name.lowercase()) {
        "sans-serif" -> return androidx.compose.ui.text.font.FontFamily.SansSerif
        "serif" -> return androidx.compose.ui.text.font.FontFamily.Serif
        "monospace" -> return androidx.compose.ui.text.font.FontFamily.Monospace
        "casual", "cursive" -> return androidx.compose.ui.text.font.FontFamily.Cursive
    }
    return typeface?.let { androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Typeface(it)) }
}

/** The Android typeface behind a `fontFamily` value, or null for none or an unknown resource. */
@com.morpho.annot.MorphoInternalApi public fun typefaceFor(
    ctx: android.content.Context,
    name: String,
): android.graphics.Typeface? {
    if (name.isEmpty()) return null
    if (name.startsWith("@")) {
        val id = com.morpho.core.render.MorphoResources.idOf(ctx, name, "font")
        return if (id == 0) null else runCatching { androidx.core.content.res.ResourcesCompat.getFont(ctx, id) }.getOrNull()
    }
    return android.graphics.Typeface.create(name, android.graphics.Typeface.NORMAL)
}

/** Android's line height: the font's own height (descent minus ascent) times `lineSpacingMultiplier`, plus `lineSpacingExtra`. */
@com.morpho.annot.MorphoInternalApi public fun lineHeightPx(
    ascent: Float,
    descent: Float,
    multiplier: Float,
    extraPx: Float,
): Float = (descent - ascent) * (if (multiplier > 0f) multiplier else 1f) + extraPx

/** The line height for [spec] from the real font metrics at the real text size, or Unspecified when no line spacing is set. */
@Composable
internal fun lineHeightFor(
    spec: NativeSpec.Text,
    typeface: android.graphics.Typeface?,
    fallbackSize: androidx.compose.ui.unit.TextUnit,
): androidx.compose.ui.unit.TextUnit {
    if (spec.lineSpacingExtraSp == 0f && spec.lineSpacingMultiplier == 0f) return androidx.compose.ui.unit.TextUnit.Unspecified
    val density = androidx.compose.ui.platform.LocalDensity.current
    return remember(spec.sizeSp, spec.lineSpacingExtraSp, spec.lineSpacingMultiplier, typeface, density, fallbackSize) {
        with(density) {
            val size = spec.sizeSp?.sp ?: fallbackSize
            val paint =
                android.graphics.Paint().also {
                    it.textSize = size.toPx()
                    if (typeface != null) it.typeface = typeface
                }
            val fm = paint.fontMetrics
            lineHeightPx(fm.ascent, fm.descent, spec.lineSpacingMultiplier, spec.lineSpacingExtraSp.sp.toPx()).toSp()
        }
    }
}

internal fun contentScaleFor(name: String): androidx.compose.ui.layout.ContentScale =
    when (name.lowercase()) {
        "centercrop" -> androidx.compose.ui.layout.ContentScale.Crop
        "centerinside" -> androidx.compose.ui.layout.ContentScale.Inside
        "fitxy" -> androidx.compose.ui.layout.ContentScale.FillBounds
        "center", "matrix" -> androidx.compose.ui.layout.ContentScale.None
        else -> androidx.compose.ui.layout.ContentScale.Fit
    }

internal fun imageAlignmentFor(name: String): androidx.compose.ui.Alignment =
    when (name.lowercase()) {
        "fitstart" -> androidx.compose.ui.Alignment.TopStart
        "fitend" -> androidx.compose.ui.Alignment.BottomEnd
        else -> androidx.compose.ui.Alignment.Center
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
    modifier: Modifier = Modifier,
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
        val painter = androidx.compose.ui.res.painterResource(resId)
        val ratio = painter.intrinsicSize.let { if (it != androidx.compose.ui.geometry.Size.Unspecified && it.height > 0f) it.width / it.height else 0f }
        val sized = if (spec.widthDp > 0f || spec.heightDp > 0f) modifier.size(spec.widthDp.dp, spec.heightDp.dp) else modifier
        // cropToPadding: the crop window rides the scroll offset while the picture stays in the content box
        // (ImageView.onDraw translates by the padding only). In this composable's own space the clip is the
        // content box shifted by the scroll; with no scroll it equals the content box, so it is skipped.
        val crop =
            if (spec.cropToPadding && (spec.scrollXDp != 0f || spec.scrollYDp != 0f)) {
                Modifier.drawWithContent {
                    val sx = spec.scrollXDp.dp.toPx()
                    val sy = spec.scrollYDp.dp.toPx()
                    clipRect(sx, sy, sx + size.width, sy + size.height) { this@drawWithContent.drawContent() }
                }
            } else {
                Modifier
            }
        androidx.compose.foundation.Image(
            painter = painter,
            contentDescription = spec.contentDescription,
            contentScale = contentScaleFor(spec.scaleType),
            alignment = imageAlignmentFor(spec.scaleType),
            colorFilter =
                remember(spec.tintArgb, spec.tintRef, spec.tintMode) {
                    (spec.tintArgb ?: spec.tintRef?.let { ColorRefs.resolve(ctx, it) })?.let {
                        androidx.compose.ui.graphics.ColorFilter.tint(Color(it), ColorRefs.blendMode(spec.tintMode) ?: androidx.compose.ui.graphics.BlendMode.SrcIn)
                    }
                },
            modifier =
                if (spec.adjustViewBounds && ratio > 0f && (spec.widthDp > 0f) != (spec.heightDp > 0f)) {
                    (if (spec.widthDp > 0f) modifier.width(spec.widthDp.dp) else modifier.height(spec.heightDp.dp)).aspectRatio(ratio).then(crop)
                } else {
                    sized.then(crop)
                },
        )
    }
}

/** The mapper strips `@drawable/` from app references; a package-qualified or `@mipmap/` value keeps its prefix. */
private fun String.toDrawableRef(): String = if (startsWith("@")) this else "@drawable/$this"
