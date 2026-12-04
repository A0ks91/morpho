package com.morpho.view.adapter

import android.content.Context
import android.view.View
import com.morpho.core.parser.ViewBlueprint

/**
 * A bare view name (`Button`, `TextView`, `CheckBox`...) means the Material version. Many Material views refuse a theme
 * that is not a Material or AppCompat one, so when [material] throws for that reason this makes the plain [plain] view
 * instead of crashing the screen. [materialClass] tells which of the two a view is, so each gets its own adapter.
 */
@com.morpho.annot.MorphoInternalApi public class MaterialPreferredAdapter<B : View>(
    private val materialClass: Class<out B>,
    private val material: (Context) -> B,
    private val plain: (Context) -> B,
    private val materialAdapter: Lazy<ViewAdapter<B>>,
    private val plainAdapter: Lazy<ViewAdapter<B>>,
) : ViewAdapter<B>, com.morpho.view.adapter.TableDrivenAdapter {
    override fun createView(context: Context): B =
        try {
            material(context)
        } catch (e: IllegalArgumentException) {
            plain(context)
        }

    private fun adapterFor(view: B): ViewAdapter<B> = if (materialClass.isInstance(view)) materialAdapter.value else plainAdapter.value

    override fun constructionOverlay(blueprint: ViewBlueprint): Int = materialAdapter.value.constructionOverlay(blueprint)

    override fun applyAttributes(
        view: B,
        blueprint: ViewBlueprint,
    ) {
        adapterFor(view).applyAttributes(view, blueprint)
    }

    override fun applyAttribute(
        view: B,
        attrId: Int,
        value: Any,
    ) {
        adapterFor(view).applyAttribute(view, attrId, value)
    }

    override fun resetForPool(view: B) {
        adapterFor(view).resetForPool(view)
    }

    override fun reset(view: B) {
        adapterFor(view).reset(view)
    }

    /** The union of both candidate adapters' tables: either class may be the one created. */
    override fun attrTableIds(): IntArray {
        val a = (materialAdapter.value as? com.morpho.view.adapter.TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)
        val b = (plainAdapter.value as? com.morpho.view.adapter.TableDrivenAdapter)?.attrTableIds() ?: IntArray(0)
        return (a.toSet() + b.toSet()).sorted().toIntArray()
    }
}
