package com.morpho.fixtures.kotlin

import android.content.Context
import android.view.View
import com.morpho.annot.MorphoAttr
import com.morpho.annot.MorphoView
import com.morpho.annot.AttrType
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint
import com.morpho.view.adapter.ViewAdapter

@MorphoView(
    type = "KotlinTestView",
    priority = 10,
    attrs = ["title", "subtitle", "color", "elevation"]
)
class KotlinTestViewAdapter : ViewAdapter<KotlinTestView> {
    override fun createView(context: Context): KotlinTestView = KotlinTestView(context)

    override fun applyAttributes(view: KotlinTestView, blueprint: ViewBlueprint) {
        blueprint.getAttr(Attr.fromString("title"))?.let { view.setTitle(it.toString()) }
        blueprint.getAttr(Attr.fromString("subtitle"))?.let { view.setSubtitle(it.toString()) }
    }
}

class KotlinTestView(context: Context) : View(context) {
    var title: String = ""
        private set
    var subtitle: String = ""
        private set

    fun setTitle(title: String) { this.title = title }
    fun setSubtitle(subtitle: String) { this.subtitle = subtitle }
}

@MorphoAttr(value = "customColor", type = AttrType.COLOR)
const val CUSTOM_COLOR = 1001

@MorphoAttr(value = "customDimension", type = AttrType.DIMENSION)
const val CUSTOM_DIMENSION = 1002