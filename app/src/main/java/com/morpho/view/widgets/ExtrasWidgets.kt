package com.morpho.view.widgets

import android.content.Context
import android.view.View
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.flexbox.FlexboxLayout
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.CardViewAdapter
import com.morpho.view.adapter.ComposeViewAdapter
import com.morpho.view.adapter.ConstraintLayoutAdapter
import com.morpho.view.adapter.CoordinatorLayoutAdapter
import com.morpho.view.adapter.ViewAdapter
import com.morpho.view.adapter.ViewPager2Adapter

/** ConstraintLayout, ViewPager, flexbox, swipe-refresh, cardview and other androidx views: every type this set adds to the registry. */
internal object ExtrasWidgets : WidgetSet {
    override fun register() {
        fun reg(name: String, a: ViewAdapter<out View>) = ViewFactoryRegistry.register(name, a)
        reg("ConstraintLayout", ConstraintLayoutAdapter())
        reg("CoordinatorLayout", CoordinatorLayoutAdapter())
        reg("ViewPager2", ViewPager2Adapter())
        reg("CardView", CardViewAdapter())
        reg("ComposeView", ComposeViewAdapter())
        reg("Guideline", guidelineAdapter())
        reg("Barrier", BarrierAdapter())
        reg("FlexboxLayout", FlexboxLayoutAdapter())
        reg("SwipeRefreshLayout", SwipeRefreshLayoutAdapter())
        reg("DrawerLayout", com.morpho.view.adapter.DrawerLayoutAdapter())
        reg("Group", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Group(c) })
        reg("Flow", SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Flow(c) })
        reg("Layer", SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Layer(c) })
        reg("Placeholder", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Placeholder(c) })
        reg("MotionLayout", sub({ c: Context -> androidx.constraintlayout.motion.widget.MotionLayout(c) }, ConstraintLayoutAdapter()))
        registerOptionalViews(::reg)
    }
}
