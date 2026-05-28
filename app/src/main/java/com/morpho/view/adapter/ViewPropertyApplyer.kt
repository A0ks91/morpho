package com.morpho.view.adapter

import android.view.View
import android.view.View.GONE
import android.view.View.INVISIBLE
import android.view.View.VISIBLE
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import android.graphics.drawable.ColorDrawable
import androidx.core.graphics.toColorInt

object ViewPropertyApplyer {

    fun applyCommonAttributes(view: View, blueprint: ViewBlueprint): Boolean {
        var changed = false
        val vis = blueprint.getIntAttr(Attr.VISIBILITY, VISIBLE)
        if (view.visibility != vis) { view.visibility = vis; changed = true }
        val alpha = blueprint.getFloatAttr(Attr.ALPHA, 1f)
        if (view.alpha != alpha) { view.alpha = alpha; changed = true }
        if (blueprint.hasAttr(Attr.BACKGROUND)) {
            view.setBackgroundColor(blueprint.getIntAttr(Attr.BACKGROUND))
            changed = true
        }
        val padding = blueprint.getIntAttr(Attr.PADDING)
        val pl = blueprint.getIntAttr(Attr.PADDING_LEFT, padding)
        val pt = blueprint.getIntAttr(Attr.PADDING_TOP, padding)
        val pr = blueprint.getIntAttr(Attr.PADDING_RIGHT, padding)
        val pb = blueprint.getIntAttr(Attr.PADDING_BOTTOM, padding)
        view.setPadding(pl, pt, pr, pb)
        return changed
    }

    fun applyCommonAttributesWithResult(view: View, blueprint: ViewBlueprint): ApplyResult {
        var updates = 0
        var skipped = 0
        val totalAttrs = blueprint.getAttrCount()

        val vis = blueprint.getIntAttr(Attr.VISIBILITY, VISIBLE)
        if (view.visibility == vis) skipped++ else updates++
        view.visibility = vis

        val alpha = blueprint.getFloatAttr(Attr.ALPHA, 1f)
        if (view.alpha == alpha) skipped++ else updates++
        view.alpha = alpha

        if (blueprint.hasAttr(Attr.BACKGROUND)) {
            view.setBackgroundColor(blueprint.getIntAttr(Attr.BACKGROUND))
            updates++
        } else skipped++

        return ApplyResult(updates, skipped, totalAttrs)
    }

    fun applyDiffOnly(view: View, blueprint: ViewBlueprint, cached: ViewBlueprint?): ApplyResult {
        var updated = 0
        var skipped = 0
        if (cached == null) {
            applyCommonAttributes(view, blueprint)
            return ApplyResult(blueprint.getAttrCount(), 0, blueprint.getAttrCount())
        }
        val vis = blueprint.getIntAttr(Attr.VISIBILITY, VISIBLE)
        if (view.visibility != vis) { view.visibility = vis; updated++ } else skipped++
        val alpha = blueprint.getFloatAttr(Attr.ALPHA, 1f)
        if (view.alpha != alpha) { view.alpha = alpha; updated++ } else skipped++
        if (blueprint.hasAttr(Attr.BACKGROUND)) {
            val bg = blueprint.getIntAttr(Attr.BACKGROUND)
            val cb = view.background
            if (cb !is ColorDrawable || bg != cb.color) {
                view.setBackgroundColor(bg); updated++
            } else skipped++
        }
        return ApplyResult(updated, skipped, blueprint.getAttrCount())
    }
}

data class ApplyResult(
    val updated: Int,
    val skipped: Int,
    val total: Int
)
