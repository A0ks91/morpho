package com.morpho.view.adapter

import android.content.Context
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** DrawerLayout: `drawerElevation`, `scrimColor`, `drawerLockMode` (unlocked, locked_closed, locked_open). */
internal class DrawerLayoutAdapter : ViewAdapter<DrawerLayout> {
    override fun createView(context: Context) = DrawerLayout(context)
    override fun applyAttributes(view: DrawerLayout, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.floatOrNull(Attr.DRAWER_ELEVATION)?.let { view.setDrawerElevation(it) }
        blueprint.colorStateList(Attr.SCRIM_COLOR)?.let { view.setScrimColor(it.defaultColor) }
        blueprint.string(Attr.DRAWER_LOCK_MODE)?.trim()?.lowercase()?.let {
            when (it) {
                "locked_closed" -> DrawerLayout.LOCK_MODE_LOCKED_CLOSED
                "locked_open" -> DrawerLayout.LOCK_MODE_LOCKED_OPEN
                "unlocked" -> DrawerLayout.LOCK_MODE_UNLOCKED
                else -> null
            }?.let { mode -> view.setDrawerLockMode(mode) }
        }
    }
}

/** A container that becomes a standard bottom sheet once it sits inside a CoordinatorLayout. */
internal class MorphoBottomSheet(context: Context) : FrameLayout(context) {
    var peekHeight: Int = -1
    var hideable: Boolean = false
    var initialState: Int = BottomSheetBehavior.STATE_COLLAPSED

    override fun setLayoutParams(params: android.view.ViewGroup.LayoutParams?) {
        super.setLayoutParams(params)
        install()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        install()
    }

    fun install() {
        val lp = layoutParams as? CoordinatorLayout.LayoutParams ?: return
        val b = (lp.behavior as? BottomSheetBehavior<*>) ?: BottomSheetBehavior<MorphoBottomSheet>().also { lp.behavior = it }
        @Suppress("UNCHECKED_CAST") val sb = b as BottomSheetBehavior<android.view.View>
        if (peekHeight >= 0) sb.peekHeight = peekHeight
        sb.isHideable = hideable
        sb.state = if (!hideable && initialState == BottomSheetBehavior.STATE_HIDDEN) BottomSheetBehavior.STATE_COLLAPSED else initialState
    }
}

internal class BottomSheetAdapter : ViewAdapter<MorphoBottomSheet> {
    private val base = FrameLayoutAdapter()
    override fun createView(context: Context) = MorphoBottomSheet(context)
    override fun applyAttributes(view: MorphoBottomSheet, blueprint: ViewBlueprint) {
        base.applyAttributes(view, blueprint)
        view.peekHeight = blueprint.floatOrNull(Attr.PEEK_HEIGHT)?.toInt() ?: -1
        view.hideable = blueprint.flag(Attr.HIDEABLE) ?: false
        view.initialState = when (blueprint.string(Attr.SHEET_STATE)?.trim()?.lowercase()) {
            "expanded" -> BottomSheetBehavior.STATE_EXPANDED
            "hidden" -> BottomSheetBehavior.STATE_HIDDEN
            else -> BottomSheetBehavior.STATE_COLLAPSED
        }
        view.install()
    }
    override fun reset(view: MorphoBottomSheet) { base.reset(view); view.peekHeight = -1; view.hideable = false }
}

/** A container that becomes a Material side sheet once it sits inside a CoordinatorLayout. `sheetState` (expanded, hidden), `draggable`, `hideFriction`. */
internal class MorphoSideSheet(context: Context) : FrameLayout(context) {
    var initialState: Int = com.google.android.material.sidesheet.SideSheetBehavior.STATE_HIDDEN
    var draggable: Boolean = true
    var hideFriction: Float = 0.1f

    override fun setLayoutParams(params: android.view.ViewGroup.LayoutParams?) {
        super.setLayoutParams(params)
        install()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        install()
    }

    fun install() {
        val lp = layoutParams as? CoordinatorLayout.LayoutParams ?: return
        val b = (lp.behavior as? com.google.android.material.sidesheet.SideSheetBehavior<*>)
            ?: com.google.android.material.sidesheet.SideSheetBehavior<MorphoSideSheet>().also { lp.behavior = it }
        b.isDraggable = draggable
        b.hideFriction = hideFriction
        b.state = initialState
    }
}

internal class SideSheetAdapter : ViewAdapter<MorphoSideSheet> {
    private val base = FrameLayoutAdapter()
    override fun createView(context: Context) = MorphoSideSheet(context)
    override fun applyAttributes(view: MorphoSideSheet, blueprint: ViewBlueprint) {
        base.applyAttributes(view, blueprint)
        view.initialState = when (blueprint.string(Attr.SHEET_STATE)?.trim()?.lowercase()) {
            "expanded" -> com.google.android.material.sidesheet.SideSheetBehavior.STATE_EXPANDED
            else -> com.google.android.material.sidesheet.SideSheetBehavior.STATE_HIDDEN
        }
        view.draggable = blueprint.flag(Attr.SIDE_DRAGGABLE) ?: true
        view.hideFriction = blueprint.floatOrNull(Attr.SIDE_HIDE_FRICTION)?.coerceIn(0f, 1f) ?: 0.1f
        view.install()
    }
    override fun reset(view: MorphoSideSheet) {
        base.reset(view); view.initialState = com.google.android.material.sidesheet.SideSheetBehavior.STATE_HIDDEN; view.draggable = true; view.hideFriction = 0.1f
    }
}
