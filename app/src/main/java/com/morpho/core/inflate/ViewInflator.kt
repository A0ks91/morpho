package com.morpho.core.inflate

import com.morpho.view.adapter.flag
import android.content.Context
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

internal class ViewInflator(private val context: Context) {
    private val interactionController = InteractionController()

    fun inflate(blueprint: ViewBlueprint): View {
        val view = inflateInternal(blueprint)
        com.morpho.view.adapter.TabPagerLink.linkAll(view)
        return view
    }

    companion object {
        /** Stable, positive View.id derived from a blueprint id string. */
        fun stableViewId(blueprintId: String): Int {
            val h = blueprintId.hashCode() and 0x7FFFFFFF
            return if (h == 0) 1 else h
        }
    }

    private fun inflateInternal(blueprint: ViewBlueprint): View {
        val resolvedContext = resolveThemeContext(blueprint)
        val view = ViewPool.acquire(
            resolvedContext,
            blueprint.type, blueprint.id,
            blueprint.persistence == PersistenceMode.PERSISTENT
        )

        // Pooled-view fast path: keyed by MorphoTags, never the default tag
        // slot (review round 1 #10). Requires a non-null id: with a null id the
        // null==null match let ANY widget with internal children (the pickers)
        // take this shortcut on its first inflate, skipping visibility,
        // focusable and clickable (full review F7).
        if (blueprint.id != null && MorphoTags.getBlueprintId(view) == blueprint.id && ((view as? ViewGroup)?.childCount ?: 0) > 0) {
            @Suppress("UNCHECKED_CAST")
            val adapter = ViewFactoryRegistry.getAdapterOrFallback(blueprint.type) as? ViewAdapter<View>
            adapter?.applyAttributes(view, blueprint)
            applyStateFlags(view, blueprint)
            interactionController.bind(view, blueprint)
            AccessibilityInjector.inject(view, blueprint)
            RenderNodeFastPath.applyIfMarked(view, blueprint)
            MorphoTags.setAppliedBlueprint(view, blueprint)
            return view
        }

        MorphoTags.setBlueprintId(view, blueprint.id)
        MorphoTags.setViewType(view, blueprint.type)

        // StateManager save/restore keys off View.id; without this the whole
        // state-persistence path was a silent no-op (deep review D9).
        view.id = blueprint.id?.let { stableViewId(it) } ?: View.NO_ID

        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapterOrFallback(blueprint.type) as? ViewAdapter<View>
            ?: throw IllegalArgumentException("No adapter registered for type: ${blueprint.type}")

        // Simplified - both branches did the same thing
        adapter.applyAttributes(view, blueprint)

        applyStateFlags(view, blueprint)

        interactionController.bind(view, blueprint)
        AccessibilityInjector.inject(view, blueprint)
        RenderNodeFastPath.applyIfMarked(view, blueprint)

        if (view is ViewGroup) {
            // Children already present on a fresh view are its own internals
            // (a picker's spinner); only children Morpho inflated may go.
            if (MorphoTags.getChildBaseline(view) == null) {
                MorphoTags.setChildBaseline(view, view.childCount)
            }
            MorphoTags.removeMorphoChildren(view)

            if (view is com.google.android.material.tabs.TabLayout) {
                // TabLayout only accepts TabItem children, so tabs are built from the blueprint instead.
                com.morpho.view.adapter.TabChildren.populate(view, blueprint)
                com.morpho.view.adapter.TabPagerLink.remember(view, blueprint.getStringAttr(Attr.VIEW_PAGER), blueprint.flag(Attr.TAB_AUTO_REFRESH) ?: true, blueprint.flag(Attr.TAB_SMOOTH_SCROLL) ?: true)
            } else for (childBlueprint in blueprint.children) {
                val childView = inflateInternal(childBlueprint)
                val layoutParams = createLayoutParams(view, childBlueprint.layoutParams)
                view.addView(childView, layoutParams)
            }
        }

        MorphoTags.setAppliedBlueprint(view, blueprint)
        return view
    }

    private fun applyStateFlags(view: View, blueprint: ViewBlueprint) {
        val vis = when ((blueprint.flags shr 2) and 0x3) {
            1 -> View.INVISIBLE
            2 -> View.GONE
            else -> View.VISIBLE
        }
        // A ViewStub inflates when made visible and throws without a ViewGroup parent; it stays GONE until attached.
        if (view.visibility != vis && !(view is android.view.ViewStub && view.parent !is android.view.ViewGroup)) view.visibility = vis
        if (view.isFocusable != blueprint.isFocusable()) view.isFocusable = blueprint.isFocusable()
        if (view.isClickable != blueprint.isClickable()) view.isClickable = blueprint.isClickable()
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
        val id = com.morpho.core.render.MorphoResources.idOf(context, "@style/$name")
        return if (id != 0) ContextThemeWrapper(context, id) else context
    }

    private fun themeAttrId(): Int {
        val cached = themeId
        if (cached != 0) return cached
        return Attr.fromString("theme").also { themeId = it }
    }

    @Volatile private var themeId = 0

    internal fun createLayoutParams(parent: ViewGroup, blueprint: LayoutParamsBlueprint): ViewGroup.LayoutParams {
        // Default params case: fresh instance every time (review round 1 #12:
        // the old shared/cached LayoutParams were mutated in place by parents).
        if (blueprint.isDefaultShape()) {
            return ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return LayoutParamsFactory.create(parent, blueprint, ::stableViewId)
    }

    private fun LayoutParamsBlueprint.isDefaultShape(): Boolean =
        width == LayoutParamsBlueprint.WRAP_CONTENT && height == LayoutParamsBlueprint.WRAP_CONTENT &&
            margins == com.morpho.core.parser.Margins.ZERO && weight == 0f && gravity == -1 && extras == null
}
