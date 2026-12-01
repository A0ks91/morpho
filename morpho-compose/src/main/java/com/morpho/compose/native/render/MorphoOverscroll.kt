package com.morpho.compose.nativeui

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.unit.Velocity

/**
 * Test and host seam for overscroll: when set, every scroll delta a container could not take (the overscroll part)
 * is reported here. What the glow looks like is device rendering; whether overscroll engages is behaviour, so it is
 * made measurable through this hook.
 */
public val LocalMorphoOverscrollRecorder: androidx.compose.runtime.ProvidableCompositionLocal<((Offset) -> Unit)?> =
    androidx.compose.runtime.staticCompositionLocalOf { null }

/**
 * Morpho's own overscroll effect: wraps the platform effect (its glow still draws) but gates it by [allowed] and
 * reports every leftover delta to [record]. `overScrollMode=always` allows always, the default `ifContentScrolls`
 * allows only when the container can actually scroll (Android's rule; the platform effect would glow on any
 * leftover), and `never` installs no effect at all.
 */
internal class MorphoOverscrollEffect(
    private val allowed: () -> Boolean,
    private val alwaysMode: Boolean,
    private val record: (Offset) -> Unit,
    private val delegate: OverscrollEffect?,
) : OverscrollEffect {
    private val emptyNode = object : Modifier.Node() {}
    // Compose gates overscroll dispatch on the container being scrollable; `always` must engage even when the
    // content fits, so the effect reports in-progress then, which reopens the gate (see ScrollingLogic).
    override val isInProgress: Boolean get() = alwaysMode || delegate?.isInProgress == true
    override val node: DelegatableNode get() = delegate?.node ?: emptyNode

    override fun applyToScroll(delta: Offset, source: NestedScrollSource, performScroll: (Offset) -> Offset): Offset {
        if (!allowed()) return performScroll(delta)
        var leftover = Offset.Zero
        val used =
            if (delegate != null) {
                delegate.applyToScroll(delta, source) { d ->
                    val c = performScroll(d)
                    leftover = d - c
                    c
                }
            } else {
                val c = performScroll(delta)
                leftover = delta - c
                c
            }
        if (leftover != Offset.Zero) record(leftover)
        return used
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        if (!allowed()) {
            performFling(velocity)
            return
        }
        var leftover = Velocity.Zero
        if (delegate != null) {
            delegate.applyToFling(velocity) { v ->
                val c = performFling(v)
                leftover = v - c
                c
            }
        } else {
            val c = performFling(velocity)
            leftover = velocity - c
        }
        if (leftover != Velocity.Zero) record(Offset(leftover.x, leftover.y))
    }
}

/** Builds [MorphoOverscrollEffect]s; identity equality so Compose never mistakes two containers' factories. */
internal class MorphoOverscrollFactory(
    private val allowed: () -> Boolean,
    private val alwaysMode: Boolean,
    private val record: (Offset) -> Unit,
    private val delegate: OverscrollFactory?,
) : OverscrollFactory {
    override fun createOverscrollEffect(): OverscrollEffect = MorphoOverscrollEffect(allowed, alwaysMode, record, delegate?.createOverscrollEffect())
    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = System.identityHashCode(this)
}
