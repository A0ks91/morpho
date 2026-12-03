package com.morpho.view.widgets

import android.content.Context
import android.view.View
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dockedtoolbar.DockedToolbarLayout
import com.google.android.material.floatingtoolbar.FloatingToolbarLayout
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.listitem.ListItemRevealLayout
import com.google.android.material.loadingindicator.LoadingIndicator
import com.google.android.material.overflow.OverflowLinearLayout
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.MaterialCardViewAdapter
import com.morpho.view.adapter.ViewAdapter

// Kept in their own classes so an older Material fails class loading here, not in MaterialWidgets.
// Widgets added in Material 1.14.
internal object Material114Widgets {
    fun register() {
        try {
            registerAll()
        } catch (e: LinkageError) {
            android.util.Log.w("Morpho", "some Material widgets are not in this Material version and were skipped", e)
        }
    }

    private fun registerAll() {
        fun reg(name: String, a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        val frame by lazy { FrameLayoutAdapter() }
        val linear by lazy { LinearLayoutAdapter() }
        fun optional(block: () -> Unit) {
            try {
                block()
            } catch (e: LinkageError) {
                android.util.Log.w("Morpho", "a Material widget is not in this Material version and was not registered", e)
            }
        }
        optional { reg("LoadingIndicator") { SimpleViewAdapter { c: Context -> LoadingIndicator(c) } } }
        optional { reg("MaterialButtonGroup") { ButtonGroupAdapter { c: Context -> MaterialButtonGroup(c) } } }
        optional {
            reg("MaterialSplitButton") { ButtonGroupAdapter { c: Context ->
                    com.google.android.material.button
                        .MaterialSplitButton(c)
                } }
        }
        optional { reg("MaterialButtonToggleGroup") { ButtonGroupAdapter { c: Context -> MaterialButtonToggleGroup(c) } } }
        optional { reg("DockedToolbarLayout") { sub({ c: Context -> DockedToolbarLayout(c) }, frame) } }
        optional { reg("FloatingToolbarLayout") { sub({ c: Context -> FloatingToolbarLayout(c) }, frame) } }
    }
}

// Widgets added in Material 1.13.
internal object Material113Widgets {
    fun register() {
        try {
            registerAll()
        } catch (e: LinkageError) {
            android.util.Log.w("Morpho", "some Material widgets are not in this Material version and were skipped", e)
        }
    }

    private fun registerAll() {
        fun reg(name: String, a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        val frame by lazy { FrameLayoutAdapter() }
        val linear by lazy { LinearLayoutAdapter() }
        fun optional(block: () -> Unit) {
            try {
                block()
            } catch (e: LinkageError) {
                android.util.Log.w("Morpho", "a Material widget is not in this Material version and was not registered", e)
            }
        }
        optional { reg("OverflowLinearLayout") { sub({ c: Context -> OverflowLinearLayout(c) }, linear) } }
        optional { reg("ListItemLayout") { sub({ c: Context -> ListItemLayout(c) }, frame) } }
        optional { reg("ListItemRevealLayout") { SimpleViewAdapter { c: Context -> ListItemRevealLayout(c) } } }
        optional { reg("ListItemCardView") { sub({ c: Context -> ListItemCardView(c) }, MaterialCardViewAdapter()) } }
    }
}
