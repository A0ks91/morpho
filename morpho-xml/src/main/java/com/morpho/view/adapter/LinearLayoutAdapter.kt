package com.morpho.view.adapter

import android.content.Context
import android.widget.LinearLayout
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class LinearLayoutAdapter : ViewAdapter<LinearLayout>, TableDrivenAdapter {
    private companion object {
        /** Built on first use, cached; a racing build writes the same content. */
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    Attr.ORIENTATION to AttrRow { v, bp ->
                        val view = v as LinearLayout
                        // AppBarLayout is always vertical and throws on a horizontal orientation (the default here).
                        if (!isVerticalOnly(view)) LayoutAttrParsing.orientationOrNull(bp)?.let { view.orientation = it }
                    },
                    Attr.GRAVITY to AttrRow { v, bp ->
                        LayoutAttrParsing.gravityOrNull(bp)?.let { (v as LinearLayout).gravity = it }
                    },
                )
            table = t
            return t
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())

    override fun createView(context: Context): LinearLayout = LinearLayout(context)

    override fun captureDefaults(view: LinearLayout) {
        CreatedDefaults.capture(view, CreatedDefaults.OrientationAndGravity(view.orientation, view.gravity))
    }

    override fun resetForPool(view: LinearLayout) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.OrientationAndGravity ?: return
        if (view.orientation != created.orientation) view.orientation = created.orientation
        if (view.gravity != created.gravity) view.gravity = created.gravity
    }

    override fun applyAttributes(
        view: LinearLayout,
        frame: ViewFrame,
    ) {
        ViewPropertyApplyer.applyCommonAttributes(view, frame)
        AttrTable.apply(table(), view, frame)
    }
}

/** True for a LinearLayout subclass that is always vertical and throws on a horizontal orientation (Material's AppBarLayout). Matched by class name so core needs no Material dependency. */
private fun isVerticalOnly(view: LinearLayout): Boolean {
    var c: Class<*>? = view.javaClass
    while (c != null && c != LinearLayout::class.java) {
        if (c.name == "com.google.android.material.appbar.AppBarLayout") return true
        c = c.superclass
    }
    return false
}
