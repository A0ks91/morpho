package com.morpho.core.inflate

import android.content.Context
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.core.util.size
import androidx.core.view.isNotEmpty
import com.morpho.core.interaction.AccessibilityInjector
import com.morpho.core.interaction.InteractionController
import com.morpho.core.lifecycle.PersistenceMode
import com.morpho.core.parser.LayoutParamsBlueprint
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter

class ViewInflator(private val context: Context) {
    private val interactionController = InteractionController()
    private var useRenderNodeFastPath = Build.VERSION.SDK_INT >= 29

    fun setRenderNodeFastPath(enabled: Boolean) {
        // Sticky-false bug fix (review round 1 #22): && against the old value
        // meant it could never be re-enabled.
        useRenderNodeFastPath = enabled && Build.VERSION.SDK_INT >= 29
    }

    fun inflate(blueprint: ViewBlueprint): View {
        val view = inflateInternal(blueprint)
        return view
    }

    companion object {
        /** Stable, positive View.id derived from a blueprint id string. */
        fun stableViewId(blueprintId: String): Int {
            val h = blueprintId.hashCode() and 0x7FFFFFFF
            return if (h == 0) 1 else h
        }
    }

    private fun isStaticTree(bp: ViewBlueprint): Boolean {
        if (bp.interactKeys.isNotEmpty()) return false
        for (child in bp.children) {
            if (!isStaticTree(child)) return false
        }
        return true
    }

    private fun inflateInternal(blueprint: ViewBlueprint): View {
        val resolvedContext = resolveThemeContext(blueprint)
        val view = ViewPool.acquire(
            resolvedContext,
            blueprint.type, blueprint.id,
            blueprint.persistence == PersistenceMode.PERSISTENT
        )

        // Pooled-view fast path: keyed by MorphoTags, never the default tag
        // slot (review round 1 #10).
        if (MorphoTags.getBlueprintId(view) == blueprint.id && ((view as? ViewGroup)?.childCount ?: 0) > 0) {
            @Suppress("UNCHECKED_CAST")
            val adapter = ViewFactoryRegistry.getAdapter(blueprint.type) as? ViewAdapter<View>
            adapter?.applyAttributes(view, blueprint)
            interactionController.bind(view, blueprint)
            AccessibilityInjector.inject(view, blueprint)
            MorphoTags.setAppliedBlueprint(view, blueprint)
            return view
        }

        MorphoTags.setBlueprintId(view, blueprint.id)
        MorphoTags.setViewType(view, blueprint.type)

        // StateManager save/restore keys off View.id; without this the whole
        // state-persistence path was a silent no-op (deep review D9).
        view.id = blueprint.id?.let { stableViewId(it) } ?: View.NO_ID

        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapter(blueprint.type) as? ViewAdapter<View>
            ?: throw IllegalArgumentException("No adapter registered for type: ${blueprint.type}")

        // Simplified - both branches did the same thing
        adapter.applyAttributes(view, blueprint)

        val vis = when ((blueprint.flags shr 2) and 0x3) {
            1 -> View.INVISIBLE
            2 -> View.GONE
            else -> View.VISIBLE
        }
        if (view.visibility != vis) view.visibility = vis
        if (view.isFocusable != blueprint.isFocusable()) view.isFocusable = blueprint.isFocusable()
        if (view.isClickable != blueprint.isClickable()) view.isClickable = blueprint.isClickable()

        interactionController.bind(view, blueprint)
        AccessibilityInjector.inject(view, blueprint)

        if (view is ViewGroup) {
            if (view.isNotEmpty()) view.removeAllViews()

            for (childBlueprint in blueprint.children) {
                val childView = inflateInternal(childBlueprint)
                val layoutParams = createLayoutParams(view, childBlueprint.layoutParams)
                view.addView(childView, layoutParams)
            }
        }

        MorphoTags.setAppliedBlueprint(view, blueprint)
        return view
    }

    private fun resolveThemeContext(blueprint: ViewBlueprint): Context {
        val attrs = blueprint.attrs
        // Runs for every view: bail out before any lookup when there are no attributes, and use one
        // binary search on the sorted key array instead of a name lookup per attribute.
        if (attrs.size() == 0) return context
        val idx = attrs.indexOfKey(themeAttrId())
        if (idx < 0) return context
        val themeRef = attrs.valueAt(idx)?.toString() ?: return context
        // Resolve @style/Name through the context's own resources
        // (review round 1: MorphoResources was KSP-generated, now gone).
        val name = themeRef.removePrefix("@style/")
        val id = context.resources.getIdentifier(name, "style", context.packageName)
        return if (id != 0) ContextThemeWrapper(context, id) else context
    }

    private fun themeAttrId(): Int {
        val cached = themeId
        if (cached != 0) return cached
        return Attr.fromString("theme").also { themeId = it }
    }

    @Volatile private var themeId = 0

    internal fun createLayoutParams(parent: ViewGroup, blueprint: LayoutParamsBlueprint): ViewGroup.LayoutParams {
        val width = blueprint.width
        val height = blueprint.height

        // Default params case: fresh instance every time (review round 1 #12:
        // the old shared/cached LayoutParams were mutated in place by parents).
        if (width == LayoutParamsBlueprint.WRAP_CONTENT && height == LayoutParamsBlueprint.WRAP_CONTENT
            && blueprint.margins.left == 0 && blueprint.margins.top == 0
            && blueprint.margins.right == 0 && blueprint.margins.bottom == 0
            && blueprint.weight == 0f && blueprint.gravity == -1) {
            return ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // Create params based on parent type
        val params = when (parent) {
            is LinearLayout -> {
                val lp = LinearLayout.LayoutParams(width, height)
                lp.weight = blueprint.weight
                lp.gravity = blueprint.gravity
                lp.setMargins(blueprint.margins.left, blueprint.margins.top,
                    blueprint.margins.right, blueprint.margins.bottom)
                lp
            }
            is FrameLayout -> {
                val lp = FrameLayout.LayoutParams(width, height)
                lp.gravity = blueprint.gravity
                lp.setMargins(blueprint.margins.left, blueprint.margins.top,
                    blueprint.margins.right, blueprint.margins.bottom)
                lp
            }
            is RelativeLayout -> {
                val lp = RelativeLayout.LayoutParams(width, height)
                lp.setMargins(blueprint.margins.left, blueprint.margins.top,
                    blueprint.margins.right, blueprint.margins.bottom)
                lp
            }
            else -> {
                val lp = ViewGroup.MarginLayoutParams(width, height)
                lp.setMargins(blueprint.margins.left, blueprint.margins.top,
                    blueprint.margins.right, blueprint.margins.bottom)
                lp
            }
        }

        return params
    }
}
