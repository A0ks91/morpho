package com.morpho.view.adapter

import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.view.View
import android.widget.CompoundButton
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigation.NavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.progressindicator.BaseProgressIndicator
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import java.util.concurrent.ConcurrentHashMap

/**
 * Rare AppCompat and Material attributes, one table. Each row names the attr, the view class it applies to, how to parse
 * the value, and the view's own getter and setter. The getter lets a pooled view go back to its original value on reset,
 * so nothing leaks between screens. A bad value or a setter that throws is skipped, never thrown.
 */
internal class FamilyAttr<V : View, T : Any>(
    val attrId: Int,
    val type: Class<V>,
    private val parse: (ViewBlueprint, Int) -> T?,
    private val get: (V) -> T?,
    private val set: (V, T) -> Unit
) {
    @Suppress("UNCHECKED_CAST")
    fun applyTo(view: View, bp: ViewBlueprint, originals: HashMap<Int, Any?>) {
        val v = view as V
        val value = parse(bp, attrId) ?: return
        if (!originals.containsKey(attrId)) originals[attrId] = get(v)
        set(v, value)
    }

    @Suppress("UNCHECKED_CAST")
    fun restore(view: View, original: Any?) {
        if (original != null) set(view as V, original as T)
    }
}

internal object FamilyAttrs {
    private const val TAG_KEY = 0x7A0B1C31

    private fun mode(bp: ViewBlueprint, id: Int): PorterDuff.Mode? = when (bp.string(id)?.trim()?.lowercase()?.replace("_", "")) {
        "srcover" -> PorterDuff.Mode.SRC_OVER; "srcin" -> PorterDuff.Mode.SRC_IN; "srcatop" -> PorterDuff.Mode.SRC_ATOP
        "multiply" -> PorterDuff.Mode.MULTIPLY; "screen" -> PorterDuff.Mode.SCREEN; "add" -> PorterDuff.Mode.ADD
        else -> null
    }

    /** An int attr that also takes a name from [names] (case and underscores ignored). */
    private fun named(names: Map<String, Int>): (ViewBlueprint, Int) -> Int? = { bp, id ->
        bp.string(id)?.trim()?.lowercase()?.replace("_", "")?.let { names[it] } ?: bp.string(id)?.trim()?.toIntOrNull()
    }

    private val flag: (ViewBlueprint, Int) -> Boolean? = { bp, id -> bp.flag(id) }
    private val int: (ViewBlueprint, Int) -> Int? = { bp, id -> bp.floatOrNull(id)?.takeIf { it.isFinite() }?.toInt() }
    private val csl: (ViewBlueprint, Int) -> ColorStateList? = { bp, id -> bp.colorStateList(id) }
    private val tintMode: (ViewBlueprint, Int) -> PorterDuff.Mode? = { bp, id -> mode(bp, id) }
    private val color: (ViewBlueprint, Int) -> Int? = { bp, id -> bp.colorStateList(id)?.defaultColor }

    private val gravityTopEnd = mapOf("top" to 0, "topstart" to 0, "topend" to 1)
    private val alignment = mapOf("center" to 0, "end" to 1)
    private val anchor = mapOf("embed" to 0, "cradle" to 1, "none" to 2)
    private val animationMode = mapOf("scale" to 0, "slide" to 1, "fade" to 2)
    private val behavior = mapOf("none" to 0, "outward" to 1, "inward" to 2, "escape" to 3)

    private inline fun <reified V : View, T : Any> row(id: Int, noinline parse: (ViewBlueprint, Int) -> T?, noinline get: (V) -> T?, noinline set: (V, T) -> Unit) =
        FamilyAttr(id, V::class.java, parse, get, set)

    private val table: List<FamilyAttr<*, *>> = listOf(
        row<MaterialButton, Boolean>(Attr.FAMILY_CHECKABLE, flag, { it.isCheckable }, { v, x -> v.isCheckable = x }),
        row<MaterialButton, Int>(Attr.INSET_TOP, int, { it.insetTop }, { v, x -> v.insetTop = x }),
        row<MaterialButton, Int>(Attr.INSET_BOTTOM, int, { it.insetBottom }, { v, x -> v.insetBottom = x }),
        row<MaterialButton, Int>(Attr.INSET_LEFT, int, { it.insetLeft }, { v, x -> v.setInsetLeft(x) }),
        row<MaterialButton, Int>(Attr.INSET_RIGHT, int, { it.insetRight }, { v, x -> v.setInsetRight(x) }),
        row<MaterialButton, PorterDuff.Mode>(Attr.ICON_TINT_MODE, tintMode, { it.iconTintMode }, { v, x -> v.iconTintMode = x }),
        row<MaterialButton, PorterDuff.Mode>(Attr.BACKGROUND_TINT_MODE, tintMode, { it.backgroundTintMode }, { v, x -> v.backgroundTintMode = x }),
        row<MaterialButton, Int>(Attr.SECONDARY_ICON_GRAVITY, named(mapOf("start" to 1, "textstart" to 2, "end" to 3, "textend" to 4)), { it.secondaryIconGravity }, { v, x -> v.secondaryIconGravity = x }),
        row<MaterialButton, PorterDuff.Mode>(Attr.SECONDARY_ICON_TINT_MODE, tintMode, { it.secondaryIconTintMode }, { v, x -> v.secondaryIconTintMode = x }),
        row<MaterialButtonGroup, Int>(Attr.GROUP_SPACING, int, { it.spacing }, { v, x -> v.spacing = x }),
        row<MaterialCardView, Boolean>(Attr.FAMILY_CHECKABLE, flag, { it.isCheckable }, { v, x -> v.isCheckable = x }),
        row<MaterialCardView, Int>(Attr.CHECKED_ICON_GRAVITY, named(mapOf("topstart" to 8388659, "topend" to 8388661, "bottomstart" to 8388691, "bottomend" to 8388693)), { it.checkedIconGravity }, { v, x -> v.checkedIconGravity = x }),
        row<MaterialCheckBox, Boolean>(Attr.USE_MATERIAL_THEME_COLORS, flag, { it.isUseMaterialThemeColors }, { v, x -> v.isUseMaterialThemeColors = x }),
        row<MaterialCheckBox, Int>(Attr.CHECKED_STATE, named(mapOf("unchecked" to 0, "checked" to 1, "indeterminate" to 2)), { it.checkedState }, { v, x -> v.checkedState = x }),
        row<MaterialCheckBox, PorterDuff.Mode>(Attr.BUTTON_ICON_TINT_MODE, tintMode, { it.buttonIconTintMode }, { v, x -> v.buttonIconTintMode = x }),
        row<MaterialRadioButton, Boolean>(Attr.USE_MATERIAL_THEME_COLORS, flag, { it.isUseMaterialThemeColors }, { v, x -> v.isUseMaterialThemeColors = x }),
        row<CompoundButton, ColorStateList>(Attr.BUTTON_TINT, csl, { androidx.core.widget.CompoundButtonCompat.getButtonTintList(it) }, { v, x -> androidx.core.widget.CompoundButtonCompat.setButtonTintList(v, x) }),
        row<CompoundButton, PorterDuff.Mode>(Attr.BUTTON_TINT_MODE, tintMode, { (it as? androidx.core.widget.TintableCompoundButton)?.supportButtonTintMode ?: androidx.core.widget.CompoundButtonCompat.getButtonTintMode(it) }, { v, x -> androidx.core.widget.CompoundButtonCompat.setButtonTintMode(v, x) }),
        row<MaterialDivider, Int>(Attr.DIVIDER_INSET_START, int, { it.dividerInsetStart }, { v, x -> v.dividerInsetStart = x }),
        row<MaterialDivider, Int>(Attr.DIVIDER_INSET_END, int, { it.dividerInsetEnd }, { v, x -> v.dividerInsetEnd = x }),
        row<NavigationView, Int>(Attr.DIVIDER_INSET_START, int, { it.dividerInsetStart }, { v, x -> v.dividerInsetStart = x }),
        row<NavigationView, Int>(Attr.DIVIDER_INSET_END, int, { it.dividerInsetEnd }, { v, x -> v.dividerInsetEnd = x }),
        row<MaterialSwitch, PorterDuff.Mode>(Attr.THUMB_ICON_TINT_MODE, tintMode, { it.thumbIconTintMode }, { v, x -> v.thumbIconTintMode = x }),
        row<MaterialSwitch, PorterDuff.Mode>(Attr.TRACK_DECORATION_TINT_MODE, tintMode, { it.trackDecorationTintMode }, { v, x -> v.trackDecorationTintMode = x }),
        row<BaseProgressIndicator<*>, Int>(Attr.INDICATOR_COLOR, color, { it.indicatorColor.firstOrNull() }, { v, x -> v.setIndicatorColor(x) }),
        row<BaseProgressIndicator<*>, Int>(Attr.TRACK_COLOR, color, { it.trackColor }, { v, x -> v.trackColor = x }),
        row<BaseProgressIndicator<*>, Int>(Attr.SHOW_ANIMATION_BEHAVIOR, named(behavior), { it.showAnimationBehavior }, { v, x -> v.showAnimationBehavior = x }),
        row<BaseProgressIndicator<*>, Int>(Attr.HIDE_ANIMATION_BEHAVIOR, named(behavior), { it.hideAnimationBehavior }, { v, x -> v.hideAnimationBehavior = x }),
        row<CircularProgressIndicator, Int>(Attr.INDICATOR_SIZE, int, { it.indicatorSize }, { v, x -> v.indicatorSize = x }),
        row<CircularProgressIndicator, Int>(Attr.INDICATOR_DIRECTION, named(mapOf("clockwise" to 0, "counterclockwise" to 1)), { it.indicatorDirection }, { v, x -> v.indicatorDirection = x }),
        row<LinearProgressIndicator, Int>(Attr.INDICATOR_DIRECTION, named(mapOf("lefttoright" to 0, "righttoleft" to 1, "starttoend" to 2, "endtostart" to 3)), { it.indicatorDirection }, { v, x -> v.indicatorDirection = x }),
        row<LinearProgressIndicator, Int>(Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x -> v.trackStopIndicatorSize = x }),
        row<FloatingActionButton, PorterDuff.Mode>(Attr.BACKGROUND_TINT_MODE, tintMode, { it.backgroundTintMode }, { v, x -> v.backgroundTintMode = x }),
        row<Slider, Int>(Attr.LABEL_BEHAVIOR, named(mapOf("floating" to 0, "withinbounds" to 1, "gone" to 2, "visible" to 3)), { it.labelBehavior }, { v, x -> v.labelBehavior = x }),
        row<Slider, Int>(Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x -> v.trackStopIndicatorSize = x }),
        row<RangeSlider, Int>(Attr.LABEL_BEHAVIOR, named(mapOf("floating" to 0, "withinbounds" to 1, "gone" to 2, "visible" to 3)), { it.labelBehavior }, { v, x -> v.labelBehavior = x }),
        row<RangeSlider, Int>(Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x -> v.trackStopIndicatorSize = x }),
        row<NavigationBarView, Int>(Attr.ITEM_ICON_SIZE, int, { it.itemIconSize }, { v, x -> v.itemIconSize = x }),
        row<NavigationBarView, Boolean>(Attr.ITEM_ACTIVE_BOLD, flag, { false }, { v, x -> v.setItemTextAppearanceActiveBoldEnabled(x) }),
        row<NavigationBarView, Int>(Attr.ITEM_ICON_GRAVITY, named(mapOf("top" to 0, "start" to 1)), { it.itemIconGravity }, { v, x -> v.itemIconGravity = x }),
        row<NavigationRailView, Int>(Attr.MENU_GRAVITY, named(mapOf("top" to 49, "center" to 17, "bottom" to 81)), { it.menuGravity }, { v, x -> v.menuGravity = x }),
        row<NavigationRailView, Boolean>(Attr.RAIL_EXPANDED, flag, { it.isExpanded }, { v, x -> if (x) v.expand() else v.collapse() }),
        row<BottomAppBar, Int>(Attr.FAB_ALIGNMENT_MODE, named(alignment), { it.fabAlignmentMode }, { v, x -> v.fabAlignmentMode = x }),
        row<BottomAppBar, Int>(Attr.FAB_ANCHOR_MODE, named(anchor), { it.fabAnchorMode }, { v, x -> v.fabAnchorMode = x }),
        row<BottomAppBar, Int>(Attr.FAB_ANIMATION_MODE, named(animationMode), { it.fabAnimationMode }, { v, x -> v.fabAnimationMode = x }),
        row<BottomAppBar, Int>(Attr.MENU_ALIGNMENT_MODE, named(mapOf("auto" to 0, "start" to 1)), { it.menuAlignmentMode }, { v, x -> v.menuAlignmentMode = x }),
    )

    private val byClass = ConcurrentHashMap<Class<*>, Array<FamilyAttr<*, *>>>()

    private fun rowsFor(cls: Class<*>): Array<FamilyAttr<*, *>> = byClass.getOrPut(cls) {
        if (!cls.name.startsWith("com.google.android.material.") && !cls.name.startsWith("androidx.appcompat.")) emptyArray()
        else table.filter { it.type.isAssignableFrom(cls) }.toTypedArray()
    }

    /** Applies every table attr the blueprint carries that fits [view]. Views outside Material and AppCompat return at once. */
    fun apply(view: View, bp: ViewBlueprint) {
        val rows = rowsFor(view.javaClass)
        if (rows.isEmpty()) return
        @Suppress("UNCHECKED_CAST")
        var originals = view.getTag(TAG_KEY) as? HashMap<Int, Any?>
        for (r in rows) {
            if (!bp.hasAttr(r.attrId)) continue
            if (originals == null) { originals = HashMap(); view.setTag(TAG_KEY, originals) }
            try { r.applyTo(view, bp, originals) } catch (e: RuntimeException) { android.util.Log.w("Morpho", "attr ${r.attrId} skipped on ${view.javaClass.simpleName}", e) }
        }
    }

    /** Puts back what [apply] changed, for a view returning to the pool. */
    fun restore(view: View) {
        @Suppress("UNCHECKED_CAST")
        val originals = view.getTag(TAG_KEY) as? HashMap<Int, Any?> ?: return
        view.setTag(TAG_KEY, null)
        for (r in rowsFor(view.javaClass)) if (originals.containsKey(r.attrId)) {
            try { r.restore(view, originals[r.attrId]) } catch (e: RuntimeException) { android.util.Log.w("Morpho", "restore ${r.attrId} failed", e) }
        }
    }
}
