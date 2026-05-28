package com.morpho.core.inflation

import android.content.Context
import android.view.View
import android.view.ViewGroup
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.ViewBlueprint

class LayeredInflater(private val context: Context) {
    private val inflator = ViewInflator(context)

    fun inflateLayered(
        container: ViewGroup,
        blueprint: ViewBlueprint,
        onComplete: (View) -> Unit
    ) {
        val view = inflator.inflate(blueprint)
        container.addView(view)
        onComplete(view)
    }
}
