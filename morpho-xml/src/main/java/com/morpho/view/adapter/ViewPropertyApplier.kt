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
        val scratch = ApplyScratch()
        // The base table is a direct-indexed array: applying an attribute is one index and a call.
        val rows = baseRows()

        for (i in 0 until packed.size) {
            val v = packed.rawValueAt(i)
            val key = packed.keyAt(i)
            if (padding.accept(key, v)) continue
            val row = if (key < rows.size) rows[key] else null
            if (row != null) {
                if (row.apply(view, v, packed, i, scratch)) changed = true
            } else {
                handler?.handleAttr(view, key, v, packed)
            }
        }

        // Deferred padding
        // Apply padding changes after the main loop to avoid multiple setPadding calls
        // which can trigger unnecessary layout passes
        if (padding.applyTo(view)) changed = true

        // Deferred margins
        // Apply margin changes after the main loop to avoid multiple layout requests
        // which can trigger unnecessary layout passes
        if (scratch.hasMarginSides || scratch.margin != 0) {
            val fml = if (scratch.ml != UNSET) scratch.ml else scratch.margin
            val fmt = if (scratch.mt != UNSET) scratch.mt else scratch.margin
            val fmr = if (scratch.mr != UNSET) scratch.mr else scratch.margin
            val fmb = if (scratch.mb != UNSET) scratch.mb else scratch.margin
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
        if (scratch.ms != UNSET || scratch.me != UNSET) {
            val lp = view.layoutParams
            if (lp is ViewGroup.MarginLayoutParams) {
                val sameStart = scratch.ms == UNSET || lp.marginStart == scratch.ms
                val sameEnd = scratch.me == UNSET || lp.marginEnd == scratch.me
                if (!sameStart || !sameEnd) {
                    if (!sameStart) lp.marginStart = scratch.ms
                    if (!sameEnd) lp.marginEnd = scratch.me
                    view.requestLayout()
                    changed = true
                }
            }
        }

        applyStringAttrs(view, blueprint)

        return changed
    }

    /**
     * The base attribute table, indexed directly by attribute id: applying an attribute is one
     * array index and a call, with no switch dispatch. Built on first use and cached; a racing
     * second build writes the same content, so the fast path is a single volatile read, no lock.
     */
    @Volatile private var baseRowsCache: Array<BaseAttrRow?>? = null

    private fun baseRows(): Array<BaseAttrRow?> {
        baseRowsCache?.let { return it }
        val rows = buildBaseRows()
        baseRowsCache = rows
        return rows
    }

    private fun buildBaseRows(): Array<BaseAttrRow?> {
        val rows = arrayOfNulls<BaseAttrRow>(BASE_TABLE_SIZE)
        rows[Attr.VISIBILITY] = BaseAttrRow { view, v, _, _, _ ->
            if (view.visibility != v &&
                !(view is android.view.ViewStub && view.parent !is android.view.ViewGroup)
            ) {
                view.visibility = v
                true
            } else {
                false
            }
        }
        rows[Attr.ALPHA] = BaseAttrRow { view, _, p, i, _ ->
            val f = p.floatValueAt(i)
            if (view.alpha != f) {
                view.alpha = f
                true
            } else {
                false
            }
        }
        rows[Attr.BACKGROUND] = BaseAttrRow { view, v, _, _, _ ->
            val bg = view.background
            if (bg !is ColorDrawable || bg.color != v) {
                view.setBackgroundColor(v)
                true
            } else {
                false
            }
        }
        rows[Attr.ENABLED] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isEnabled != b) {
                view.isEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.CLICKABLE] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isClickable != b) {
                view.isClickable = b
                true
            } else {
                false
            }
        }
        rows[Attr.LONG_CLICKABLE] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isLongClickable != b) {
                view.isLongClickable = b
                true
            } else {
                false
            }
        }
        rows[Attr.FOCUSABLE] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isFocusable != b) {
                view.isFocusable = b
                true
            } else {
                false
            }
        }
        rows[Attr.FOCUSABLE_IN_TOUCH_MODE] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isFocusableInTouchMode != b) {
                view.isFocusableInTouchMode = b
                true
            } else {
                false
            }
        }
        rows[Attr.ELEVATION] = BaseAttrRow { view, _, p, i, _ ->
            val f = p.floatValueAt(i)
            if (view.elevation != f) {
                view.elevation = f
                true
            } else {
                false
            }
        }
        rows[Attr.FOREGROUND] = BaseAttrRow { view, v, _, _, _ ->
            if (v != 0) {
                val fg = view.foreground
                if (fg !is ColorDrawable || fg.color != v) {
                    view.foreground = v.toDrawable()
                    true
                } else {
                    false
                }
            } else if (view.foreground != null) {
                view.foreground = null
                true
            } else {
                false
            }
        }
        rows[Attr.MIN_WIDTH] = BaseAttrRow { view, v, _, _, _ ->
            if (view.minimumWidth != v) {
                view.minimumWidth = v
                true
            } else {
                false
            }
        }
        rows[Attr.MIN_HEIGHT] = BaseAttrRow { view, v, _, _, _ ->
            if (view.minimumHeight != v) {
                view.minimumHeight = v
                true
            } else {
                false
            }
        }
        rows[Attr.OVER_SCROLL_MODE] = BaseAttrRow { view, v, _, _, _ ->
            if (view.overScrollMode != v) {
                view.overScrollMode = v
                true
            } else {
                false
            }
        }
        rows[Attr.IMPORTANT_FOR_ACCESSIBILITY] = BaseAttrRow { view, v, _, _, _ ->
            if (view.importantForAccessibility != v) {
                view.importantForAccessibility = v
                true
            } else {
                false
            }
        }
        rows[Attr.LAYER_TYPE] = BaseAttrRow { view, v, _, _, _ ->
            if (view.layerType != v) {
                view.setLayerType(v, null)
                true
            } else {
                false
            }
        }
        rows[Attr.FITS_SYSTEM_WINDOWS] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.fitsSystemWindows != b) {
                view.fitsSystemWindows = b
                true
            } else {
                false
            }
        }
        rows[Attr.CLIP_TO_PADDING] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view is ViewGroup && view.clipToPadding != b) {
                view.clipToPadding = b
                true
            } else {
                false
            }
        }
        rows[Attr.KEEP_SCREEN_ON] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.keepScreenOn != b) {
                view.keepScreenOn = b
                true
            } else {
                false
            }
        }
        rows[Attr.SOUND_EFFECTS_ENABLED] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isSoundEffectsEnabled != b) {
                view.isSoundEffectsEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.HAPTIC_FEEDBACK_ENABLED] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isHapticFeedbackEnabled != b) {
                view.isHapticFeedbackEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.SCROLLBAR_FADE_DURATION] = BaseAttrRow { view, v, _, _, _ ->
            view.scrollBarFadeDuration = v
            true
        }
        rows[Attr.SCROLLBAR_STYLE] = BaseAttrRow { view, v, _, _, _ ->
            view.scrollBarStyle = v
            true
        }
        rows[Attr.DRAWABLE_PADDING] = BaseAttrRow { view, v, _, _, _ ->
            val tv = view as? android.widget.TextView
            if (tv != null && tv.compoundDrawablePadding != v) {
                tv.compoundDrawablePadding = v
                true
            } else {
                false
            }
        }
        rows[Attr.TEXT_DIRECTION] = BaseAttrRow { view, v, _, _, _ ->
            if (view.textDirection != v) {
                view.textDirection = v
                true
            } else {
                false
            }
        }
        rows[Attr.TEXT_ALIGNMENT] = BaseAttrRow { view, v, _, _, _ ->
            if (view.textAlignment != v) {
                view.textAlignment = v
                true
            } else {
                false
            }
        }
        rows[Attr.VERTICAL_SCROLLBAR_ENABLED] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isVerticalScrollBarEnabled != b) {
                view.isVerticalScrollBarEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.HORIZONTAL_SCROLLBAR_ENABLED] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view.isHorizontalScrollBarEnabled != b) {
                view.isHorizontalScrollBarEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.DESCENDANT_FOCUSABILITY] = BaseAttrRow { view, v, _, _, _ ->
            if (view is ViewGroup) {
                view.descendantFocusability = v
            }
            false
        }
        rows[Attr.JUSTIFICATION_MODE] = BaseAttrRow { view, v, _, _, _ ->
            if (view is android.widget.TextView && android.os.Build.VERSION.SDK_INT >= 26) {
                view.justificationMode = v
            }
            false
        }
        rows[Attr.TRANSLATION_X] = BaseAttrRow { view, _, p, i, _ -> view.translationX = p.floatValueAt(i); false }
        rows[Attr.TRANSLATION_Y] = BaseAttrRow { view, _, p, i, _ -> view.translationY = p.floatValueAt(i); false }
        rows[Attr.TRANSLATION_Z] = BaseAttrRow { view, _, p, i, _ -> view.translationZ = p.floatValueAt(i); false }
        rows[Attr.SCALE_X] = BaseAttrRow { view, _, p, i, _ -> view.scaleX = p.floatValueAt(i); false }
        rows[Attr.SCALE_Y] = BaseAttrRow { view, _, p, i, _ -> view.scaleY = p.floatValueAt(i); false }
        rows[Attr.ROTATION] = BaseAttrRow { view, _, p, i, _ -> view.rotation = p.floatValueAt(i); false }
        rows[Attr.ROTATION_X] = BaseAttrRow { view, _, p, i, _ -> view.rotationX = p.floatValueAt(i); false }
        rows[Attr.ROTATION_Y] = BaseAttrRow { view, _, p, i, _ -> view.rotationY = p.floatValueAt(i); false }
        rows[Attr.TRANSFORM_PIVOT_X] = BaseAttrRow { view, _, p, i, _ -> view.pivotX = p.floatValueAt(i); false }
        rows[Attr.TRANSFORM_PIVOT_Y] = BaseAttrRow { view, _, p, i, _ -> view.pivotY = p.floatValueAt(i); false }
        rows[Attr.NEXT_FOCUS_DOWN] = BaseAttrRow { view, v, _, _, _ -> view.nextFocusDownId = v; false }
        rows[Attr.NEXT_FOCUS_UP] = BaseAttrRow { view, v, _, _, _ -> view.nextFocusUpId = v; false }
        rows[Attr.NEXT_FOCUS_LEFT] = BaseAttrRow { view, v, _, _, _ -> view.nextFocusLeftId = v; false }
        rows[Attr.NEXT_FOCUS_RIGHT] = BaseAttrRow { view, v, _, _, _ -> view.nextFocusRightId = v; false }
        rows[Attr.NEXT_FOCUS_FORWARD] = BaseAttrRow { view, v, _, _, _ -> view.nextFocusForwardId = v; false }
        rows[Attr.CLIP_CHILDREN] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view is ViewGroup && view.clipChildren != b) {
                view.clipChildren = b
                true
            } else {
                false
            }
        }
        rows[Attr.SPLIT_MOTION_EVENTS] = BaseAttrRow { view, v, _, _, _ ->
            val b = v == 1
            if (view is ViewGroup && view.isMotionEventSplittingEnabled != b) {
                view.isMotionEventSplittingEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.CHECKED] = BaseAttrRow { view, v, _, _, _ ->
            if (view is android.widget.Checkable) view.isChecked = v == 1
            false
        }
        // Margins accumulate and apply once after the loop, so a view gets one layout request.
        rows[Attr.LAYOUT_MARGIN] = BaseAttrRow { _, v, _, _, s -> s.margin = v; false }
        rows[Attr.LAYOUT_MARGIN_LEFT] = BaseAttrRow { _, v, _, _, s -> s.ml = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_TOP] = BaseAttrRow { _, v, _, _, s -> s.mt = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_RIGHT] = BaseAttrRow { _, v, _, _, s -> s.mr = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_BOTTOM] = BaseAttrRow { _, v, _, _, s -> s.mb = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_START] = BaseAttrRow { _, v, _, _, s -> s.ms = v; false }
        rows[Attr.LAYOUT_MARGIN_END] = BaseAttrRow { _, v, _, _, s -> s.me = v; false }
        return rows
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

/** One past the highest attribute id; the base table is direct-indexed, so it covers the whole id space. */
private const val BASE_TABLE_SIZE = 2048

/** Mutable per-apply state the deferred handlers (margins) write into; one allocation per inflate pass. */
@com.morpho.annot.MorphoInternalApi public class ApplyScratch {
    public var margin: Int = 0
    public var ml: Int = UNSET
    public var mt: Int = UNSET
    public var mr: Int = UNSET
    public var mb: Int = UNSET
    public var ms: Int = UNSET
    public var me: Int = UNSET
    public var hasMarginSides: Boolean = false
}

/**
 * One base-table entry: applies the attribute at packed [index] to [view], returning whether the
 * view visibly changed. [raw] is the stored bits at that index (int attrs read it directly).
 */
@com.morpho.annot.MorphoInternalApi public fun interface BaseAttrRow {
    public fun apply(
        view: View,
        raw: Int,
        packed: com.morpho.core.parser.PackedAttributeArray,
        index: Int,
        scratch: ApplyScratch,
    ): Boolean
}

