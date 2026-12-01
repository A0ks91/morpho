package com.morpho.view.adapter

import android.content.Context
import android.view.View
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry

/**
 * One call to add your own view type and its attributes:
 *
 * ```
 * CustomViews.register("Gauge", { Gauge(it) }) {
 *     intAttr("max", default = 100) { view, value -> view.max = value }
 *     floatAttr("level", default = 0f) { view, value -> view.level = value }
 *     stringAttr("unit") { view, value -> view.unit = value }
 *     boolAttr("animated", default = true) { view, value -> view.animated = value }
 * }
 * ```
 *
 * Then `{"type": "Gauge", "max": 50, "level": 0.4}` inflates a Gauge. The common attributes (size, margins,
 * background, click and so on) work as on any view. An attribute with a `default` is set back to that default when a
 * layout leaves it out, so a view that comes out of the pool never keeps the last screen's value. An attribute
 * without a default is only applied when the layout sets it.
 */
public object CustomViews {
    public fun <V : View> register(
        type: String,
        create: (Context) -> V,
        configure: CustomViewSpec<V>.() -> Unit = {},
    ) {
        val spec = CustomViewSpec<V>().apply(configure)
        ViewFactoryRegistry.register(type, CustomViewAdapter(create, spec.setters.toList()))
    }

    public fun unregister(type: String) {
        ViewFactoryRegistry.unregister(type)
    }
}

public class CustomViewSpec<V : View> internal constructor() {
    internal val setters = ArrayList<(V, ViewBlueprint) -> Unit>()

    public fun intAttr(
        name: String,
        default: Int? = null,
        set: (V, Int) -> Unit,
    ) {
        val id = Attr.fromString(name).takeIf { it != 0 } ?: Attr.registerCustomAttr(name)
        setters += { v, bp ->
            val value = if (bp.hasAttr(id)) bp.getIntAttr(id) else default
            if (value != null) set(v, value)
        }
    }

    public fun floatAttr(
        name: String,
        default: Float? = null,
        set: (V, Float) -> Unit,
    ) {
        val id = Attr.fromString(name).takeIf { it != 0 } ?: Attr.registerCustomAttr(name)
        setters += { v, bp ->
            val value = if (bp.hasAttr(id)) bp.getFloatAttr(id) else default
            if (value != null) set(v, value)
        }
    }

    public fun boolAttr(
        name: String,
        default: Boolean? = null,
        set: (V, Boolean) -> Unit,
    ) {
        val id = Attr.fromString(name).takeIf { it != 0 } ?: Attr.registerCustomAttr(name)
        setters += { v, bp ->
            val value = if (bp.hasAttr(id)) bp.getBooleanAttr(id) else default
            if (value != null) set(v, value)
        }
    }

    public fun stringAttr(
        name: String,
        default: String? = null,
        set: (V, String) -> Unit,
    ) {
        val id = Attr.fromString(name).takeIf { it != 0 } ?: Attr.registerCustomAttr(name)
        setters += { v, bp -> bp.getStringAttr(id)?.let { set(v, it) } ?: default?.let { set(v, it) } }
    }
}

private class CustomViewAdapter<V : View>(
    private val create: (Context) -> V,
    private val setters: List<(V, ViewBlueprint) -> Unit>,
) : ViewAdapter<V> {
    override fun createView(context: Context): V = create(context)

    override fun applyAttributes(
        view: V,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        for (s in setters) s(view, blueprint)
    }
}
