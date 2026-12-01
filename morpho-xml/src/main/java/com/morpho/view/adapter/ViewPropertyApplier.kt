package com.morpho.view.adapter
import androidx.core.graphics.drawable.toDrawable

import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Callback interface for type-specific attribute handling.
 * Adapters implement this to handle their own attrs within a single packed-array iteration.
 */
@com.morpho.annot.MorphoInternalApi public fun interface AttrHandler {
    /**
     * Called for each packed attr NOT handled by ViewPropertyApplier.
     * [packed] is the full packed array for direct O(1) access if needed.
     */
    public fun handleAttr(
        view: View,
        attrId: Int,
        value: Int,
        packed: PackedAttributeArray,
    )
}

/**
 * Single-pass applier: processes ALL attrs (common + type-specific) in ONE iteration.
 *
 * This optimization eliminates the need for two separate passes over the attribute data:
 * 1. Traditional approach: First loop extracts common attributes, second loop delegates type-specific attributes to adapters
 * 2. Single-pass approach: One loop handles both common attributes (via when-switch) and delegates type-specific attributes to adapters
 *
 * Benefits:
 * - Eliminates redundant iteration over packed.keys[]
 * - Reduces branch prediction misses by keeping the loop body focused
 * - Improves instruction cache locality
 * - Enables better optimization by the JVM/JIT
 *
 * Instead of two separate loops (ViewPropertyApplier loop + adapter loop), this processes
 * everything in a single `for (i in keys.indices)` with a when-switch for common attrs
 * and a callback for type-specific attrs.
 */
@com.morpho.annot.MorphoInternalApi public object ViewPropertyApplier {
    @JvmStatic
    public fun applyCommonAttributes(
        view: View,
        blueprint: ViewBlueprint,
    ): Boolean {
        val changed = applyAll(view, blueprint, null)
        applyLayoutTransition(view, blueprint)
        applyResourceBackedAttrs(view, blueprint)
        return changed
    }

    /** `layoutAnimation` (`@anim/name`) on ViewGroups and `shapeAppearance` (`@style/name`) on Material shapeable views. */
    private fun applyResourceBackedAttrs(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        val ctx = view.context
        if (view is android.widget.AbsListView) {
            blueprint.string(Attr.LIST_TRANSCRIPT_MODE)?.let { m ->
                view.transcriptMode =
                    when (m.trim().lowercase().replace("_", "")) {
                        "normal" -> android.widget.AbsListView.TRANSCRIPT_MODE_NORMAL
                        "alwaysscroll" -> android.widget.AbsListView.TRANSCRIPT_MODE_ALWAYS_SCROLL
                        else -> android.widget.AbsListView.TRANSCRIPT_MODE_DISABLED
                    }
            }
        }
        blueprint.string(Attr.LAYOUT_DIRECTION)?.let { name ->
            val dir =
                when (name.trim().lowercase()) {
                    "rtl" -> View.LAYOUT_DIRECTION_RTL
                    "ltr" -> View.LAYOUT_DIRECTION_LTR
                    "locale" -> View.LAYOUT_DIRECTION_LOCALE
                    "inherit" -> View.LAYOUT_DIRECTION_INHERIT
                    else -> null
                }
            if (dir != null) view.layoutDirection = dir
        }
        if (view is android.widget.TextView) applyCompoundDrawables(view, blueprint)
        if (view is android.view.ViewGroup) {
            blueprint.string(Attr.LAYOUT_ANIMATION)?.let { ref ->
                val id =
                    com.morpho.core.render.MorphoResources
                        .idOf(ctx, ref, "anim")
                if (id != 0) {
                    view.layoutAnimation =
                        android.view.animation.AnimationUtils
                            .loadLayoutAnimation(ctx, id)
                }
            }
        }
    }

    /**
     * `drawableStart/End` follow the layout direction (they use the relative setter); `drawableLeft/Right`
     * are absolute. Start/End win when both a logical and an absolute drawable name the same side.
     */
    private fun applyCompoundDrawables(
        tv: android.widget.TextView,
        blueprint: ViewBlueprint,
    ) {
        val names =
            intArrayOf(
                Attr.DRAWABLE_START,
                Attr.DRAWABLE_END,
                Attr.DRAWABLE_LEFT,
                Attr.DRAWABLE_RIGHT,
                Attr.DRAWABLE_TOP,
                Attr.DRAWABLE_BOTTOM,
            )
        if (names.none { blueprint.string(it) != null }) return

        fun d(id: Int) =
            blueprint.string(id)?.let {
                com.morpho.core.render.MorphoResources
                    .drawable(tv.context, it)
            }
        val start = d(Attr.DRAWABLE_START)
        val end = d(Attr.DRAWABLE_END)
        val top = d(Attr.DRAWABLE_TOP)
        val bottom = d(Attr.DRAWABLE_BOTTOM)
        if (start != null || end != null) {
            tv.setCompoundDrawablesRelativeWithIntrinsicBounds(start, top, end, bottom)
        } else {
            tv.setCompoundDrawablesWithIntrinsicBounds(d(Attr.DRAWABLE_LEFT), top, d(Attr.DRAWABLE_RIGHT), bottom)
        }
    }

    /** `animateLayoutChanges`: child add, remove and resize animate with the default LayoutTransition. */
    private fun applyLayoutTransition(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        val group = view as? android.view.ViewGroup ?: return
        val on = blueprint.flag(Attr.ANIMATE_LAYOUT_CHANGES) ?: return
        if (on && group.layoutTransition == null) {
            group.layoutTransition = android.animation.LayoutTransition()
        } else if (!on && group.layoutTransition != null) {
            group.layoutTransition = null
        }
    }

    /**
     * Core single-pass: handles all common attrs AND delegates type-specific to [handler].
     * ONE loop over packed.keys[] — zero extra iterations.
     */
    public fun applyAll(
        view: View,
        blueprint: ViewBlueprint,
        handler: AttrHandler?,
    ): Boolean {
        val changed = applyAllAttrs(view, blueprint, handler)
        FamilyAttrs.apply(view, blueprint)
        return ShapeApplier.apply(view, blueprint) || changed
    }

    private fun applyAllAttrs(
        view: View,
        blueprint: ViewBlueprint,
        handler: AttrHandler?,
    ): Boolean {
        var changed = false
        // A node whose attributes are all strings (for example only `tag`) has no packed array;
        // its string attributes must still be applied.
        val packed =
            blueprint.packedAttrs ?: run {
                applyStringAttrs(view, blueprint)
                return false
            }

        val padding = PaddingResolver()
        var margin = 0
        // A side that was not named keeps the value of layout_margin (like Android), so these start unset.
        var ml = UNSET
        var mt = UNSET
        var mr = UNSET
        var mb = UNSET
        // Start and end margins are relative: they are applied as such, so an RTL parent mirrors them.
        var ms = UNSET
        var me = UNSET
        var hasMarginSides = false

        for (i in 0 until packed.size) {
            val v = packed.rawValueAt(i)
            val key = packed.keyAt(i)
            if (padding.accept(key, v)) continue
            when (key) {
                // ── Common (1-27) ──────────────────────────
                Attr.VISIBILITY -> {
                    if (view.visibility != v &&
                        !(view is android.view.ViewStub && view.parent !is android.view.ViewGroup)
                    ) {
                        view.visibility = v
                        changed = true
                    }
                }
                Attr.ALPHA -> {
                    val f = packed.floatValueAt(i)
                    if (view.alpha != f) {
                        view.alpha = f
                        changed = true
                    }
                }
                Attr.BACKGROUND -> {
                    val bg = view.background
                    if (bg !is ColorDrawable || bg.color != v) {
                        view.setBackgroundColor(v)
                        changed = true
                    }
                }
                Attr.ENABLED -> {
                    val b = v == 1
                    if (view.isEnabled != b) {
                        view.isEnabled = b
                        changed = true
                    }
                }
                Attr.CLICKABLE -> {
                    val b = v == 1
                    if (view.isClickable != b) {
                        view.isClickable = b
                        changed = true
                    }
                }
                Attr.LONG_CLICKABLE -> {
                    val b = v == 1
                    if (view.isLongClickable != b) {
                        view.isLongClickable = b
                        changed = true
                    }
                }
                Attr.FOCUSABLE -> {
                    val b = v == 1
                    if (view.isFocusable != b) {
                        view.isFocusable = b
                        changed = true
                    }
                }
                Attr.FOCUSABLE_IN_TOUCH_MODE -> {
                    val b =
                        v == 1
                    if (view.isFocusableInTouchMode != b) {
                        view.isFocusableInTouchMode = b
                        changed = true
                    }
                }
                Attr.ELEVATION -> {
                    val f = packed.floatValueAt(i)
                    if (view.elevation != f) {
                        view.elevation = f
                        changed = true
                    }
                }
                Attr.FOREGROUND -> {
                    if (v != 0) {
                        val fg = view.foreground
                        if (fg !is ColorDrawable || fg.color != v) {
                            view.foreground = v.toDrawable()
                            changed = true
                        }
                    } else if (view.foreground != null) {
                        view.foreground = null
                        changed = true
                    }
                }
                Attr.MIN_WIDTH -> {
                    if (view.minimumWidth != v) {
                        view.minimumWidth = v
                        changed = true
                    }
                }
                Attr.MIN_HEIGHT -> {
                    if (view.minimumHeight != v) {
                        view.minimumHeight = v
                        changed = true
                    }
                }
                Attr.OVER_SCROLL_MODE -> {
                    if (view.overScrollMode != v) {
                        view.overScrollMode = v
                        changed = true
                    }
                }
                Attr.IMPORTANT_FOR_ACCESSIBILITY -> {
                    if (view.importantForAccessibility !=
                        v
                    ) {
                        view.importantForAccessibility = v
                        changed = true
                    }
                }
                Attr.LAYER_TYPE -> {
                    if (view.layerType != v) {
                        view.setLayerType(v, null)
                        changed = true
                    }
                }
                Attr.FITS_SYSTEM_WINDOWS -> {
                    val b =
                        v == 1
                    if (view.fitsSystemWindows != b) {
                        view.fitsSystemWindows = b
                        changed = true
                    }
                }
                Attr.CLIP_TO_PADDING ->
                    if (view is ViewGroup) {
                        val b =
                            v == 1
                        if (view.clipToPadding != b) {
                            view.clipToPadding = b
                            changed = true
                        }
                    }
                Attr.KEEP_SCREEN_ON -> {
                    val b = v == 1
                    if (view.keepScreenOn != b) {
                        view.keepScreenOn = b
                        changed = true
                    }
                }
                Attr.SOUND_EFFECTS_ENABLED -> {
                    val b =
                        v == 1
                    if (view.isSoundEffectsEnabled != b) {
                        view.isSoundEffectsEnabled = b
                        changed = true
                    }
                }
                Attr.HAPTIC_FEEDBACK_ENABLED -> {
                    val b =
                        v == 1
                    if (view.isHapticFeedbackEnabled != b) {
                        view.isHapticFeedbackEnabled = b
                        changed = true
                    }
                }
                Attr.SCROLLBAR_FADE_DURATION -> {
                    view.scrollBarFadeDuration = v
                    changed = true
                }
                Attr.SCROLLBAR_STYLE -> {
                    view.scrollBarStyle = v
                    changed = true
                }
                Attr.DRAWABLE_PADDING -> {
                    (view as? android.widget.TextView)?.let {
                        if (it.compoundDrawablePadding !=
                            v
                        ) {
                            it.compoundDrawablePadding = v
                            changed = true
                        }
                    }
                }
                Attr.TEXT_DIRECTION -> {
                    if (view.textDirection != v) {
                        view.textDirection = v
                        changed = true
                    }
                }
                Attr.TEXT_ALIGNMENT -> {
                    if (view.textAlignment != v) {
                        view.textAlignment = v
                        changed = true
                    }
                }
                Attr.VERTICAL_SCROLLBAR_ENABLED -> {
                    val b =
                        v == 1
                    if (view.isVerticalScrollBarEnabled != b) {
                        view.isVerticalScrollBarEnabled = b
                        changed = true
                    }
                }
                Attr.HORIZONTAL_SCROLLBAR_ENABLED -> {
                    val b =
                        v == 1
                    if (view.isHorizontalScrollBarEnabled != b) {
                        view.isHorizontalScrollBarEnabled = b
                        changed = true
                    }
                }
                Attr.DESCENDANT_FOCUSABILITY ->
                    if (view is ViewGroup) {
                        view.descendantFocusability = v
                        changed = true
                    }
                Attr.JUSTIFICATION_MODE ->
                    if (view is android.widget.TextView &&
                        android.os.Build.VERSION.SDK_INT >= 26
                    ) {
                        view.justificationMode = v
                        changed = true
                    }
                // ── Transform (600-609) ──────────────────────
                Attr.TRANSLATION_X -> view.translationX = packed.floatValueAt(i)
                Attr.TRANSLATION_Y -> view.translationY = packed.floatValueAt(i)
                Attr.TRANSLATION_Z -> view.translationZ = packed.floatValueAt(i)
                Attr.SCALE_X -> view.scaleX = packed.floatValueAt(i)
                Attr.SCALE_Y -> view.scaleY = packed.floatValueAt(i)
                Attr.ROTATION -> view.rotation = packed.floatValueAt(i)
                Attr.ROTATION_X -> view.rotationX = packed.floatValueAt(i)
                Attr.ROTATION_Y -> view.rotationY = packed.floatValueAt(i)
                Attr.TRANSFORM_PIVOT_X -> view.pivotX = packed.floatValueAt(i)
                Attr.TRANSFORM_PIVOT_Y -> view.pivotY = packed.floatValueAt(i)
                // ── Accessibility (500-505) ──────────────────
                Attr.NEXT_FOCUS_DOWN -> view.nextFocusDownId = v
                Attr.NEXT_FOCUS_UP -> view.nextFocusUpId = v
                Attr.NEXT_FOCUS_LEFT -> view.nextFocusLeftId = v
                Attr.NEXT_FOCUS_RIGHT -> view.nextFocusRightId = v
                Attr.NEXT_FOCUS_FORWARD -> view.nextFocusForwardId = v
                // ── ViewGroup (700-703) ──────────────────────
                Attr.CLIP_CHILDREN ->
                    if (view is ViewGroup) {
                        val b =
                            v == 1
                        if (view.clipChildren != b) {
                            view.clipChildren = b
                            changed = true
                        }
                    }
                Attr.SPLIT_MOTION_EVENTS ->
                    if (view is ViewGroup) {
                        val b =
                            v == 1
                        if (view.isMotionEventSplittingEnabled != b) {
                            view.isMotionEventSplittingEnabled = b
                            changed = true
                        }
                    }
                // ── Widget (800) ─────────────────────────────
                Attr.CHECKED -> if (view is android.widget.Checkable) view.isChecked = v == 1
                // ── Layout margins (303-309) ─────────────────
                Attr.LAYOUT_MARGIN -> margin = v
                Attr.LAYOUT_MARGIN_LEFT -> {
                    ml = v
                    hasMarginSides = true
                }
                Attr.LAYOUT_MARGIN_TOP -> {
                    mt = v
                    hasMarginSides = true
                }
                Attr.LAYOUT_MARGIN_RIGHT -> {
                    mr = v
                    hasMarginSides = true
                }
                Attr.LAYOUT_MARGIN_BOTTOM -> {
                    mb = v
                    hasMarginSides = true
                }
                Attr.LAYOUT_MARGIN_START -> ms = v
                Attr.LAYOUT_MARGIN_END -> me = v
                // ── Delegate to adapter ──────────────────────
                else -> handler?.handleAttr(view, packed.keyAt(i), v, packed)
            }
        }

        // Deferred padding
        // Apply padding changes after the main loop to avoid multiple setPadding calls
        // which can trigger unnecessary layout passes
        if (padding.applyTo(view)) changed = true

        // Deferred margins
        // Apply margin changes after the main loop to avoid multiple layout requests
        // which can trigger unnecessary layout passes
        if (hasMarginSides || margin != 0) {
            val fml = if (ml != UNSET) ml else margin
            val fmt = if (mt != UNSET) mt else margin
            val fmr = if (mr != UNSET) mr else margin
            val fmb = if (mb != UNSET) mb else margin
            val lp = view.layoutParams
            if (lp is ViewGroup.MarginLayoutParams) {
                if (fml != lp.leftMargin || fmt != lp.topMargin || fmr != lp.rightMargin || fmb != lp.bottomMargin) {
                    lp.leftMargin = fml
                    lp.topMargin = fmt
                    lp.rightMargin = fmr
                    lp.bottomMargin = fmb
                    view.requestLayout()
                    changed = true
                }
            }
        }

        // Relative margins go through the start/end setters, so a right-to-left parent puts them on the other side.
        if (ms != UNSET || me != UNSET) {
            val lp = view.layoutParams
            if (lp is ViewGroup.MarginLayoutParams) {
                val sameStart = ms == UNSET || lp.marginStart == ms
                val sameEnd = me == UNSET || lp.marginEnd == me
                if (!sameStart || !sameEnd) {
                    if (!sameStart) lp.marginStart = ms
                    if (!sameEnd) lp.marginEnd = me
                    view.requestLayout()
                    changed = true
                }
            }
        }

        applyStringAttrs(view, blueprint)

        return changed
    }

    /** String attrs (tag, transitionName, contentDescription) live in the typed store only. */
    private fun applyStringAttrs(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        blueprint.typedAttrs?.let { typed ->
            if (typed.stringKeys.isNotEmpty()) {
                typed.getString(Attr.TRANSITION_NAME)?.let { view.transitionName = it }
                typed.getString(Attr.TAG)?.let { view.tag = it }
                typed.getString(Attr.CONTENT_DESCRIPTION)?.let { view.contentDescription = it }
            }
        }
    }
}

private const val UNSET = Int.MIN_VALUE
