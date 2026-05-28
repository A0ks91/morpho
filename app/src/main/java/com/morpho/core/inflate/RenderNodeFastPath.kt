package com.morpho.core.inflate

import android.os.Build
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.ViewBlueprint

object RenderNodeFastPath {

    private var supported = Build.VERSION.SDK_INT >= 29

    fun isSupported(): Boolean = supported

    fun inflateWithCache(
        inflater: ViewInflator,
        blueprint: ViewBlueprint
    ): View {
        val view = inflater.inflate(blueprint)

        if (!isSupported()) return view
        if (hasInteractions(blueprint)) return view

        enableLayerCache(view)
        return view
    }

    private fun hasInteractions(bp: ViewBlueprint): Boolean {
        if (bp.interactKeys.isNotEmpty()) return true
        for (child in bp.children) {
            if (hasInteractions(child)) return true
        }
        return false
    }

    private fun enableLayerCache(view: View) {
        if (isSupported()) {
            view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        if (view is ViewGroup) {
            view.clipChildren = false
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                val parent = v.parent as? ViewGroup
                if (parent != null && isSupported()) {
                    parent.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                }
            }
            override fun onViewDetachedFromWindow(v: View) {}
        })
    }

    fun setEnabled(enabled: Boolean) {
        supported = enabled && isSupported()
    }
}
