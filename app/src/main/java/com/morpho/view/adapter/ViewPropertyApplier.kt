package com.morpho.view.adapter

import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.PackedAttributeArray

/**
 * Callback interface for type-specific attribute handling.
 * Adapters implement this to handle their own attrs within a single packed-array iteration.
 */
internal fun interface AttrHandler {
    /**
     * Called for each packed attr NOT handled by ViewPropertyApplier.
     * [packed] is the full packed array for direct O(1) access if needed.
     */
    fun handleAttr(view: View, attrId: Int, value: Int, packed: PackedAttributeArray)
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
internal object ViewPropertyApplier {

    @JvmStatic
    fun applyCommonAttributes(view: View, blueprint: ViewBlueprint): Boolean {
        val changed = applyAll(view, blueprint, null)
        applyLayoutTransition(view, blueprint)
        applyResourceBackedAttrs(view, blueprint)
        return changed
    }

    /** `layoutAnimation` (`@anim/name`) on ViewGroups and `shapeAppearance` (`@style/name`) on Material shapeable views. */
    private fun applyResourceBackedAttrs(view: View, blueprint: ViewBlueprint) {
        val ctx = view.context
        if (view is android.view.ViewGroup) {
            blueprint.string(Attr.LAYOUT_ANIMATION)?.let { ref ->
                val id = com.morpho.core.render.MorphoResources.idOf(ctx, ref, "anim")
                if (id != 0) view.layoutAnimation = android.view.animation.AnimationUtils.loadLayoutAnimation(ctx, id)
            }
        }
        if (view is com.google.android.material.shape.Shapeable) {
            blueprint.string(Attr.SHAPE_APPEARANCE)?.let { ref ->
                val id = com.morpho.core.render.MorphoResources.idOf(ctx, ref, "style")
                if (id != 0) view.shapeAppearanceModel = com.google.android.material.shape.ShapeAppearanceModel.builder(ctx, id, 0).build()
            }
        }
    }

    /** `animateLayoutChanges`: child add, remove and resize animate with the default LayoutTransition. */
    private fun applyLayoutTransition(view: View, blueprint: ViewBlueprint) {
        val group = view as? android.view.ViewGroup ?: return
        val on = blueprint.flag(Attr.ANIMATE_LAYOUT_CHANGES) ?: return
        if (on && group.layoutTransition == null) group.layoutTransition = android.animation.LayoutTransition()
        else if (!on && group.layoutTransition != null) group.layoutTransition = null
    }

    @JvmStatic
    fun applyCommonAttributesWithResult(view: View, blueprint: ViewBlueprint): ApplyResult {
        // Fallback: single-pass without handler
        return applyAllTracked(view, blueprint, null)
    }

    @JvmStatic
    fun applyDiffOnly(view: View, blueprint: ViewBlueprint, cached: ViewBlueprint?): ApplyResult {
        var updated = 0; var skipped = 0
        if (cached == null) {
            applyAll(view, blueprint, null)
            return ApplyResult.of(blueprint.getAttrCount(), 0, blueprint.getAttrCount())
        }
        val newPacked = blueprint.packedAttrs
        val oldPacked = cached.packedAttrs
        if (newPacked != null) {
            for (i in 0 until newPacked.size) {
                val key = newPacked.keyAt(i); val newVal = newPacked.rawValueAt(i)
                val oldVal = oldPacked?.getInt(key, 0) ?: 0
                if (newVal == oldVal) { skipped++; continue }
                when (key) {
                    Attr.VISIBILITY -> { view.visibility = newVal; updated++ }
                    Attr.ALPHA -> { view.alpha = Float.fromBits(newVal); updated++ }
                    Attr.BACKGROUND -> { view.setBackgroundColor(newVal); updated++ }
                    Attr.ELEVATION -> { view.elevation = Float.fromBits(newVal); updated++ }
                    Attr.LONG_CLICKABLE -> { view.isLongClickable = newVal == 1; updated++ }
                    Attr.FOCUSABLE -> { view.isFocusable = newVal == 1; updated++ }
                    Attr.FOREGROUND -> { val fg = view.foreground; if (fg !is ColorDrawable || fg.color != newVal) view.foreground = ColorDrawable(newVal); updated++ }
                    Attr.OVER_SCROLL_MODE -> { view.overScrollMode = newVal; updated++ }
                    Attr.FITS_SYSTEM_WINDOWS -> { view.fitsSystemWindows = newVal == 1; updated++ }
                    Attr.CLIP_TO_PADDING -> if (view is ViewGroup) { view.clipToPadding = newVal == 1; updated++ }
                    else -> skipped++
                }
            }
            val newPad = PaddingResolver.from(newPacked)
            val oldPad = PaddingResolver.from(oldPacked)
            if (newPad.resolvedLeft != oldPad.resolvedLeft || newPad.resolvedTop != oldPad.resolvedTop ||
                newPad.resolvedRight != oldPad.resolvedRight || newPad.resolvedBottom != oldPad.resolvedBottom
            ) { view.setPadding(newPad.resolvedLeft, newPad.resolvedTop, newPad.resolvedRight, newPad.resolvedBottom); updated++ }
        }
        return ApplyResult.of(updated, skipped, blueprint.getAttrCount())
    }

    /**
     * Core single-pass: handles all common attrs AND delegates type-specific to [handler].
     * ONE loop over packed.keys[] — zero extra iterations.
     */
    fun applyAll(view: View, blueprint: ViewBlueprint, handler: AttrHandler?): Boolean {
        var changed = false
        // A node whose attributes are all strings (for example only `tag`) has no packed array;
        // its string attributes must still be applied.
        val packed = blueprint.packedAttrs ?: run { applyStringAttrs(view, blueprint); return false }

        val padding = PaddingResolver()
        var margin = 0; var ml = 0; var mt = 0; var mr = 0; var mb = 0; var hasMarginSides = false

        for (i in 0 until packed.size) {
            val v = packed.rawValueAt(i)
            if (padding.accept(packed.keyAt(i), v)) continue
            when (packed.keyAt(i)) {
                // ── Common (1-27) ──────────────────────────
                Attr.VISIBILITY -> { if (view.visibility != v) { view.visibility = v; changed = true } }
                Attr.ALPHA -> { val f = Float.fromBits(v); if (view.alpha != f) { view.alpha = f; changed = true } }
                Attr.BACKGROUND -> {
                    val bg = view.background
                    if (bg !is ColorDrawable || bg.color != v) { view.setBackgroundColor(v); changed = true }
                }
                Attr.ENABLED -> { val b = v == 1; if (view.isEnabled != b) { view.isEnabled = b; changed = true } }
                Attr.CLICKABLE -> { val b = v == 1; if (view.isClickable != b) { view.isClickable = b; changed = true } }
                Attr.LONG_CLICKABLE -> { val b = v == 1; if (view.isLongClickable != b) { view.isLongClickable = b; changed = true } }
                Attr.FOCUSABLE -> { val b = v == 1; if (view.isFocusable != b) { view.isFocusable = b; changed = true } }
                Attr.FOCUSABLE_IN_TOUCH_MODE -> { val b = v == 1; if (view.isFocusableInTouchMode != b) { view.isFocusableInTouchMode = b; changed = true } }
                Attr.ELEVATION -> { val f = Float.fromBits(v); if (view.elevation != f) { view.elevation = f; changed = true } }
                Attr.FOREGROUND -> {
                    if (v != 0) {
                        val fg = view.foreground
                        if (fg !is ColorDrawable || fg.color != v) { view.foreground = ColorDrawable(v); changed = true }
                    } else if (view.foreground != null) { view.foreground = null; changed = true }
                }
                Attr.MIN_WIDTH -> { if (view.minimumWidth != v) { view.minimumWidth = v; changed = true } }
                Attr.MIN_HEIGHT -> { if (view.minimumHeight != v) { view.minimumHeight = v; changed = true } }
                Attr.OVER_SCROLL_MODE -> { if (view.overScrollMode != v) { view.overScrollMode = v; changed = true } }
                Attr.IMPORTANT_FOR_ACCESSIBILITY -> { if (view.importantForAccessibility != v) { view.importantForAccessibility = v; changed = true } }
                Attr.LAYER_TYPE -> { if (view.layerType != v) { view.setLayerType(v, null); changed = true } }
                Attr.FITS_SYSTEM_WINDOWS -> { val b = v == 1; if (view.fitsSystemWindows != b) { view.fitsSystemWindows = b; changed = true } }
                Attr.CLIP_TO_PADDING -> if (view is ViewGroup) { val b = v == 1; if (view.clipToPadding != b) { view.clipToPadding = b; changed = true } }
                // ── Transform (600-609) ──────────────────────
                Attr.TRANSLATION_X -> view.translationX = Float.fromBits(v)
                Attr.TRANSLATION_Y -> view.translationY = Float.fromBits(v)
                Attr.TRANSLATION_Z -> view.translationZ = Float.fromBits(v)
                Attr.SCALE_X -> view.scaleX = Float.fromBits(v)
                Attr.SCALE_Y -> view.scaleY = Float.fromBits(v)
                Attr.ROTATION -> view.rotation = Float.fromBits(v)
                Attr.ROTATION_X -> view.rotationX = Float.fromBits(v)
                Attr.ROTATION_Y -> view.rotationY = Float.fromBits(v)
                Attr.TRANSFORM_PIVOT_X -> view.pivotX = Float.fromBits(v)
                Attr.TRANSFORM_PIVOT_Y -> view.pivotY = Float.fromBits(v)
                // ── Accessibility (500-505) ──────────────────
                Attr.NEXT_FOCUS_DOWN -> view.nextFocusDownId = v
                Attr.NEXT_FOCUS_UP -> view.nextFocusUpId = v
                Attr.NEXT_FOCUS_LEFT -> view.nextFocusLeftId = v
                Attr.NEXT_FOCUS_RIGHT -> view.nextFocusRightId = v
                Attr.NEXT_FOCUS_FORWARD -> view.nextFocusForwardId = v
                // ── ViewGroup (700-703) ──────────────────────
                Attr.CLIP_CHILDREN -> if (view is ViewGroup) { val b = v == 1; if (view.clipChildren != b) { view.clipChildren = b; changed = true } }
                Attr.SPLIT_MOTION_EVENTS -> if (view is ViewGroup) { val b = v == 1; if (view.isMotionEventSplittingEnabled != b) { view.isMotionEventSplittingEnabled = b; changed = true } }
                // ── Widget (800) ─────────────────────────────
                Attr.CHECKED -> if (view is android.widget.Checkable) view.isChecked = v == 1
                // ── Layout margins (303-309) ─────────────────
                Attr.LAYOUT_MARGIN -> margin = v
                Attr.LAYOUT_MARGIN_LEFT -> { ml = v; hasMarginSides = true }
                Attr.LAYOUT_MARGIN_TOP -> { mt = v; hasMarginSides = true }
                Attr.LAYOUT_MARGIN_RIGHT -> { mr = v; hasMarginSides = true }
                Attr.LAYOUT_MARGIN_BOTTOM -> { mb = v; hasMarginSides = true }
                Attr.LAYOUT_MARGIN_START -> { ml = v; hasMarginSides = true }
                Attr.LAYOUT_MARGIN_END -> { mr = v; hasMarginSides = true }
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
            val fml = if (hasMarginSides) ml else margin
            val fmt = if (hasMarginSides) mt else margin
            val fmr = if (hasMarginSides) mr else margin
            val fmb = if (hasMarginSides) mb else margin
            val lp = view.layoutParams
            if (lp is ViewGroup.MarginLayoutParams) {
                if (fml != lp.leftMargin || fmt != lp.topMargin || fmr != lp.rightMargin || fmb != lp.bottomMargin) {
                    lp.leftMargin = fml; lp.topMargin = fmt; lp.rightMargin = fmr; lp.bottomMargin = fmb
                    view.requestLayout(); changed = true
                }
            }
        }

        applyStringAttrs(view, blueprint)

        return changed
    }

    /** String attrs (tag, transitionName, contentDescription) live in the typed store only. */
    private fun applyStringAttrs(view: View, blueprint: ViewBlueprint) {
        blueprint.typedAttrs?.let { typed ->
            if (typed.stringKeys.isNotEmpty()) {
                typed.getString(Attr.TRANSITION_NAME)?.let { view.transitionName = it }
                typed.getString(Attr.TAG)?.let { view.tag = it }
                typed.getString(Attr.CONTENT_DESCRIPTION)?.let { view.contentDescription = it }
            }
        }
    }

    /** Single-pass with tracking — same as applyAll but returns detailed counts. */
    private fun applyAllTracked(view: View, blueprint: ViewBlueprint, handler: AttrHandler?): ApplyResult {
        var updates = 0; var skipped = 0; val total = blueprint.getAttrCount()
        val packed = blueprint.packedAttrs

        // Get visibility and alpha from packed array if available (fast path), otherwise use typed attributes (no boxing)
        val vis = if (packed != null) packed.getInt(Attr.VISIBILITY, VISIBLE) else blueprint.typedAttrs?.getInt(Attr.VISIBILITY, VISIBLE) ?: blueprint.getIntAttr(Attr.VISIBILITY, VISIBLE)
        if (view.visibility != vis) { view.visibility = vis; updates++ } else skipped++
        val alpha = if (packed != null) packed.getFloat(Attr.ALPHA, 1f) else blueprint.typedAttrs?.getFloat(Attr.ALPHA, 1f) ?: blueprint.getFloatAttr(Attr.ALPHA, 1f)
        if (view.alpha != alpha) { view.alpha = alpha; updates++ } else skipped++

        if (packed != null) {
            val padding = PaddingResolver()
            for (i in 0 until packed.size) {
                val value = packed.rawValueAt(i)
                if (padding.accept(packed.keyAt(i), value)) continue
                when (packed.keyAt(i)) {
                    Attr.BACKGROUND -> { view.setBackgroundColor(value); updates++ }
                    Attr.ELEVATION -> { view.elevation = Float.fromBits(value); updates++ }
                    Attr.LONG_CLICKABLE -> { view.isLongClickable = value == 1; updates++ }
                    Attr.FOCUSABLE -> { view.isFocusable = value == 1; updates++ }
                    Attr.FOREGROUND -> {
                        val fg = view.foreground
                        if (fg !is ColorDrawable || fg.color != value) {
                            view.foreground = ColorDrawable(value)
                        }
                        updates++
                    }
                    Attr.OVER_SCROLL_MODE -> { view.overScrollMode = value; updates++ }
                    Attr.FITS_SYSTEM_WINDOWS -> { view.fitsSystemWindows = value == 1; updates++ }
                    Attr.CLIP_TO_PADDING -> if (view is ViewGroup) { view.clipToPadding = value == 1; updates++ }
                    else -> skipped++
                }
            }
            if (padding.applyTo(view)) updates++
        } else {
            // Use typed attributes directly to avoid boxing when possible
            val bgValue = blueprint.typedAttrs?.getInt(Attr.BACKGROUND) ?: blueprint.getIntAttr(Attr.BACKGROUND)
            if (blueprint.hasAttr(Attr.BACKGROUND)) { view.setBackgroundColor(bgValue); updates++ } else skipped++
        }
        return ApplyResult.of(updates, skipped, total)
    }
}

/** Inline value class — zero boxing overhead for ApplyResult. */
@JvmInline
internal value class ApplyResult(val packed: Long) {
    val updated: Int get() = (packed shr 32).toInt()
    val skipped: Int get() = packed.toInt()
    val total: Int get() = (packed shr 16).toInt() and 0xFFFF

    companion object {
        fun of(updated: Int, skipped: Int, total: Int): ApplyResult {
            return ApplyResult((updated.toLong() shl 32) or (total.toLong() shl 16) or (skipped.toLong() and 0xFFFFL))
        }
    }
}