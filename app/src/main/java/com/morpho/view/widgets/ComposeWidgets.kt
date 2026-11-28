package com.morpho.view.widgets

import android.view.View
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ComposeViewAdapter
import com.morpho.view.adapter.ViewAdapter

/** The ComposeView host type. Lives in the Compose module so XML-only apps never load Compose. */
internal object ComposeWidgets : WidgetSet {
    override fun register() {
        fun reg(name: String, a: ViewAdapter<out View>) = ViewFactoryRegistry.register(name, a)
        reg("ComposeView", ComposeViewAdapter())
    }
}
