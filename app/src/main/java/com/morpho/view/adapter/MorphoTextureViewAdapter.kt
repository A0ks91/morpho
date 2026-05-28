package com.morpho.view.adapter

import android.content.Context
import com.morpho.core.parser.ViewBlueprint
import com.morpho.view.custom.MorphoTextureView

class MorphoTextureViewAdapter : ViewAdapter<MorphoTextureView> {
    override fun createView(context: Context): MorphoTextureView {
        return MorphoTextureView(context)
    }

    override fun applyAttributes(view: MorphoTextureView, blueprint: ViewBlueprint) {
        view.setContent(blueprint)
    }
}
