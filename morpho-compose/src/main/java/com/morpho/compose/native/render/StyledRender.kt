package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp

/** The all-zero insets: compared against on every styled node, so one instance is shared instead of allocated per call. */
private val NO_INSETS = NativeSpec.Insets()

@Composable
internal fun RenderStyled(
    spec: NativeSpec.Styled,
    modifier: Modifier,
    onAction: (String) -> Unit,
) {
    val st = spec.style
    var sm = modifier
    // Alpha must come first: a modifier only affects what is drawn after it in the chain.
    if (st.alpha != 1f || st.visibility == NativeSpec.Visibility.INVISIBLE) {
        val av = if (st.visibility == NativeSpec.Visibility.INVISIBLE) 0f else st.alpha
        // layerType none keeps Android's per-draw-call alpha (no offscreen buffer, so overlapping children darken); the default composites the group.
        sm = if (st.layerType == "none") sm.graphicsLayer(alpha = av, compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha) else sm.alpha(av)
    }
    when (st.accessibility) {
        "no" -> sm = sm.semantics { hideFromAccessibility() }
        "noHideDescendants" -> sm = sm.clearAndSetSemantics { hideFromAccessibility() }
    }
    if (st.keepScreenOn) sm = sm.keepScreenOn()
    // cacheLayer: the XML side draws the view into a RenderNode hardware layer; Compose's offscreen compositing strategy does the same caching.
    if (st.cacheLayer) sm = sm.graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
    // layerType hardware/software draws the view and its children into one offscreen buffer (Compose has no CPU rasterizer, so software renders like hardware).
    if (!st.cacheLayer && (st.layerType == "hardware" || st.layerType == "software")) sm = sm.graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
    if (st.tag.isNotEmpty()) sm = sm.testTag(st.tag)
    if (st.transitionName.isNotEmpty()) {
        // transitionName: join the shared-transition scope MorphoNative provides, so a layout change that moves this
        // name animates it from its old bounds to its new ones (the XML side's View.setTransitionName job).
        @OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
        val scope = LocalMorphoSharedTransition.current
        if (scope != null) {
            with(scope) {
                sm = sm.sharedElementWithCallerManagedVisibility(rememberSharedContentState(key = st.transitionName), visible = true)
            }
        }
    }
    if (st.marginDp > 0f) sm = sm.padding(st.marginDp.dp)
    if (st.margin != NO_INSETS) sm = sm.insets(st.margin)
    if (st.fitsSystemWindows) sm = sm.windowInsetsPadding(WindowInsets.systemBars)
    if (st.systemInsetsSides.isNotEmpty()) {
        val ws = androidx.compose.foundation.layout.WindowInsetsSides
        val sides = listOfNotNull(
            ws.Top.takeIf { "top" in st.systemInsetsSides }, ws.Bottom.takeIf { "bottom" in st.systemInsetsSides },
            ws.Start.takeIf { "start" in st.systemInsetsSides }, ws.End.takeIf { "end" in st.systemInsetsSides },
        ).reduce { x, y -> x + y }
        sm = sm.windowInsetsPadding(WindowInsets.systemBars.only(sides))
    }
    if (st.fillWidth) {
        sm = sm.fillMaxWidth()
    } else if (st.widthDp > 0f) {
        sm = sm.width(st.widthDp.dp)
    }
    if (st.fillHeight) {
        sm = sm.fillMaxHeight()
    } else if (st.heightDp > 0f) {
        sm = sm.height(st.heightDp.dp)
    }
    if (st.minWidthDp > 0f || st.maxWidthDp > 0f) {
        sm = sm.widthIn(min = st.minWidthDp.dp, max = if (st.maxWidthDp > 0f) st.maxWidthDp.dp else androidx.compose.ui.unit.Dp.Unspecified)
    }
    if (st.minHeightDp > 0f || st.maxHeightDp > 0f) {
        sm = sm.heightIn(min = st.minHeightDp.dp, max = if (st.maxHeightDp > 0f) st.maxHeightDp.dp else androidx.compose.ui.unit.Dp.Unspecified)
    }
    if (st.hasTransform) {
        sm =
            sm.graphicsLayer {
                rotationZ = st.rotation
                rotationX = st.rotationX
                rotationY = st.rotationY
                scaleX = st.scaleX
                scaleY = st.scaleY
                translationX = st.translationXDp * density
                translationY = st.translationYDp * density
                transformOrigin =
                    TransformOrigin(
                        if (st.pivotXDp.isNaN() || size.width == 0f) 0.5f else st.pivotXDp * density / size.width,
                        if (st.pivotYDp.isNaN() || size.height == 0f) 0.5f else st.pivotYDp * density / size.height,
                    )
            }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shape =
        remember(st.cornerDp, st.cornerFamily, st.cornerSizesDp, st.shapeStyle) {
            val style = st.shapeStyle?.let { ShapeRefs.fromStyle(ctx, it) }
            val own = st.cornerSizesDp
            val sizes =
                Array(4) { k ->
                    if (own.isNotEmpty() && own[k] >= 0f) {
                        androidx.compose.foundation.shape.CornerSize(own[k].dp)
                    } else {
                        style?.sizes?.get(k)
                    }
                }
            val cut = st.cornerFamily?.let { it == "cut" } ?: style?.cut ?: false
            if (st.cornerDp > 0f || cut || sizes.any { it != null }) {
                ShapeRefs.build(cut, sizes, st.cornerDp)
            } else {
                androidx.compose.ui.graphics.RectangleShape
            }
        }
    if (st.elevationDp + st.translationZDp > 0f) sm = sm.shadow((st.elevationDp + st.translationZDp).dp, shape)
    var pressed = false
    var focused = false
    if (st.stateBackgrounds.containsKey("pressed")) {
        val down = remember { androidx.compose.runtime.mutableStateOf(false) }
        pressed = down.value
        sm =
            sm.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    down.value = true
                    waitForUpOrCancellation()
                    down.value = false
                }
            }
    }
    val focusIds = LocalFocusIds.current
    if (focusIds != null && (st.nextFocus.isNotEmpty() || (st.viewId.isNotEmpty() && st.focusable))) {
        val req = remember { androidx.compose.ui.focus.FocusRequester() }
        if (st.viewId.isNotEmpty()) {
            androidx.compose.runtime.DisposableEffect(st.viewId) {
                focusIds[st.viewId] = req
                onDispose { if (focusIds[st.viewId] === req) focusIds.remove(st.viewId) }
            }
        }
        val next = st.nextFocus
        sm =
            sm.focusProperties {
                fun target(role: String) = next[role]?.let { focusIds[it] } ?: androidx.compose.ui.focus.FocusRequester.Default
                up = target("up")
                down = target("down")
                left = target("left")
                right = target("right")
                this.next = target("next")
            }.focusRequester(req).focusable()
    }
    if (st.blockDescendantFocus) sm = sm.focusProperties { canFocus = false }
    if (!st.splitMotionEvents) {
        // splitMotionEvents=false: touches are not split between children. The initial pass reaches the container
        // before any child, so consuming every down that follows an already-live finger keeps later fingers inert.
        sm =
            sm.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (ev.changes.any { it.pressed && it.previousPressed }) {
                            ev.changes.forEach { c -> if (c.pressed && !c.previousPressed) c.consume() }
                        }
                    }
                }
            }
    }
    if (st.focusableInTouchMode && st.focusable) {
        // Compose does not move focus on a tap; Android's focusableInTouchMode does.
        val fr = remember { androidx.compose.ui.focus.FocusRequester() }
        sm =
            sm.focusRequester(fr).pointerInput(Unit) {
                detectTapGestures(onPress = { fr.requestFocus(); tryAwaitRelease() })
            }
        if (!st.stateBackgrounds.containsKey("focused")) sm = sm.focusable()
    }
    if (st.stateBackgrounds.containsKey("focused")) {
        val foc = remember { androidx.compose.runtime.mutableStateOf(false) }
        focused = foc.value
        sm = sm.onFocusChanged { foc.value = it.isFocused }.focusable()
    }
    val active =
        if (st.stateBackgrounds.isEmpty()) {
            emptySet()
        } else {
            // Rebuilt only when a state changes; otherwise a recomposition for any other reason allocates nothing.
            remember(pressed, focused, st.staticStates) {
                buildSet {
                    addAll(st.staticStates)
                    if (pressed) add("pressed")
                    if (focused) add("focused")
                }
            }
        }
    if (!st.soundEffects || !st.hapticFeedback) {
        // soundEffectsEnabled / hapticFeedbackEnabled are host-view flags Compose never sets, so the node flips
        // them off for the length of its own press: this handler sits outside the clickable and restores after the up.
        val hostView = androidx.compose.ui.platform.LocalView.current
        sm =
            sm.pointerInput(st.soundEffects, st.hapticFeedback) {
                awaitEachGesture {
                    // The clickable inside consumes the down and up before this outer handler sees them (the main
                    // pass runs child first), so consumption must be ignored or the press would never register here.
                    awaitFirstDown(requireUnconsumed = false)
                    val oldSound = hostView.isSoundEffectsEnabled
                    val oldHaptic = hostView.isHapticFeedbackEnabled
                    if (!st.soundEffects) hostView.isSoundEffectsEnabled = false
                    if (!st.hapticFeedback) hostView.isHapticFeedbackEnabled = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.all { it.changedToUpIgnoreConsumed() }) break
                        }
                    } finally {
                        hostView.isSoundEffectsEnabled = oldSound
                        hostView.isHapticFeedbackEnabled = oldHaptic
                    }
                }
            }
    }
    val ev = st.events
    val longClick = ev["onLongClick"]
    val doubleClick = ev["onDoubleClick"]
    var checked by remember(st.checked) { mutableStateOf(st.checked) }
    val tap: () -> Unit = {
        if (st.checkable) {
            checked = !checked
            st.clickAction?.let { a -> onAction("$a:$checked") }
        } else {
            st.clickAction?.let(onAction)
        }
    }
    // One indication per ripple colour: a fresh one on every recomposition would rebuild the clickable node.
    val ripple =
        remember(st.rippleArgb) {
            st.rippleArgb?.let { c -> androidx.compose.material3.ripple(color = Color(c)) }
        }
    if (st.clickable || st.checkable || longClick != null || doubleClick != null || st.longClickable) {
        sm =
            if (longClick != null || doubleClick != null || st.longClickable) {
                sm.combinedClickable(
                    onClick = tap,
                    onLongClick = longClick?.let { a -> { onAction(a) } } ?: {},
                    onDoubleClick = doubleClick?.let { a -> { onAction(a) } },
                )
            } else if (ripple != null) {
                sm.clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = ripple,
                    onClick = tap,
                )
            } else {
                sm.clickable(onClick = tap)
            }
    } else if (st.focusable && !st.focusableInTouchMode && !st.stateBackgrounds.containsKey("focused")) {
        sm = sm.focusable()
    }

    if (ev.isNotEmpty()) sm = sm.viewEvents(ev, onAction)
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    // Resource and theme lookups run once per spec and configuration, not on every recomposition.
    val baseFill = remember(st.backgroundArgb, st.backgroundRef, config) { st.backgroundArgb ?: st.backgroundRef?.let { ColorRefs.resolve(ctx, it) } }
    val tint = remember(st.backgroundTintArgb, st.backgroundTintRef, config) { st.backgroundTintArgb ?: st.backgroundTintRef?.let { ColorRefs.resolve(ctx, it) } }
    val picked = StateSelector.pick(baseFill, st.stateBackgrounds, active)
    // The Material elevation overlay: a card whose background matches the theme's colorSurface is blended with the
    // theme's elevationOverlayColor by ElevationOverlayProvider's elevation formula, including ancestor elevation.
    val absoluteElevation = ElevationOverlay.LocalAbsoluteElevation.current + st.elevationDp
    val overlaid =
        remember(st.elevationOverlay, picked, absoluteElevation, config) {
            if (st.elevationOverlay && picked != null) ElevationOverlay.apply(ctx, picked, absoluteElevation) else picked
        }
    // A tint keeps the alpha of the background it paints over, like a SRC_IN colour filter.
    val fill =
        if (tint != null && overlaid != null) {
            if (st.backgroundTintMode.isEmpty() || st.backgroundTintMode == "src_in") {
                (tint and 0x00FFFFFF) or (overlaid and -0x1000000)
            } else {
                ColorRefs.composite(Color(overlaid), Color(tint), st.backgroundTintMode).toArgb()
            }
        } else {
            overlaid
        }
    if (st.gradient != null && st.backgroundArgb == fill) {
        sm = sm.background(remember(st.gradient) { st.gradient.toBrush() }, shape)
    } else if (fill != null) {
        sm = sm.background(Color(fill), shape)
    }
    if (st.strokeArgb != null && st.strokeDp > 0f) sm = sm.border(st.strokeDp.dp, Color(st.strokeArgb), shape)
    if (st.checkable && checked && st.checkedStrokeArgb != null) sm = sm.border(2.dp, Color(st.checkedStrokeArgb), shape)
    if (st.clip) sm = sm.clip(shape)
    val fg = remember(st.foregroundArgb, st.foregroundRef, config) { st.foregroundArgb ?: st.foregroundRef?.let { ColorRefs.resolve(ctx, it) } }
    if (fg != null) {
        sm = sm.drawWithContent {
            drawContent()
            val o = shape.createOutline(size, layoutDirection, this)
            val c = Color(fg)
            when (o) {
                is androidx.compose.ui.graphics.Outline.Rectangle -> drawRect(c, o.rect.topLeft, o.rect.size)
                is androidx.compose.ui.graphics.Outline.Rounded ->
                    drawPath(androidx.compose.ui.graphics.Path().apply { addRoundRect(o.roundRect) }, c)
                is androidx.compose.ui.graphics.Outline.Generic -> drawPath(o.path, c)
            }
        }
    }
    if (st.padding != NO_INSETS) sm = sm.insets(st.padding)
    val styledContent: @androidx.compose.runtime.Composable () -> Unit = {
        // Children read the parent elevation sum for the elevation overlay, like ViewUtils.getParentAbsoluteElevation.
        androidx.compose.runtime.CompositionLocalProvider(ElevationOverlay.LocalAbsoluteElevation provides absoluteElevation) {
            if (st.direction == NativeSpec.Direction.INHERIT) {
                RenderSpec(spec.child, sm, onAction)
            } else {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides
                        if (st.direction == NativeSpec.Direction.RTL) {
                            androidx.compose.ui.unit.LayoutDirection.Rtl
                        } else {
                            androidx.compose.ui.unit.LayoutDirection.Ltr
                        },
                ) { RenderSpec(spec.child, sm, onAction) }
            }
        }
    }
    // MaterialCardView's checked icon overlays a corner of the card while checked; MaterialCardViewHelper swaps start and end in RTL.
    if (st.checkable && checked && st.cardCheckedIcon.isNotEmpty()) {
        val atEnd = st.cardCheckedIconEnd != (st.direction == NativeSpec.Direction.RTL)
        val align =
            if (st.cardCheckedIconBottom) {
                if (atEnd) androidx.compose.ui.Alignment.BottomEnd else androidx.compose.ui.Alignment.BottomStart
            } else {
                if (atEnd) androidx.compose.ui.Alignment.TopEnd else androidx.compose.ui.Alignment.TopStart
            }
        androidx.compose.foundation.layout.Box {
            styledContent()
            RenderImage(
                NativeSpec.Image(
                    drawableName = st.cardCheckedIcon,
                    widthDp = st.cardCheckedIconSizeDp,
                    heightDp = st.cardCheckedIconSizeDp,
                    tintArgb = st.cardCheckedIconTintArgb,
                    tintRef = st.cardCheckedIconTintRef,
                ),
                Modifier.align(align).padding(st.cardCheckedIconMarginDp.dp).testTag("card-checked-icon"),
            )
        }
    } else {
        styledContent()
    }
}

/** One brush per gradient spec, so recomposition keeps the same modifier and skips a redraw. */
private fun NativeSpec.Gradient.toBrush(): androidx.compose.ui.graphics.Brush {
    val rad = Math.toRadians(angle.toDouble())
    val dx = Math.cos(rad).toFloat()
    val dy = Math.sin(rad).toFloat()
    val argb = colors.map { Color(it) }
    return object : androidx.compose.ui.graphics.ShaderBrush() {
        override fun createShader(size: androidx.compose.ui.geometry.Size) =
            androidx.compose.ui.graphics.LinearGradientShader(
                androidx.compose.ui.geometry.Offset(size.width / 2f * (1 - dx), size.height / 2f * (1 - dy)),
                androidx.compose.ui.geometry.Offset(size.width / 2f * (1 + dx), size.height / 2f * (1 + dy)),
                argb,
            )
    }
}

/**
 * The plain view events: `onFocusChange` runs its action with `:true` or `:false`, `onFocusGained` and `onBlur` when focus arrives or leaves,
 * `onAttach` / `onDetach` when the view enters or leaves the composition, `onLayoutChange` with `:left,top,right,bottom` (px) when it moves or
 * resizes, `onTouch` with `:down` or `:up` (the touch still reaches the content), `onHover` with `:enter` or `:exit`, `onContextClick` on a secondary-button press, `onGenericMotion` with `:move` or `:scroll`, `onDrag` with
 * `:<drag action>:<x>,<y>` for a system drag-and-drop session over the view, and `onKey` with
 * `:<android keycode>:down` or `:up` (the key is not consumed).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun Modifier.viewEvents(
    ev: Map<String, String>,
    onAction: (String) -> Unit,
): Modifier {
    val act = androidx.compose.runtime.rememberUpdatedState(onAction)
    if (ev.containsKey("onAttach") || ev.containsKey("onDetach")) {
        androidx.compose.runtime.DisposableEffect(ev) {
            ev["onAttach"]?.let { act.value(it) }
            onDispose { ev["onDetach"]?.let { act.value(it) } }
        }
    }
    var m = this
    if (ev.containsKey("onFocusChange") || ev.containsKey("onFocusGained") || ev.containsKey("onBlur")) {
        val had = remember { androidx.compose.runtime.mutableStateOf(false) }
        m =
            m.onFocusChanged {
                ev["onFocusChange"]?.let { a -> act.value("$a:${it.isFocused}") }
                if (it.isFocused && !had.value) ev["onFocusGained"]?.let { a -> act.value(a) }
                if (!it.isFocused && had.value) ev["onBlur"]?.let { a -> act.value(a) }
                had.value = it.isFocused
            }.focusable()
    }
    ev["onLayoutChange"]?.let { a ->
        m = m.onGloballyPositioned { c ->
            val r = c.boundsInParent()
            act.value("$a:${r.left.toInt()},${r.top.toInt()},${r.right.toInt()},${r.bottom.toInt()}")
        }
    }
    ev["onTouch"]?.let { a ->
        m =
            m.pointerInput(a) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    act.value("$a:down")
                    waitForUpOrCancellation(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    act.value("$a:up")
                }
            }
    }
    ev["onHover"]?.let { a ->
        m =
            m.pointerInput(a) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Enter) act.value("$a:enter")
                        if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Exit) act.value("$a:exit")
                    }
                }
            }
    }
    // onContextClick: a secondary-button press (mouse right click, stylus button), which Android reports as a context click.
    ev["onContextClick"]?.let { a ->
        m =
            m.pointerInput(a) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    if (currentEvent.buttons.isSecondaryPressed) act.value(a)
                    waitForUpOrCancellation(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                }
            }
    }
    // onGenericMotion: the non-touch motion events Android sends here, a hover move (`:move`) and a wheel or touchpad scroll (`:scroll`).
    ev["onGenericMotion"]?.let { a ->
        m =
            m.pointerInput(a) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Scroll) act.value("$a:scroll")
                        if (e.type == androidx.compose.ui.input.pointer.PointerEventType.Move && e.changes.none { it.pressed }) act.value("$a:move")
                    }
                }
            }
    }
    // onDrag: a system drag-and-drop session over the view, reported with Android's DragEvent action and position:
    // :<action>:<x>,<y> (started 1, location 2, entered 3, exited 4, ended 5, drop 6). Only a real drag session reaches it.
    ev["onDrag"]?.let { a ->
        val target =
            remember(a) {
                object : androidx.compose.ui.draganddrop.DragAndDropTarget {
                    private fun report(e: androidx.compose.ui.draganddrop.DragAndDropEvent) {
                        val d = e.toAndroidDragEvent()
                        act.value("$a:${d.action}:${d.x.toInt()},${d.y.toInt()}")
                    }
                    // The parameter is named `event` because the supertype names it so: a named-argument call
                    // would not compile against a different name.
                    override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                        report(event)
                        return true
                    }
                    override fun onStarted(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                    override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                    override fun onMoved(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                    override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                    override fun onChanged(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                    override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) = report(event)
                }
            }
        m = m.dragAndDropTarget(shouldStartDragAndDrop = { true }, target = target)
    }
    ev["onKey"]?.let { a ->
        m =
            m.onKeyEvent { k ->
                act.value("$a:${k.key.keyCode.toInt()}:${if (k.type == androidx.compose.ui.input.key.KeyEventType.KeyUp) "up" else "down"}")
                false
            }
    }
    return m
}
