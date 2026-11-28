package com.morpho.view.adapter

import android.content.Context
import androidx.constraintlayout.widget.ConstraintLayout
import com.morpho.core.parser.PackedAttributeArray
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ConstraintLayoutAdapter : ViewAdapter<ConstraintLayout> {
    override fun createView(context: Context): ConstraintLayout = ConstraintLayout(context)

    override fun applyAttributes(
        view: ConstraintLayout,
        blueprint: ViewBlueprint,
    ) {
        val attrs = blueprint.packedAttrs
        if (attrs != null) {
            applyInternal(view, attrs)
        } else {
            applyFromSparse(view, blueprint)
        }
    }

    private fun applyInternal(
        view: ConstraintLayout,
        attrs: PackedAttributeArray,
    ) {
        if (attrs.hasKey(Attr.BACKGROUND)) {
            view.setBackgroundColor(attrs.getInt(Attr.BACKGROUND))
        }
        if (attrs.hasKey(Attr.PADDING)) {
            val p = attrs.getInt(Attr.PADDING)
            view.setPadding(p, p, p, p)
        }
    }

    private fun applyFromSparse(
        view: ConstraintLayout,
        blueprint: ViewBlueprint,
    ) {
        val bg = blueprint.getAttr(Attr.BACKGROUND)
        if (bg is Int) view.setBackgroundColor(bg)
    }

    override fun reset(view: ConstraintLayout) {
        view.removeAllViews()
        view.setBackgroundColor(0)
    }

    override fun applyAttribute(
        view: ConstraintLayout,
        attrId: Int,
        value: Any,
    ) {
        when (attrId) {
            Attr.BACKGROUND -> if (value is Int) view.setBackgroundColor(value)
        }
    }
}
