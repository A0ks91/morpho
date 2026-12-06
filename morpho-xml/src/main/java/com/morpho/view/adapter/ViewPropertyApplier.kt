package com.morpho.view.adapter
import androidx.core.graphics.drawable.toDrawable

import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/**
 * Callback interface for type-specific attribute handling.
 * Adapters implement this to handle their own attrs within a single packed-array iteration.
 */
@com.morpho.annot.MorphoInternalApi public fun interface AttrHandler {
    /**
     * Called for each attribute NOT handled by ViewPropertyApplier. [raw] is the attribute's packed pair, so an
     * adapter that needs another type reads it off [raw] rather than reaching into a store.
     */
    public fun handleAttr(
        view: View,
        attrId: Int,
        value: Int,
        raw: Long,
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
        frame: ViewFrame,
    ): Boolean {
        val changed = applyAll(view, frame, null)
        if (frame is ViewBlueprint) {
            applyLayoutTransition(view, frame)
            applyResourceBackedAttrs(view, frame)
        }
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

    @JvmStatic
    public fun applyAll(
        view: View,
        frame: ViewFrame,
        handler: AttrHandler?,
    ): Boolean {
        val changed = applyAllAttrs(view, frame, handler)
        if (frame is ViewBlueprint) {
            FamilyAttrs.apply(view, frame)
            return ShapeApplier.apply(view, frame) || changed
        }
        return changed
    }

    /**
     * One pass over the node's attributes, whichever shape it arrived in. A compiled node has a packed array; a node
     * read from a plan has the store. Both hand every row the same thing - a key and the value's packed pair - so
     * there is one row table and one order of application, and the packed path is the same loop it always was.
     */
    private fun applyAllAttrs(
        view: View,
        frame: ViewFrame,
        handler: AttrHandler?,
    ): Boolean {
        var changed = false
        val padding = PaddingResolver()
        val scratch = ApplyScratch()
        // The base table is a direct-indexed array: applying an attribute is one index and a call.
        val rows = baseRows()

        val packed = (frame as? ViewBlueprint)?.packedAttrs
        if (packed != null) {
            for (i in 0 until packed.size) {
                val raw = packed.pairs[i]
                val key = packed.keyAt(i)
                if (padding.accept(key, raw.toInt())) continue
                val row = if (key < rows.size) rows[key] else null
                if (row != null) {
                    if (row.apply(view, key, raw, scratch)) changed = true
                } else {
                    handler?.handleAttr(view, key, raw.toInt(), raw)
                }
            }
            changed = finishDeferred(view, padding, scratch, changed)
            applyStringAttrs(view, frame)
            return changed
        }

        val keys = frame.attrKeys()
        for (i in keys.indices) {
            val key = keys[i]
            val value = frame.attrValue(key)
            // Strings (tag, transitionName, contentDescription) go through the setters applyStringAttrs knows.
            if (value is String) continue
            val raw = PackedAttributeArray.packNumber(key, value) ?: continue
            if (padding.accept(key, raw.toInt())) continue
            val row = if (key < rows.size) rows[key] else null
            if (row != null) {
                if (row.apply(view, key, raw, scratch)) changed = true
            } else {
                handler?.handleAttr(view, key, raw.toInt(), raw)
            }
        }
        changed = finishDeferred(view, padding, scratch, changed)
        applyStringAttrs(view, frame)
        return changed
    }

    /**
     * Deferred padding and margins, once per pass: applying them inside the loop would call setPadding and
     * requestLayout several times per node instead of once.
     */
    private fun finishDeferred(
        view: View,
        padding: PaddingResolver,
        scratch: ApplyScratch,
        changedIn: Boolean,
    ): Boolean {
        var changed = changedIn
        if (padding.applyTo(view)) changed = true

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
        return changed
    }

    /** String attrs (tag, transitionName, contentDescription) live in the typed store or the one store. */
    private fun applyStringAttrs(
        view: View,
        frame: ViewFrame,
    ) {
        frame.getStringAttr(Attr.TRANSITION_NAME)?.let { view.transitionName = it }
        frame.getStringAttr(Attr.TAG)?.let { view.tag = it }
        frame.getStringAttr(Attr.CONTENT_DESCRIPTION)?.let { view.contentDescription = it }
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

    /** One boolean property row: the many isX/setX rows share this guard-then-set body. */
    private fun boolRow(
        get: (View) -> Boolean,
        set: (View, Boolean) -> Unit,
    ): BaseAttrRow =
        BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val b = v == 1
            if (get(view) != b) {
                set(view, b)
                true
            } else {
                false
            }
        }

    private fun buildBaseRows(): Array<BaseAttrRow?> {
        val rows = arrayOfNulls<BaseAttrRow>(BASE_TABLE_SIZE)
        rows[Attr.VISIBILITY] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.visibility != v &&
                !(view is android.view.ViewStub && view.parent !is android.view.ViewGroup)
            ) {
                view.visibility = v
                true
            } else {
                false
            }
        }
        rows[Attr.ALPHA] = BaseAttrRow { view, _, r, _ ->
            val f = PackedAttributeArray.floatOf(r)
            if (view.alpha != f) {
                view.alpha = f
                true
            } else {
                false
            }
        }
        rows[Attr.BACKGROUND] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val bg = view.background
            if (bg !is ColorDrawable || bg.color != v) {
                view.setBackgroundColor(v)
                true
            } else {
                false
            }
        }
        rows[Attr.ENABLED] = boolRow({ it.isEnabled }, { view, b -> view.isEnabled = b })
        rows[Attr.CLICKABLE] = boolRow({ it.isClickable }, { view, b -> view.isClickable = b })
        rows[Attr.LONG_CLICKABLE] = boolRow({ it.isLongClickable }, { view, b -> view.isLongClickable = b })
        rows[Attr.FOCUSABLE] = boolRow({ it.isFocusable }, { view, b -> view.isFocusable = b })
        rows[Attr.FOCUSABLE_IN_TOUCH_MODE] = boolRow({ it.isFocusableInTouchMode }, { view, b -> view.isFocusableInTouchMode = b })
        rows[Attr.ELEVATION] = BaseAttrRow { view, _, r, _ ->
            val f = PackedAttributeArray.floatOf(r)
            if (view.elevation != f) {
                view.elevation = f
                true
            } else {
                false
            }
        }
        rows[Attr.FOREGROUND] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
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
        rows[Attr.MIN_WIDTH] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.minimumWidth != v) {
                view.minimumWidth = v
                true
            } else {
                false
            }
        }
        rows[Attr.MIN_HEIGHT] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.minimumHeight != v) {
                view.minimumHeight = v
                true
            } else {
                false
            }
        }
        rows[Attr.OVER_SCROLL_MODE] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.overScrollMode != v) {
                view.overScrollMode = v
                true
            } else {
                false
            }
        }
        rows[Attr.IMPORTANT_FOR_ACCESSIBILITY] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.importantForAccessibility != v) {
                view.importantForAccessibility = v
                true
            } else {
                false
            }
        }
        rows[Attr.LAYER_TYPE] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.layerType != v) {
                view.setLayerType(v, null)
                true
            } else {
                false
            }
        }
        rows[Attr.FITS_SYSTEM_WINDOWS] = boolRow({ it.fitsSystemWindows }, { view, b -> view.fitsSystemWindows = b })
        rows[Attr.CLIP_TO_PADDING] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val b = v == 1
            if (view is ViewGroup && view.clipToPadding != b) {
                view.clipToPadding = b
                true
            } else {
                false
            }
        }
        rows[Attr.KEEP_SCREEN_ON] = boolRow({ it.keepScreenOn }, { view, b -> view.keepScreenOn = b })
        rows[Attr.SOUND_EFFECTS_ENABLED] = boolRow({ it.isSoundEffectsEnabled }, { view, b -> view.isSoundEffectsEnabled = b })
        rows[Attr.HAPTIC_FEEDBACK_ENABLED] = boolRow({ it.isHapticFeedbackEnabled }, { view, b -> view.isHapticFeedbackEnabled = b })
        rows[Attr.SCROLLBAR_FADE_DURATION] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            view.scrollBarFadeDuration = v
            true
        }
        rows[Attr.SCROLLBAR_STYLE] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            view.scrollBarStyle = v
            true
        }
        rows[Attr.DRAWABLE_PADDING] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val tv = view as? android.widget.TextView
            if (tv != null && tv.compoundDrawablePadding != v) {
                tv.compoundDrawablePadding = v
                true
            } else {
                false
            }
        }
        rows[Attr.TEXT_DIRECTION] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.textDirection != v) {
                view.textDirection = v
                true
            } else {
                false
            }
        }
        rows[Attr.TEXT_ALIGNMENT] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view.textAlignment != v) {
                view.textAlignment = v
                true
            } else {
                false
            }
        }
        rows[Attr.VERTICAL_SCROLLBAR_ENABLED] = boolRow({ it.isVerticalScrollBarEnabled }, { view, b -> view.isVerticalScrollBarEnabled = b })
        rows[Attr.HORIZONTAL_SCROLLBAR_ENABLED] = boolRow({ it.isHorizontalScrollBarEnabled }, { view, b -> view.isHorizontalScrollBarEnabled = b })
        rows[Attr.DESCENDANT_FOCUSABILITY] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view is ViewGroup) {
                view.descendantFocusability = v
            }
            false
        }
        rows[Attr.JUSTIFICATION_MODE] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view is android.widget.TextView && android.os.Build.VERSION.SDK_INT >= 26) {
                view.justificationMode = v
            }
            false
        }
        rows[Attr.TRANSLATION_X] = BaseAttrRow { view, _, r, _ -> view.translationX = PackedAttributeArray.floatOf(r); false }
        rows[Attr.TRANSLATION_Y] = BaseAttrRow { view, _, r, _ -> view.translationY = PackedAttributeArray.floatOf(r); false }
        rows[Attr.TRANSLATION_Z] = BaseAttrRow { view, _, r, _ -> view.translationZ = PackedAttributeArray.floatOf(r); false }
        rows[Attr.SCALE_X] = BaseAttrRow { view, _, r, _ -> view.scaleX = PackedAttributeArray.floatOf(r); false }
        rows[Attr.SCALE_Y] = BaseAttrRow { view, _, r, _ -> view.scaleY = PackedAttributeArray.floatOf(r); false }
        rows[Attr.ROTATION] = BaseAttrRow { view, _, r, _ -> view.rotation = PackedAttributeArray.floatOf(r); false }
        rows[Attr.ROTATION_X] = BaseAttrRow { view, _, r, _ -> view.rotationX = PackedAttributeArray.floatOf(r); false }
        rows[Attr.ROTATION_Y] = BaseAttrRow { view, _, r, _ -> view.rotationY = PackedAttributeArray.floatOf(r); false }
        rows[Attr.TRANSFORM_PIVOT_X] = BaseAttrRow { view, _, r, _ -> view.pivotX = PackedAttributeArray.floatOf(r); false }
        rows[Attr.TRANSFORM_PIVOT_Y] = BaseAttrRow { view, _, r, _ -> view.pivotY = PackedAttributeArray.floatOf(r); false }
        rows[Attr.NEXT_FOCUS_DOWN] = BaseAttrRow { view, _, r, _ -> val v = r.toInt(); view.nextFocusDownId = v; false }
        rows[Attr.NEXT_FOCUS_UP] = BaseAttrRow { view, _, r, _ -> val v = r.toInt(); view.nextFocusUpId = v; false }
        rows[Attr.NEXT_FOCUS_LEFT] = BaseAttrRow { view, _, r, _ -> val v = r.toInt(); view.nextFocusLeftId = v; false }
        rows[Attr.NEXT_FOCUS_RIGHT] = BaseAttrRow { view, _, r, _ -> val v = r.toInt(); view.nextFocusRightId = v; false }
        rows[Attr.NEXT_FOCUS_FORWARD] = BaseAttrRow { view, _, r, _ -> val v = r.toInt(); view.nextFocusForwardId = v; false }
        rows[Attr.CLIP_CHILDREN] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val b = v == 1
            if (view is ViewGroup && view.clipChildren != b) {
                view.clipChildren = b
                true
            } else {
                false
            }
        }
        rows[Attr.SPLIT_MOTION_EVENTS] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            val b = v == 1
            if (view is ViewGroup && view.isMotionEventSplittingEnabled != b) {
                view.isMotionEventSplittingEnabled = b
                true
            } else {
                false
            }
        }
        rows[Attr.CHECKED] = BaseAttrRow { view, _, r, _ -> val v = r.toInt();
            if (view is android.widget.Checkable) view.isChecked = v == 1
            false
        }
        // Margins accumulate and apply once after the loop, so a view gets one layout request.
        rows[Attr.LAYOUT_MARGIN] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.margin = v; false }
        rows[Attr.LAYOUT_MARGIN_LEFT] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.ml = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_TOP] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.mt = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_RIGHT] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.mr = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_BOTTOM] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.mb = v; s.hasMarginSides = true; false }
        rows[Attr.LAYOUT_MARGIN_START] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.ms = v; false }
        rows[Attr.LAYOUT_MARGIN_END] = BaseAttrRow { _, _, r, s -> val v = r.toInt(); s.me = v; false }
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
/**
 * One attribute row: it is handed the key and the value's packed pair, never a store or an array to look the value
 * up in. Both routes - a compiled node's packed array and a plan node's store - hand it exactly this.
 */
@com.morpho.annot.MorphoInternalApi public fun interface BaseAttrRow {
    public fun apply(
        view: View,
        key: Int,
        raw: Long,
        scratch: ApplyScratch,
    ): Boolean
}

