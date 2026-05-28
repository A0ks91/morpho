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
import com.morpho.core.resource.ResourcesTypes
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.generated.MorphoResources
import com.morpho.view.adapter.ViewAdapter

class ViewInflator(private val context: Context) {
    private val interactionController = InteractionController()
    private var useRenderNodeFastPath = Build.VERSION.SDK_INT >= 29

    fun setRenderNodeFastPath(enabled: Boolean) {
        useRenderNodeFastPath = enabled && useRenderNodeFastPath
    }

    fun inflate(blueprint: ViewBlueprint): View {
        val view = inflateInternal(blueprint)
        return view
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

        if (view.tag == blueprint.id && ((view as? ViewGroup)?.childCount ?: 0) > 0) {
            @Suppress("UNCHECKED_CAST")
            val adapter = ViewFactoryRegistry.getAdapter(blueprint.type) as? ViewAdapter<View>
            adapter?.applyAttributes(view, blueprint)
            interactionController.bind(view, blueprint)
            AccessibilityInjector.inject(view, blueprint)
            return view
        }

        blueprint.id?.let { view.tag = it }

        @Suppress("UNCHECKED_CAST")
        val adapter = ViewFactoryRegistry.getAdapter(blueprint.type) as? ViewAdapter<View>
            ?: throw IllegalArgumentException("No adapter registered for type: ${blueprint.type}")

        val packed = blueprint.packedAttrs
        if (packed != null && packed.size > 0) {
            adapter.applyAttributes(view, blueprint)
        } else {
            adapter.applyAttributes(view, blueprint)
        }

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

        return view
    }

    private fun resolveThemeContext(blueprint: ViewBlueprint): Context {
        for (i in 0 until blueprint.attrs.size) {
            if (blueprint.attrs.keyAt(i) == Attr.fromString("theme")) {
                val themeRef = blueprint.attrs.valueAt(i)?.toString() ?: return context
                if (themeRef.startsWith("@style/")) {
                    val name = themeRef.substring(7)
                    val id = MorphoResources.getResId(ResourcesTypes.STYLE, name)
                    if (id != 0) return ContextThemeWrapper(context, id)
                }
                val id = MorphoResources.getResId(ResourcesTypes.STYLE, themeRef)
                if (id != 0) return ContextThemeWrapper(context, id)
            }
        }
        return context
    }

    private val defaultLp = ViewGroup.MarginLayoutParams(-2, -2).also {
        it.setMargins(0, 0, 0, 0)
    }

    private fun createLayoutParams(parent: ViewGroup, blueprint: LayoutParamsBlueprint): ViewGroup.LayoutParams {
        val width = blueprint.width
        val height = blueprint.height

        if (width == -2 && height == -2 && blueprint.margins.left == 0 && blueprint.margins.top == 0 && blueprint.margins.right == 0 && blueprint.margins.bottom == 0 && blueprint.weight == 0f && blueprint.gravity == 0) {
            return defaultLp
        }

        val params = when (parent) {
            is LinearLayout -> LinearLayout.LayoutParams(width, height).apply {
                weight = blueprint.weight
                gravity = blueprint.gravity
                setMargins(blueprint.margins.left, blueprint.margins.top, blueprint.margins.right, blueprint.margins.bottom)
            }
            is FrameLayout -> FrameLayout.LayoutParams(width, height).apply {
                gravity = blueprint.gravity
                setMargins(blueprint.margins.left, blueprint.margins.top, blueprint.margins.right, blueprint.margins.bottom)
            }
            is RelativeLayout -> RelativeLayout.LayoutParams(width, height).apply {
                setMargins(blueprint.margins.left, blueprint.margins.top, blueprint.margins.right, blueprint.margins.bottom)
            }
            else -> ViewGroup.MarginLayoutParams(width, height).apply {
                setMargins(blueprint.margins.left, blueprint.margins.top, blueprint.margins.right, blueprint.margins.bottom)
            }
        }
        return params
    }
}
